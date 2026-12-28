package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.DailyListeningCount
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class DashboardTimelineEngineTest {
    @Test
    fun averagesEachMetricPerCalendarDayAndPreservesMissingDays() {
        val entries = listOf(
            entry("a", "2026-03-01T08:00:00", mood = 4.0, energy = 6.0, stress = null),
            entry("b", "2026-03-01T20:00:00", mood = 6.0, energy = null, stress = 3.0),
            entry("c", "2026-03-03T12:00:00", mood = 8.0, energy = 7.0, stress = 2.0)
        )

        val timeline = DashboardTimelineEngine.build(
            entries,
            LocalDate.parse("2026-03-01"),
            LocalDate.parse("2026-03-03")
        )

        assertEquals(3, timeline.days.size)
        assertEquals(5.0, timeline.days[0].mood!!, 1e-9)
        assertEquals(6.0, timeline.days[0].energy!!, 1e-9)
        assertEquals(3.0, timeline.days[0].stress!!, 1e-9)
        assertNull(timeline.days[1].mood)
        assertNull(timeline.days[1].energy)
        assertNull(timeline.days[1].stress)
        assertEquals(8.0, timeline.days[2].mood!!, 1e-9)
    }

    @Test
    fun excludesEntriesOutsidePeriodAndIgnoresMalformedOrNonFiniteValues() {
        val entries = listOf(
            entry("before", "2026-02-28T12:00:00", mood = 1.0),
            entry("inside", "2026-03-01T12:00:00", mood = Double.POSITIVE_INFINITY, energy = 5.0),
            entry("after", "2026-03-03T12:00:00", mood = 9.0),
            entry("malformed", "not-a-date", mood = 7.0)
        )

        val timeline = DashboardTimelineEngine.build(
            entries,
            LocalDate.parse("2026-03-01"),
            LocalDate.parse("2026-03-02")
        )

        assertNull(timeline.days[0].mood)
        assertEquals(5.0, timeline.days[0].energy!!, 1e-9)
        assertNull(timeline.days[1].mood)
    }

    @Test
    fun keepsMissingnessIndependentForEachMetric() {
        val timeline = DashboardTimelineEngine.build(
            listOf(entry("one", "2026-03-01T12:00:00", mood = 4.0, energy = null, stress = 2.0)),
            LocalDate.parse("2026-03-01"),
            LocalDate.parse("2026-03-01")
        )

        assertEquals(4.0, timeline.days.single().mood!!, 1e-9)
        assertNull(timeline.days.single().energy)
        assertEquals(2.0, timeline.days.single().stress!!, 1e-9)
    }

    @Test
    fun includesOnlyExplicitlyDatedMusicEventsAndPreservesMissingDays() {
        val musicActivity = listOf(
            DailyListeningCount("2026-03-01", 2),
            DailyListeningCount("2026-03-01", 1),
            DailyListeningCount("not-a-date", 8),
            DailyListeningCount("2026-03-04", 9)
        )

        val timeline = DashboardTimelineEngine.build(
            entries = emptyList(),
            startDate = LocalDate.parse("2026-03-01"),
            endDate = LocalDate.parse("2026-03-03"),
            musicActivity = musicActivity
        )

        assertEquals(3, timeline.days[0].musicEventCount)
        assertNull(timeline.days[1].musicEventCount)
        assertNull(timeline.days[2].musicEventCount)
    }

    @Test
    fun supportsOneYearTimelineIncludingLeapDay() {
        assertEquals(listOf(7, 30, 90, 365), DashboardTimelineEngine.SUPPORTED_PERIOD_DAYS)

        val timeline = DashboardTimelineEngine.build(
            entries = emptyList(),
            startDate = LocalDate.parse("2024-01-01"),
            endDate = LocalDate.parse("2024-12-31")
        )

        assertEquals(366, timeline.days.size)
        assertEquals(LocalDate.parse("2024-02-29"), timeline.days[59].date)
        assertEquals(LocalDate.parse("2024-12-31"), timeline.days.last().date)
    }

    @Test
    fun rejectsReversedDateRange() {
        assertThrows(IllegalArgumentException::class.java) {
            DashboardTimelineEngine.build(
                emptyList(),
                LocalDate.parse("2026-03-02"),
                LocalDate.parse("2026-03-01")
            )
        }
    }

    private fun entry(
        id: String,
        occurredAt: String,
        mood: Double? = null,
        energy: Double? = null,
        stress: Double? = null
    ) = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = occurredAt,
        timeZoneId = "Europe/Helsinki",
        mood = mood,
        energy = energy,
        stress = stress,
        sourceRowNumber = 1,
        sourceBatchId = "test",
        importedAtEpochMs = 0L
    )
}
