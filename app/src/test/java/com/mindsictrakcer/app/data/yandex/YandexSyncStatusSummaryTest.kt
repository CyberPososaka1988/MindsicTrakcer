package com.mindsictrakcer.app.data.yandex

import com.mindsictrakcer.app.data.db.SyncHistoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class YandexSyncStatusSummaryTest {
    @Test
    fun missingHistoryProducesNoSummary() {
        assertNull(summarizeYandexSync(null, ZoneId.of("UTC")))
    }

    @Test
    fun successfulSyncShowsTimestampAndPersistedCounts() {
        val summary = summarizeYandexSync(sync(status = "SUCCESS"), ZoneId.of("UTC"))!!
        assertFalse(summary.failed)
        assertEquals("Последняя синхронизация успешна", summary.statusText)
        assertEquals("01.01.1970 00:00", summary.completedAtText)
        assertEquals("Новых: 4 · дубликатов: 2", summary.countsText)
    }

    @Test
    fun failedSyncIsClearlyMarkedWithoutExposingRawErrorMessage() {
        val summary = summarizeYandexSync(sync(status = "FAILED", message = "private-token-value"), ZoneId.of("UTC"))!!
        assertTrue(summary.failed)
        assertEquals("Последняя синхронизация завершилась с ошибкой", summary.statusText)
        assertFalse(summary.statusText.contains("private-token-value"))
        assertFalse(summary.countsText.contains("private-token-value"))
    }

    private fun sync(status: String, message: String? = null) = SyncHistoryEntity(
        id = "sync-1", source = "YANDEX_MUSIC", status = status,
        startedAtEpochMs = 0L, finishedAtEpochMs = 0L,
        newRecords = 4, duplicateRecords = 2, message = message
    )
}
