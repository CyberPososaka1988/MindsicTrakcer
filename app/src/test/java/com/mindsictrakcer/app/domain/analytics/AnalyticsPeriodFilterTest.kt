package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AnalyticsPeriodFilterTest {
    private val today = LocalDate.parse("2026-12-29")

    @Test
    fun rollingWindowIncludesBothBoundariesAndExcludesOlderFutureAndInvalidDates() {
        val entries = listOf(
            entry("today", "2026-12-29T08:00"),
            entry("first-included", "2026-12-23T19:00"),
            entry("too-old", "2026-12-22T23:59"),
            entry("future", "2026-12-30T09:00"),
            entry("invalid", "unknown")
        )

        val result = AnalyticsPeriodFilter.filter(entries, AnalyticsPeriodPreset.LAST_7_DAYS, today)

        assertEquals(listOf("today", "first-included"), result.map { it.id })
    }

    @Test
    fun allHistoryPreservesAllRecordsAndOriginalOrder() {
        val entries = listOf(
            entry("newest", "2026-12-29T08:00"),
            entry("older", "not-a-date")
        )

        val result = AnalyticsPeriodFilter.filter(entries, AnalyticsPeriodPreset.ALL_HISTORY, today)

        assertEquals(listOf("newest", "older"), result.map { it.id })
    }

    @Test
    fun thirtyAndNinetyDayPresetsUseCalendarDaysIncludingToday() {
        val entries = listOf(
            entry("30-days", "2026-11-30T12:00"),
            entry("31-days", "2026-11-29T12:00"),
            entry("90-days", "2026-10-01T12:00"),
            entry("91-days", "2026-09-30T12:00")
        )

        assertEquals(
            listOf("30-days"),
            AnalyticsPeriodFilter.filter(entries, AnalyticsPeriodPreset.LAST_30_DAYS, today).map { it.id }
        )
        assertEquals(
            listOf("30-days", "31-days", "90-days"),
            AnalyticsPeriodFilter.filter(entries, AnalyticsPeriodPreset.LAST_90_DAYS, today).map { it.id }
        )
    }

    private fun entry(id: String, occurredAtLocal: String) = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = occurredAtLocal,
        timeZoneId = "UTC",
        mood = 5.0,
        energy = 5.0,
        stress = 5.0,
        sourceRowNumber = 1,
        sourceBatchId = "test-batch",
        importedAtEpochMs = 0L
    )
}
