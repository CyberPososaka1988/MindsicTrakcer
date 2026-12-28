package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PersonalBaselineEngineTest {
    private val asOf = LocalDate.parse("2026-03-31")

    @Test
    fun comparesRecentDailyAveragesWithThirtyDayPersonalRange() {
        val entries = buildList {
            for (daysAgo in 7L..36L) {
                val value = (37L - daysAgo).toDouble()
                add(entry("base-$daysAgo", asOf.minusDays(daysAgo), value))
            }
            add(entry("recent-1", asOf.minusDays(1), 100.0))
            add(entry("recent-2", asOf.minusDays(3), 101.0))
            add(entry("recent-3", asOf.minusDays(6), 102.0))
        }

        val result = PersonalBaselineEngine.analyze(entries, asOf).mood

        assertEquals(30, result.baselineDays)
        assertEquals(3, result.recentDays)
        assertEquals(BaselineSignal.ABOVE_TYPICAL_RANGE, result.signal)
        assertEquals(15.5, result.baselineMedian!!, 0.0)
        assertEquals(101.0, result.recentAverage!!, 0.0)
    }

    @Test
    fun requiresFourteenBaselineDaysAndThreeRecentDays() {
        val onlyThirteenBaselineDays = (7L..19L).map { daysAgo ->
            entry("base-$daysAgo", asOf.minusDays(daysAgo), 5.0)
        }
        val baselineInsufficient = PersonalBaselineEngine.analyze(onlyThirteenBaselineDays, asOf).mood
        assertEquals(13, baselineInsufficient.baselineDays)
        assertEquals(BaselineSignal.INSUFFICIENT_BASELINE_DATA, baselineInsufficient.signal)

        val sufficientBaseline = (7L..36L).map { daysAgo ->
            entry("base-$daysAgo", asOf.minusDays(daysAgo), (37L - daysAgo).toDouble())
        } + listOf(
            entry("recent-1", asOf.minusDays(1), 5.0),
            entry("recent-2", asOf.minusDays(3), 6.0)
        )
        val recentInsufficient = PersonalBaselineEngine.analyze(sufficientBaseline, asOf).mood
        assertEquals(30, recentInsufficient.baselineDays)
        assertEquals(2, recentInsufficient.recentDays)
        assertEquals(BaselineSignal.INSUFFICIENT_RECENT_DATA, recentInsufficient.signal)
    }

    @Test
    fun reportsNoVariabilityInsteadOfInventingADeviationThreshold() {
        val entries = buildList {
            for (daysAgo in 7L..36L) add(entry("base-$daysAgo", asOf.minusDays(daysAgo), 5.0))
            add(entry("recent-1", asOf.minusDays(1), 8.0))
            add(entry("recent-2", asOf.minusDays(3), 8.0))
            add(entry("recent-3", asOf.minusDays(6), 8.0))
        }

        val result = PersonalBaselineEngine.analyze(entries, asOf).mood

        assertEquals(BaselineSignal.NO_BASELINE_VARIABILITY, result.signal)
        assertEquals(3.0, result.differenceFromMedian!!, 0.0)
    }

    @Test
    fun countsOnlyDaysWithAValueAndIgnoresMissingMeasurements() {
        val entries = (7L..36L).map { daysAgo ->
            val value = (37L - daysAgo).toDouble()
            entry("base-$daysAgo", asOf.minusDays(daysAgo), value)
        } + listOf(
            entry("recent-1", asOf.minusDays(1), null),
            entry("recent-2", asOf.minusDays(3), 6.0),
            entry("recent-3", asOf.minusDays(6), 8.0)
        )

        val result = PersonalBaselineEngine.analyze(entries, asOf).mood

        assertEquals(2, result.recentDays)
        assertEquals(BaselineSignal.INSUFFICIENT_RECENT_DATA, result.signal)
        assertNull(PersonalBaselineEngine.analyze(emptyList(), asOf).energy.baselineMedian)
    }

    private fun entry(id: String, date: LocalDate, mood: Double?) = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = date.atTime(12, 0).toString(),
        timeZoneId = "Europe/Stockholm",
        mood = mood,
        energy = mood,
        stress = mood,
        sourceRowNumber = 1,
        sourceBatchId = "test",
        importedAtEpochMs = 0L
    )
}
