package com.mindsictrakcer.app.data.yandex

import com.mindsictrakcer.app.data.db.SyncHistoryEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class YandexSyncStatusSummary(
    val statusText: String,
    val completedAtText: String,
    val countsText: String,
    val failed: Boolean
)

/** Formats persisted sync metadata without exposing raw exception messages or credentials. */
fun summarizeYandexSync(
    latest: SyncHistoryEntity?,
    zoneId: ZoneId = ZoneId.systemDefault()
): YandexSyncStatusSummary? {
    latest ?: return null
    val timestamp = latest.finishedAtEpochMs ?: latest.startedAtEpochMs
    val completedAt = runCatching {
        Instant.ofEpochMilli(timestamp)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")))
    }.getOrDefault("время неизвестно")
    val failed = latest.status != "SUCCESS"
    return YandexSyncStatusSummary(
        statusText = if (failed) "Последняя синхронизация завершилась с ошибкой" else "Последняя синхронизация успешна",
        completedAtText = completedAt,
        countsText = "Новых: ${latest.newRecords} · дубликатов: ${latest.duplicateRecords}",
        failed = failed
    )
}
