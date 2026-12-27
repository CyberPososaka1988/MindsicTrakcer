package com.mindsictrakcer.app.domain.markers

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MarkerEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class MarkerPeriodComparisonEngineTest {
    private val marker = marker("2026-03-10T18:30:00")

    @Test
    fun comparesEqualFullCalendarWindowsAndExcludesMarkerDay() {
        val moods = listOf(
            mood("before-a", "2026-03-09", 2.0),
            mood("before-b", "2026-03-09", 4.0),
            mood("before-c", "2026-03-08", 5.0),
            mood("marker-day", "2026-03-10", 100.0),
            mood("after-a", "2026-03-11", 10.0),
            mood("after-b", "2026-03-11", 14.0),
            mood("after-c", "2026-03-12", 8.0),
            mood("outside-before", "2026-03-02", -100.0),
            mood("outside-after", "2026-03-18", 200.0)
        )

        val result = MarkerPeriodComparisonEngine.analyze(marker, 7, moods, emptyList())

        assertEquals(LocalDate.parse("2026-03-03"), result.beforeStart)
        assertEquals(LocalDate.parse("2026-03-09"), result.beforeEnd)
        assertEquals(LocalDate.parse("2026-03-11"), result.afterStart)
        assertEquals(LocalDate.parse("2026-03-17"), result.afterEnd)
        assertEquals(4.0, result.mood.beforeAverage!!, 0.0)
        assertEquals(10.0, result.mood.afterAverage!!, 0.0)
        assertEquals(6.0, result.mood.difference!!, 0.0)
        assertEquals(2, result.mood.beforeObservedDays)
        assertEquals(2, result.mood.afterObservedDays)
    }

    @Test
    fun missingMoodValuesRemainMissingAndDoNotBecomeZero() {
        val moods = listOf(
            mood("before-null", "2026-03-09", null),
            mood("after-value", "2026-03-11", 6.0)
        )

        val result = MarkerPeriodComparisonEngine.analyze(marker, 7, moods, emptyList())

        assertNull(result.mood.beforeAverage)
        assertEquals(0, result.mood.beforeObservedDays)
        assertEquals(6.0, result.mood.afterAverage!!, 0.0)
        assertNull(result.mood.difference)
    }

    @Test
    fun countsOnlyExplicitlyDatedMusicEventsAndExcludesMarkerDay() {
        val events = listOf(
            event("before-a", "2026-03-09"),
            event("before-b", "2026-03-09"),
            event("before-c", "2026-03-08"),
            event("marker-day", "2026-03-10"),
            event("after-a", "2026-03-11"),
            event("undated", null),
            event("outside", "2026-03-20")
        )

        val result = MarkerPeriodComparisonEngine.analyze(marker, 7, emptyList(), events)

        assertEquals(3, result.music.beforeEvents)
        assertEquals(2, result.music.beforeEventDays)
        assertEquals(1, result.music.afterEvents)
        assertEquals(1, result.music.afterEventDays)
    }

    @Test
    fun rejectsUnsupportedWindowLength() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            MarkerPeriodComparisonEngine.analyze(marker, 0, emptyList(), emptyList())
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            MarkerPeriodComparisonEngine.analyze(marker, 91, emptyList(), emptyList())
        }
    }

    private fun marker(dateTime: String) = MarkerEntity(
        id = "marker",
        occurredAtLocal = dateTime,
        title = "Событие",
        description = null,
        createdAtEpochMs = 0L
    )

    private fun mood(id: String, date: String, value: Double?) = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = "${date}T12:00:00",
        timeZoneId = "Europe/Stockholm",
        mood = value,
        energy = value,
        stress = value,
        sourceRowNumber = 1,
        sourceBatchId = "test",
        importedAtEpochMs = 0L
    )

    private fun event(id: String, date: String?) = ListeningEventEntity(
        id = id,
        trackId = id,
        trackTitle = id,
        artist = "Artist",
        album = null,
        genre = null,
        occurredAtEpochMs = null,
        occurredDate = date,
        trackDurationMs = null,
        playedDurationMs = null,
        source = "YANDEX_MUSIC",
        receivedAtEpochMs = 0L,
        deduplicationKey = id,
        eventTimePrecision = if (date == null) "UNKNOWN" else "DAY_ONLY"
    )
}
