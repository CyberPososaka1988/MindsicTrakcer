package com.mindsictrakcer.app.domain.reports

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class PeriodReportEngineTest {
    @Test
    fun buildsInclusiveDateRangeAndKeepsMissingDaysAsGaps() {
        val events = listOf(event("1", "2026-02-01", "Track A", "Artist A"), event("2", "2026-02-01", "Track A", "Artist A"))
        val moods = listOf(mood("m1", "2026-02-01T09:00", 6.0, null, 2.0))
        val report = PeriodReportEngine.build(
            LocalDate.parse("2026-02-01"),
            LocalDate.parse("2026-02-03"),
            events,
            moods
        )
        assertEquals(3L, report.calendarDays)
        assertEquals(2, report.historyEvents)
        assertEquals(1, report.uniqueTracks)
        assertEquals(1, report.uniqueArtists)
        assertEquals(3, report.dailyRows.size)
        assertEquals(2, report.dailyRows[0].historyEvents)
        assertNull(report.dailyRows[1].averageMood)
        assertEquals(6.0, report.dailyRows[0].averageMood!!, 0.0)
        assertNull(report.dailyRows[0].averageEnergy)
    }

    @Test
    fun excludesEventsOutsidePeriodAndRanksRealArtistsAndTracks() {
        val events = listOf(
            event("1", "2026-02-01", "Track A", "Artist A"),
            event("2", "2026-02-01", "Track A", "Artist A"),
            event("3", "2026-02-02", "Track B", "Artist B"),
            event("4", "2026-02-03", "Outside", "Other")
        )
        val report = PeriodReportEngine.build(
            LocalDate.parse("2026-02-01"),
            LocalDate.parse("2026-02-02"),
            events,
            emptyList()
        )
        assertEquals(3, report.historyEvents)
        assertEquals("Artist A", report.topArtists.first().first)
        assertEquals("Track A", report.topTracks.first().first)
    }

    @Test
    fun rejectsReversedDateRange() {
        assertThrows(IllegalArgumentException::class.java) {
            PeriodReportEngine.build(LocalDate.parse("2026-02-02"), LocalDate.parse("2026-02-01"), emptyList(), emptyList())
        }
    }

    private fun event(id: String, date: String, title: String, artist: String) = ListeningEventEntity(
        id = id, trackId = title, trackTitle = title, artist = artist, album = null, genre = null,
        occurredAtEpochMs = null, occurredDate = date, trackDurationMs = null, playedDurationMs = null,
        source = "YANDEX_MUSIC", receivedAtEpochMs = 0L, deduplicationKey = id, eventTimePrecision = "DAY_ONLY"
    )

    private fun mood(id: String, dateTime: String, mood: Double?, energy: Double?, stress: Double?) = MoodEntryEntity(
        id = id, sourceKey = id, occurredAtLocal = dateTime, timeZoneId = "UTC",
        mood = mood, energy = energy, stress = stress, sourceRowNumber = 1,
        sourceBatchId = "batch", importedAtEpochMs = 0L
    )
}
