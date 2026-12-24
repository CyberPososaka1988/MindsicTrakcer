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

data class CsvImportPreview(
    val sourceFileName: String,
    val delimiter: Char,
    val totalDataRows: Int,
    val acceptedRows: List<MoodCsvRow>,
    val skippedRows: Int,
    val warnings: List<String>,
    val moodRange: NumericRange?,
    val energyRange: NumericRange?,
    val stressRange: NumericRange?
)

class CsvImportException(message: String) : Exception(message)

/**
 * RFC-4180-style CSV reader. It supports quoted delimiters, doubled quotes and newlines
 * inside quoted cells. No non-target columns are copied to MoodCsvRow.
 */
object MindTrackerCsvImporter {
    private val datePatterns = listOf("dd.MM.uuuu", "d.M.uuuu", "uuuu-MM-dd", "dd/MM/uuuu", "d/M/uuuu")
    private val timePatterns = listOf("HH:mm", "H:mm", "HH:mm:ss", "H:mm:ss", "HH:mm:ss.SSS")
    private val dateTimePatterns = listOf("dd.MM.uuuu HH:mm", "dd.MM.uuuu H:mm", "uuuu-MM-dd HH:mm", "dd/MM/uuuu HH:mm")

    fun parse(bytes: ByteArray, fileName: String): CsvImportPreview {
        val text = decode(bytes).removePrefix("\uFEFF")
        if (text.isBlank()) throw CsvImportException("CSV-файл пуст.")
        val delimiter = detectDelimiter(text)
        val records = parseRecords(text, delimiter).filter { row -> row.any { it.isNotBlank() } }
        if (records.size < 2) throw CsvImportException("В CSV нет строк с данными.")

        val headers = records.first().map(::normalizeHeader)
        val dateIndex = findHeader(headers, setOf("дата", "date", "datetime", "датаивремя", "дативремя"))
        val timeIndex = findHeader(headers, setOf("время", "time"))
        val moodIndex = findHeader(headers, setOf("настроение", "mood"))
        val energyIndex = findHeader(headers, setOf("энергия", "energy"))
        val stressIndex = findHeader(headers, setOf("стресс", "stress"))

        if (dateIndex == null) throw CsvImportException("Не найден столбец даты. Ожидался заголовок «Дата» или «Date».")
        if (timeIndex == null && !headers[dateIndex].contains("datetime") && !headers[dateIndex].contains("датаивремя") && !headers[dateIndex].contains("дативремя")) {
            throw CsvImportException("Не найден столбец времени. Ожидался заголовок «Время» или «Time».")
        }
        if (moodIndex == null && energyIndex == null && stressIndex == null) {
            throw CsvImportException("Не найдены целевые столбцы: настроение, энергия или стресс.")
        }

        val warnings = mutableListOf<String>()
        if (moodIndex == null) warnings += "Столбец «Настроение» не найден — он останется пустым."
        if (energyIndex == null) warnings += "Столбец «Энергия» не найден — он останется пустым."
        if (stressIndex == null) warnings += "Столбец «Стресс» не найден — он останется пустым."

        val accepted = mutableListOf<MoodCsvRow>()
        var skipped = 0
        val dataRows = records.drop(1)

        dataRows.forEachIndexed { index, cells ->
            val rowNumber = index + 2
            try {
                val dateCell = cells.getOrNull(dateIndex).orEmpty().trim()
                val occurredAt = if (timeIndex != null) {
                    LocalDateTime.of(parseDate(dateCell), parseTime(cells.getOrNull(timeIndex).orEmpty().trim()))
                } else {
                    parseDateTime(dateCell)
                }

                fun cell(index: Int?): String? = index?.let { cells.getOrNull(it) }
                val mood = parseOptionalNumber(cell(moodIndex))
                val energy = parseOptionalNumber(cell(energyIndex))
                val stress = parseOptionalNumber(cell(stressIndex))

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

        if (accepted.isEmpty()) throw CsvImportException("Не удалось импортировать ни одной строки с настроением, энергией или стрессом.")

        return CsvImportPreview(
            sourceFileName = fileName,
            delimiter = delimiter,
            totalDataRows = dataRows.size,
            acceptedRows = accepted,
            skippedRows = skipped,
            warnings = warnings,
            moodRange = accepted.mapNotNull { it.mood }.rangeOrNull(),
            energyRange = accepted.mapNotNull { it.energy }.rangeOrNull(),
            stressRange = accepted.mapNotNull { it.stress }.rangeOrNull()
        )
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
        var i = 0

        fun finishField() {
            record += field.toString()
            field.setLength(0)
        }
        fun finishRecord() {
            finishField()
            result += record.toList()
            record.clear()
        }

        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' && quoted && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"')
                    i++
                }
                c == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
                c == delimiter && !quoted -> finishField()
                (c == '\n' || c == '\r') && !quoted -> {
                    finishRecord()
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                }
                else -> field.append(c)
            }
            i++
        }
        if (quoted) throw CsvImportException("CSV содержит незакрытое поле в кавычках.")
        if (field.isNotEmpty() || record.isNotEmpty()) finishRecord()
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
