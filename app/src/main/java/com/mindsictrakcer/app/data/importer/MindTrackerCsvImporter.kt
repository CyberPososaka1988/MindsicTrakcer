package com.mindsictrakcer.app.data.importer

import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/** Parsed values contain only the three fields allowed by the product specification. */
data class MoodCsvRow(
    val occurredAtLocal: LocalDateTime,
    val mood: Double?,
    val energy: Double?,
    val stress: Double?,
    val sourceRowNumber: Int,
    val sourceKey: String
)

data class NumericRange(val min: Double, val max: Double, val count: Int)

/** Column indexes are zero-based and refer only to this transient CSV preview. */
data class CsvColumnMapping(
    val dateTimeIndex: Int? = null,
    val dateIndex: Int? = null,
    val timeIndex: Int? = null,
    val moodIndex: Int? = null,
    val energyIndex: Int? = null,
    val stressIndex: Int? = null
)

data class CsvImportPreview(
    val sourceFileName: String,
    val delimiter: Char,
    val totalDataRows: Int,
    val acceptedRows: List<MoodCsvRow>,
    val skippedRows: Int,
    val warnings: List<String>,
    val moodRange: NumericRange?,
    val energyRange: NumericRange?,
    val stressRange: NumericRange?,
    val headers: List<String> = emptyList(),
    val columnMapping: CsvColumnMapping = CsvColumnMapping(),
    val mappingError: String? = null
)

class CsvImportException(message: String) : Exception(message)

/**
 * RFC-4180-style CSV reader. It supports quoted delimiters, doubled quotes and newlines
 * inside quoted cells. No non-target columns are copied to MoodCsvRow.
 */
object MindTrackerCsvImporter {
    private val datePatterns = listOf("dd.MM.uuuu", "d.M.uuuu", "uuuu-MM-dd", "dd/MM/uuuu", "d/M/uuuu")
    private val timePatterns = listOf("HH:mm", "H:mm", "HH:mm:ss", "H:mm:ss", "HH:mm:ss.SSS")
    private val dateTimePatterns = listOf("dd.MM.uuuu HH:mm", "dd.MM.uuuu H:mm", "uuuu-MM-dd HH:mm", "uuuu-MM-dd'T'HH:mm", "dd/MM/uuuu HH:mm")

    fun parse(
        bytes: ByteArray,
        fileName: String,
        mapping: CsvColumnMapping? = null
    ): CsvImportPreview {
        val text = decode(bytes).removePrefix("\uFEFF")
        if (text.isBlank()) throw CsvImportException("CSV-файл пуст.")
        val delimiter = detectDelimiter(text)
        val records = parseRecords(text, delimiter).filter { row -> row.any { it.isNotBlank() } }
        if (records.size < 2) throw CsvImportException("В CSV нет строк с данными.")

        val rawHeaders = records.first()
        val headers = rawHeaders.mapIndexed { index, header ->
            header.trim().ifBlank { "Столбец ${index + 1}" }.take(80)
        }
        val normalized = rawHeaders.map(::normalizeHeader)
        val effectiveMapping = mapping ?: automaticMapping(normalized)
        val dataRows = records.drop(1)
        val ambiguityError = if (mapping == null) automaticMappingAmbiguity(normalized) else null
        val mappingError = validateMapping(effectiveMapping, headers.size) ?: ambiguityError
        if (mappingError != null) {
            return CsvImportPreview(
                sourceFileName = fileName,
                delimiter = delimiter,
                totalDataRows = dataRows.size,
                acceptedRows = emptyList(),
                skippedRows = 0,
                warnings = listOf(mappingError),
                moodRange = null,
                energyRange = null,
                stressRange = null,
                headers = headers,
                columnMapping = effectiveMapping,
                mappingError = mappingError
            )
        }

        val warnings = mutableListOf<String>()
        if (effectiveMapping.moodIndex == null) warnings += "Столбец «Настроение» не выбран — он останется пустым."
        if (effectiveMapping.energyIndex == null) warnings += "Столбец «Энергия» не выбран — он останется пустым."
        if (effectiveMapping.stressIndex == null) warnings += "Столбец «Стресс» не выбран — он останется пустым."

        val accepted = mutableListOf<MoodCsvRow>()
        var skipped = 0

        dataRows.forEachIndexed { index, cells ->
            val rowNumber = index + 2
            try {
                val occurredAt = if (effectiveMapping.dateTimeIndex != null) {
                    parseDateTime(cells.getOrNull(effectiveMapping.dateTimeIndex).orEmpty().trim())
                } else {
                    LocalDateTime.of(
                        parseDate(cells.getOrNull(effectiveMapping.dateIndex!!).orEmpty().trim()),
                        parseTime(cells.getOrNull(effectiveMapping.timeIndex!!).orEmpty().trim())
                    )
                }

                fun cell(column: Int?): String? = column?.let { cells.getOrNull(it) }
                val mood = parseOptionalNumber(cell(effectiveMapping.moodIndex))
                val energy = parseOptionalNumber(cell(effectiveMapping.energyIndex))
                val stress = parseOptionalNumber(cell(effectiveMapping.stressIndex))

                if (mood == null && energy == null && stress == null) {
                    skipped++
                    return@forEachIndexed
                }

                val keyMaterial = listOf(
                    occurredAt.toString(),
                    mood?.toString() ?: "∅",
                    energy?.toString() ?: "∅",
                    stress?.toString() ?: "∅"
                ).joinToString("|")

                accepted += MoodCsvRow(
                    occurredAtLocal = occurredAt,
                    mood = mood,
                    energy = energy,
                    stress = stress,
                    sourceRowNumber = rowNumber,
                    sourceKey = sha256(keyMaterial)
                )
            } catch (e: Exception) {
                skipped++
                if (warnings.size < 20) warnings += "Строка $rowNumber пропущена: ${e.message ?: "неверный формат"}."
            }
        }

        if (accepted.isEmpty()) {
            warnings += "Не найдено ни одной строки с корректной датой/временем и хотя бы одной целевой оценкой. Проверьте сопоставление колонок и формат значений."
        }
        return CsvImportPreview(
            sourceFileName = fileName,
            delimiter = delimiter,
            totalDataRows = dataRows.size,
            acceptedRows = accepted,
            skippedRows = skipped,
            warnings = warnings,
            moodRange = accepted.mapNotNull { it.mood }.rangeOrNull(),
            energyRange = accepted.mapNotNull { it.energy }.rangeOrNull(),
            stressRange = accepted.mapNotNull { it.stress }.rangeOrNull(),
            headers = headers,
            columnMapping = effectiveMapping
        )
    }

    private fun automaticMapping(headers: List<String>): CsvColumnMapping {
        fun unique(aliases: Set<String>): Int? {
            val matches = headers.indices.filter { headers[it] in aliases }
            return matches.singleOrNull()
        }
        val dateTime = unique(setOf("datetime", "датаивремя", "дативремя"))
        val date = unique(setOf("дата", "date"))
        val time = unique(setOf("время", "time"))
        return CsvColumnMapping(
            dateTimeIndex = dateTime,
            dateIndex = if (dateTime == null) date else null,
            timeIndex = if (dateTime == null) time else null,
            moodIndex = unique(setOf("настроение", "mood")),
            energyIndex = unique(setOf("энергия", "energy")),
            stressIndex = unique(setOf("стресс", "stress"))
        )
    }

    private fun automaticMappingAmbiguity(headers: List<String>): String? {
        val fields = listOf(
            "дата и время" to setOf("datetime", "датаивремя", "дативремя"),
            "дату" to setOf("дата", "date"),
            "время" to setOf("время", "time"),
            "настроение" to setOf("настроение", "mood"),
            "энергия" to setOf("энергия", "energy"),
            "стресс" to setOf("стресс", "stress")
        )
        return fields.firstOrNull { (_, aliases) ->
            headers.count { it in aliases } > 1
        }?.first?.let { label ->
            "Найдено несколько колонок для поля «$label». Выберите нужную колонку вручную."
        }
    }

    private fun validateMapping(mapping: CsvColumnMapping, columnCount: Int): String? {
        val indexes = listOf(
            mapping.dateTimeIndex, mapping.dateIndex, mapping.timeIndex,
            mapping.moodIndex, mapping.energyIndex, mapping.stressIndex
        ).filterNotNull()
        if (indexes.any { it !in 0 until columnCount }) {
            return "Выбрана несуществующая колонка CSV. Выберите столбцы из списка."
        }
        if (indexes.distinct().size != indexes.size) {
            return "Одна колонка назначена нескольким полям. Каждое поле должно иметь отдельный столбец."
        }
        if (mapping.dateTimeIndex != null && (mapping.dateIndex != null || mapping.timeIndex != null)) {
            return "Выберите либо один столбец «Дата и время», либо отдельные столбцы «Дата» и «Время»."
        }
        if (mapping.dateTimeIndex == null && (mapping.dateIndex == null || mapping.timeIndex == null)) {
            return "Не удалось однозначно определить дату и время. Сопоставьте дату и время либо единый столбец даты и времени."
        }
        if (mapping.moodIndex == null && mapping.energyIndex == null && mapping.stressIndex == null) {
            return "Назначьте хотя бы один столбец: настроение, энергия или стресс."
        }
        return null
    }
    private fun decode(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16BE)
        }
        val utf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        }
        return utf8.getOrElse { bytes.toString(Charset.forName("windows-1251")) }
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val candidates = listOf(',', ';', '\t')
        val counts = candidates.associateWith { delimiter ->
            var quoted = false
            var count = 0
            var i = 0
            while (i < firstLine.length) {
                val c = firstLine[i]
                if (c == '"') {
                    if (quoted && i + 1 < firstLine.length && firstLine[i + 1] == '"') i++
                    else quoted = !quoted
                } else if (c == delimiter && !quoted) count++
                i++
            }
            count
        }
        return counts.maxByOrNull { it.value }?.key?.takeIf { counts[it]!! > 0 }
            ?: throw CsvImportException("Не удалось определить разделитель CSV.")
    }

    private fun parseRecords(text: String, delimiter: Char): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val record = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var afterQuote = false
        var fieldStarted = false
        var i = 0

        fun finishField() {
            record += field.toString()
            field.setLength(0)
            afterQuote = false
            fieldStarted = false
        }
        fun finishRecord() {
            finishField()
            result += record.toList()
            record.clear()
        }

        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                when {
                    c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                        field.append('"')
                        i++
                    }
                    c == '"' -> {
                        quoted = false
                        afterQuote = true
                    }
                    else -> field.append(c)
                }
            } else if (afterQuote) {
                when {
                    c == delimiter -> finishField()
                    c == '\n' || c == '\r' -> {
                        finishRecord()
                        if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    }
                    c == ' ' || c == '\t' -> field.append(c)
                    else -> throw CsvImportException("CSV содержит данные после закрывающей кавычки.")
                }
            } else {
                when {
                    c == '"' && !fieldStarted -> {
                        quoted = true
                        fieldStarted = true
                    }
                    c == '"' -> throw CsvImportException("CSV содержит кавычку внутри незаключённого в кавычки поля.")
                    c == delimiter -> finishField()
                    c == '\n' || c == '\r' -> {
                        finishRecord()
                        if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    }
                    else -> {
                        field.append(c)
                        fieldStarted = true
                    }
                }
            }
            i++
        }
        if (quoted) throw CsvImportException("CSV содержит незакрытое поле в кавычках.")
        if (fieldStarted || record.isNotEmpty()) finishRecord()
        return result
    }

    private fun normalizeHeader(value: String): String = value
        .trim().lowercase(Locale.ROOT)
        .replace(Regex("[\\s_\\-.]+"), "")

    private fun findHeader(headers: List<String>, accepted: Set<String>): Int? = headers.indexOfFirst { it in accepted }.takeIf { it >= 0 }

    private fun parseDate(value: String): LocalDate {
        datePatterns.forEach { pattern ->
            try { return LocalDate.parse(value, DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)) }
            catch (_: DateTimeParseException) { }
        }
        throw IllegalArgumentException("неверная дата «$value»")
    }

    private fun parseTime(value: String): LocalTime {
        timePatterns.forEach { pattern ->
            try { return LocalTime.parse(value, DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)) }
            catch (_: DateTimeParseException) { }
        }
        throw IllegalArgumentException("неверное время «$value»")
    }

    private fun parseDateTime(value: String): LocalDateTime {
        dateTimePatterns.forEach { pattern ->
            try { return LocalDateTime.parse(value, DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)) }
            catch (_: DateTimeParseException) { }
        }
        throw IllegalArgumentException("неверная дата и время «$value»")
    }

    private fun parseOptionalNumber(value: String?): Double? {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.replace(',', '.').toDoubleOrNull()
            ?: throw IllegalArgumentException("нечисловая оценка «$trimmed»")
        if (!parsed.isFinite()) throw IllegalArgumentException("оценка должна быть конечным числом")
        return parsed
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun List<Double>.rangeOrNull(): NumericRange? = takeIf { it.isNotEmpty() }?.let {
        NumericRange(minOrNull()!!, maxOrNull()!!, size)
    }
}
