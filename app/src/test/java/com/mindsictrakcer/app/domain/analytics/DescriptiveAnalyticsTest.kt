package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DescriptiveAnalyticsTest {
    @Test
    fun countsDistinctCalendarDaysWithAtLeastOneFiniteObservation() {
        val entries = listOf(
            entry("same-day-a", 6.0, null, null, "2026-01-01T09:00"),
            entry("same-day-b", null, 5.0, null, "2026-01-01T20:00"),
            entry("second-day", null, null, 3.0, "2026-01-02T12:00"),
            entry("no-values", null, null, null, "2026-01-03T12:00"),
            entry("invalid-date", 2.0, null, null, "not-a-date"),
            entry("non-finite", Double.NaN, null, null, "2026-01-04T12:00")
        )

        assertEquals(2, DescriptiveAnalytics.observedDayCount(entries))
        assertEquals(3, DescriptiveAnalytics.MINIMUM_ANALYSIS_DAYS)
    }

    @Test
    fun calculatesMeanMedianAndObservedBoundsIgnoringNulls() {
        val entries = listOf(
            entry("a", mood = 6.0, energy = 5.0, stress = null),
            entry("b", mood = 2.0, energy = null, stress = 3.0),
            entry("c", mood = 4.0, energy = 7.0, stress = 1.0)
        )

        val result = DescriptiveAnalytics.summarize(entries)

        assertEquals(3, result.mood.count)
        assertEquals(4.0, result.mood.average!!, 0.0)
        assertEquals(4.0, result.mood.median!!, 0.0)
        assertEquals(2.0, result.mood.minimum!!, 0.0)
        assertEquals(6.0, result.mood.maximum!!, 0.0)
        assertEquals(2, result.stress.count)
        assertEquals(2.0, result.stress.average!!, 0.0)
    }

    @Test
    fun comparesLatestSevenEntriesWithPreviousSevenEntries() {
        val entries = (14 downTo 1).map { value ->
            entry("$value", mood = value.toDouble(), energy = value.toDouble(), stress = value.toDouble())
        }

        val result = DescriptiveAnalytics.summarize(entries)

        // The list is ordered newest-first: 14..8 versus 7..1.
        assertEquals(7.0, result.mood.changeFromPreviousSeven!!, 0.0)
    }

    @Test
    fun emptyMetricsProduceNullStatistics() {
        val result = DescriptiveAnalytics.summarize(listOf(entry("empty", null, null, null)))

        assertEquals(0, result.mood.count)
        assertNull(result.mood.average)
        assertNull(result.mood.median)
        assertNull(result.mood.minimum)
        assertNull(result.mood.maximum)
        assertNull(result.mood.latest)
        assertNull(result.mood.changeFromPreviousSeven)
    }


    @Test
    fun excludesNonFiniteValuesFromEverySummaryStatistic() {
        val entries = listOf(
            entry("nan", mood = Double.NaN, energy = Double.POSITIVE_INFINITY, stress = null),
            entry("latest", mood = 10.0, energy = 5.0, stress = null),
            entry("positive-infinity", mood = Double.POSITIVE_INFINITY, energy = Double.NaN, stress = null),
            entry("eight", mood = 8.0, energy = 3.0, stress = null),
            entry("six", mood = 6.0, energy = 2.0, stress = null),
            entry("four", mood = 4.0, energy = 1.0, stress = null),
            entry("two", mood = 2.0, energy = Double.NEGATIVE_INFINITY, stress = null)
        ) + (1..7).map { value ->
            entry("previous-$value", mood = 4.0, energy = 4.0, stress = null)
        }

        val result = DescriptiveAnalytics.summarize(entries)

        assertEquals(12, result.mood.count)
        assertEquals(58.0 / 12.0, result.mood.average!!, 0.000001)
        assertEquals(5.0, result.mood.median!!, 0.0)
        assertEquals(2.0, result.mood.minimum!!, 0.0)
        assertEquals(10.0, result.mood.maximum!!, 0.0)
        assertEquals(10.0, result.mood.latest!!, 0.0)
        assertEquals(2.0, result.mood.changeFromPreviousSeven!!, 0.0)

        assertEquals(12, result.energy.count)
        assertEquals(2.0, result.energy.latest!!, 0.0)
        assertEquals(2.0, result.energy.minimum!!, 0.0)
    }

    private fun entry(id: String, mood: Double?, energy: Double?, stress: Double?, occurredAtLocal: String = "2026-01-01T09:00") = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = occurredAtLocal,
        timeZoneId = "UTC",
        mood = mood,
        energy = energy,
        stress = stress,
        sourceRowNumber = 1,
        sourceBatchId = "test-batch",
        importedAtEpochMs = 0L
    )
}
