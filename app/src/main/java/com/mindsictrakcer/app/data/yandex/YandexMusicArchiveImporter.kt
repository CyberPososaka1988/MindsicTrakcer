package com.mindsictrakcer.app.data.yandex

import org.json.JSONArray
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Strict, preview-first parser for the JSON history file extracted from a Yandex ID data archive.
 *
 * The archive schema is community-observed, not an official stable contract. Only the documented
 * sample shape (type=own-track, id, title, timestamp) is accepted. Events on or after the earliest
 * API date already persisted locally are excluded to avoid importing an overlapping calendar day.
 */
data class YandexArchivePreview(
    val page: YandexHistoryPage,
    val totalRows: Int,
    val recognizedRows: Int,
    val malformedRows: Int,
    val unsupportedRows: Int,
    val duplicateRows: Int,
    val excludedOverlapRows: Int,
    val blockedWithoutApiBoundaryRows: Int,
    val archiveFirstDate: String?,
    val archiveLastDate: String?,
    val apiOldestDate: String?,
    val safeImportBeforeDate: String?
) {
    val importableTracks: List<YandexTrackSummary> get() = page.tracks
    val canImport: Boolean get() = safeImportBeforeDate != null && importableTracks.isNotEmpty()
}

object YandexMusicArchiveImporter {
    fun parse(bytes: ByteArray, apiOldestDate: String?): YandexArchivePreview {
        val rootText = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trim()
        val rows = runCatching { JSONArray(rootText) }
            .getOrElse { throw IllegalArgumentException("Файл не является JSON-массивом истории Яндекс Музыки.") }
        val apiBoundary = apiOldestDate
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        // API day tabs may use the account's local date while the archive timestamp is an instant.
        // Exclude one extra UTC day so a timezone boundary cannot make the same play eligible twice.
        val safeImportBeforeDate = apiBoundary?.minusDays(1)
        val seen = hashSetOf<String>()
        val datedRows = mutableListOf<LocalDate>()
        val importable = mutableListOf<YandexTrackSummary>()
        var recognizedRows = 0
        var malformedRows = 0
        var unsupportedRows = 0
        var duplicateRows = 0
        var excludedOverlapRows = 0
        var blockedWithoutApiBoundaryRows = 0

        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index)
            if (row == null) {
                malformedRows++
                continue
            }
            if (row.optString("type") != "own-track") {
                unsupportedRows++
                continue
            }
            val trackId = row.optString("id").trim().takeIf { it.isNotEmpty() && it != "null" }
            val title = row.optString("title").trim().takeIf { it.isNotEmpty() && it != "null" }
            val timestamp = row.optString("timestamp").trim().takeIf { it.isNotEmpty() && it != "null" }
            if (trackId == null || title == null || timestamp == null) {
                malformedRows++
                continue
            }
            val instant = runCatching { Instant.parse(timestamp) }.getOrNull()
            if (instant == null) {
                malformedRows++
                continue
            }

            recognizedRows++
            val date = instant.atZone(ZoneOffset.UTC).toLocalDate()
            datedRows += date
            val eventId = archiveEventId(trackId, instant)
            if (!seen.add(eventId)) {
                duplicateRows++
                continue
            }
            if (safeImportBeforeDate == null) {
                blockedWithoutApiBoundaryRows++
                continue
            }
            if (!date.isBefore(safeImportBeforeDate)) {
                excludedOverlapRows++
                continue
            }
            importable += YandexTrackSummary(
                trackId = trackId,
                title = title,
                artists = emptyList(),
                albumTitle = null,
                genre = null,
                trackDurationMs = null,
                exactPlayedAtEpochMs = instant.toEpochMilli(),
                historyDate = date.toString(),
                eventId = eventId,
                timePrecision = TimePrecision.EXACT_EVENT_TIME
            )
        }

        val orderedDates = datedRows.sorted()
        val firstDate = orderedDates.firstOrNull()?.toString()
        val lastDate = orderedDates.lastOrNull()?.toString()
        val description = buildString {
            append("Yandex ID archive JSON; время событий сохранено в UTC")
            append("; строк: ").append(rows.length())
            append("; распознано own-track: ").append(recognizedRows)
            append("; импортируемых до границы API: ").append(importable.size)
            append("; исключено по пересечению дат: ").append(excludedOverlapRows)
            append("; точных дублей в архиве: ").append(duplicateRows)
            append("; некорректных строк: ").append(malformedRows)
            append("; неподдерживаемых типов: ").append(unsupportedRows)
            if (firstDate != null && lastDate != null) {
                append("; диапазон архива UTC: ").append(firstDate).append("..").append(lastDate)
            }
            if (safeImportBeforeDate == null) {
                append("; импорт заблокирован: нет корректной самой ранней даты API в локальной истории")
            } else {
                append("; безопасная граница импорта: события начиная с ").append(safeImportBeforeDate)
                    .append(" исключены (однодневный буфер часовых поясов относительно API-даты ")
                    .append(apiBoundary).append(")")
            }
            append("; полнота персонального архива не подтверждена")
        }

        return YandexArchivePreview(
            page = YandexHistoryPage(
                tracks = importable,
                sourceDescription = description,
                hasMore = null,
                unresolvedTrackCount = 0
            ),
            totalRows = rows.length(),
            recognizedRows = recognizedRows,
            malformedRows = malformedRows,
            unsupportedRows = unsupportedRows,
            duplicateRows = duplicateRows,
            excludedOverlapRows = excludedOverlapRows,
            blockedWithoutApiBoundaryRows = blockedWithoutApiBoundaryRows,
            archiveFirstDate = firstDate,
            archiveLastDate = lastDate,
            apiOldestDate = apiBoundary?.toString(),
            safeImportBeforeDate = safeImportBeforeDate?.toString()
        )
    }

    /**
     * Re-check the previewed archive rows against the API boundary immediately before insertion.
     * The caller must invoke this inside the same Room transaction as the insert so a concurrent
     * API sync cannot move the overlap boundary between validation and persistence.
     */
    internal fun revalidateForCurrentApiBoundary(
        page: YandexHistoryPage,
        apiOldestDate: String?
    ): YandexHistoryPage {
        val safeImportBeforeDate = apiOldestDate
            ?.let { runCatching { LocalDate.parse(it).minusDays(1) }.getOrNull() }
        val safeTracks = if (safeImportBeforeDate == null) {
            emptyList()
        } else {
            page.tracks.filter { track ->
                track.historyDate
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?.isBefore(safeImportBeforeDate) == true
            }
        }
        val newlyExcluded = page.tracks.size - safeTracks.size
        val note = if (safeImportBeforeDate == null) {
            "Повторная проверка перед записью: импорт заблокирован, актуальная граница API отсутствует или некорректна."
        } else {
            "Повторная проверка перед записью: актуальная граница API $apiOldestDate; " +
                "безопасно импортировать только до $safeImportBeforeDate; " +
                "дополнительно исключено строк: $newlyExcluded."
        }
        return page.copy(
            tracks = safeTracks,
            sourceDescription = page.sourceDescription + "; " + note
        )
    }

    private fun archiveEventId(trackId: String, instant: Instant): String {
        val raw = "yandex-id-archive|$trackId|$instant"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "yandex-archive:$digest"
    }
}
