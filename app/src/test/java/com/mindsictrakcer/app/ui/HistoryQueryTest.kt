package com.mindsictrakcer.app.ui

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HistoryQueryTest {
    private val history = List(512) { i ->
        ListeningEventEntity(
            id = i.toString(), trackId = "same", trackTitle = if (i == 505) "Ёлки" else "Зима",
            artist = "Группа", album = null, genre = null, occurredAtEpochMs = null,
            occurredDate = if (i < 500) "2026-12-27" else null,
            trackDurationMs = null, playedDurationMs = null, source = "fixture", receivedAtEpochMs = 0L,
            deduplicationKey = "fixture-$i", eventTimePrecision = if (i < 500) "DAY_ONLY" else "UNKNOWN"
        )
    }
    private fun search(q: String, mode: Int, offset: Int = 0) = runBlocking {
        findHistory(q, mode, "2026-12-27", "2026-12-27", offset) { n, at -> history.drop(at).take(n) }
    }

    @Test fun cyrillicBeyondCurrentPage() {
        assertEquals("505", search("ёлКИ", 0).rows.single().id)
        assertTrue(search("Ёлки", 1).rows.isEmpty())
        assertEquals(12, search("группа", 2).rows.size)
    }

    @Test fun preserveOccurrencesAndInclusiveDate() {
        val result = search("Зима", 1, 50)
        assertEquals(50, result.rows.size)
        assertEquals("50", result.rows.first().id)
        assertEquals("2026-12-27", result.previousDate)
        assertTrue(result.more)
        assertFalse(search("", 1, 450).more)
    }
}
