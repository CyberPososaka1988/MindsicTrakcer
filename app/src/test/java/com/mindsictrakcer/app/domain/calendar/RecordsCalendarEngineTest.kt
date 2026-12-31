package com.mindsictrakcer.app.domain.calendar

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MarkerEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecordsCalendarEngineTest {
    @Test
    fun includesEveryDayOfLeapMonthAndAggregatesOnlyMatchingDates() {
        val month = YearMonth.of(2024, 2)
        val moods = listOf(
            mood("m1", "2024-02-01T08:00", 4.0, 5.0, null),
            mood("m2", "2024-02-01T20:00", 6.0, 7.0, 2.0),
            mood("m3", "2024-03-01T08:00", 10.0, 10.0, 10.0)
        )
        val markers = listOf(
            MarkerEntity("a", "2024-02-29T12:00", "Leap day", null, 0L),
            MarkerEntity("b", "2024-03-01T12:00", "Outside month", null, 0L)
        )
        val events = listOf(
            event("e1", "2024-02-01", "Track A"),
            event("e2", "2024-02-01", "Track B"),
            event("e3", "2024-02-29", "Track C"),
            event("e4", null, "Unknown date"),
            event("e5", "2024-03-01", "Outside month")
        )

        val days = RecordsCalendarEngine.buildMonth(month, moods, markers, events)

        assertEquals(29, days.size)
        assertEquals(LocalDate.parse("2024-02-01"), days.first().date)
        assertEquals(LocalDate.parse("2024-02-29"), days.last().date)
        assertEquals(2, days[0].moodEntryCount)
        assertEquals(2, days[0].musicEventCount)
        assertEquals(5.0, days[0].averageMood!!, 0.0)
        assertEquals(6.0, days[0].averageEnergy!!, 0.0)
        assertEquals(2.0, days[0].averageStress!!, 0.0)
        assertEquals(1, days.last().markerCount)
        assertEquals(1, days.last().musicEventCount)
        assertEquals(0, days[1].totalItems)
        assertNull(days[1].averageMood)
    }

    private fun mood(id: String, dateTime: String, mood: Double?, energy: Double?, stress: Double?) =
        MoodEntryEntity(
            id = id, sourceKey = id, occurredAtLocal = dateTime, timeZoneId = "Europe/Stockholm",
            mood = mood, energy = energy, stress = stress, sourceRowNumber = 1,
            sourceBatchId = "test", importedAtEpochMs = 0L
        )

    private fun event(id: String, date: String?, title: String) = ListeningEventEntity(
        id = id, trackId = null, trackTitle = title, artist = "Artist", album = null, genre = null,
        occurredAtEpochMs = null, occurredDate = date, trackDurationMs = null, playedDurationMs = null,
        source = "YANDEX_MUSIC", receivedAtEpochMs = 0L, deduplicationKey = id,
        eventTimePrecision = "DAY_ONLY"
    )
}
