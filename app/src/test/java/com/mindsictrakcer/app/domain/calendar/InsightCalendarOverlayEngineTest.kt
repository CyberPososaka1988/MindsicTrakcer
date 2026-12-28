package com.mindsictrakcer.app.domain.calendar

import com.mindsictrakcer.app.data.db.InsightEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class InsightCalendarOverlayEngineTest {
    @Test
    fun mapsOnlyActiveInsightPeriodsToTheirExplicitInclusiveCalendarDays() {
        val active = insight("active", "2024-02-28", "2024-03-02")
        val dismissed = insight("dismissed", "2024-02-29", "2024-02-29").copy(status = "DISMISSED")
        val malformed = insight("malformed", "unknown", "2024-02-29")
        val reversed = insight("reversed", "2024-03-02", "2024-02-28")

        val counts = InsightCalendarOverlayEngine.countsByDate(listOf(active, dismissed, malformed, reversed), YearMonth.of(2024, 2))

        assertEquals(mapOf(LocalDate.parse("2024-02-28") to 1, LocalDate.parse("2024-02-29") to 1), counts)
        assertEquals(listOf("active"), InsightCalendarOverlayEngine.forDate(listOf(active, dismissed), LocalDate.parse("2024-02-29")).map { it.id })
        assertTrue(InsightCalendarOverlayEngine.forDate(listOf(active), LocalDate.parse("2024-03-03")).isEmpty())
    }

    @Test
    fun countsOverlappingInsightsIndependentlyAndClipsLongPeriodsToMonth() {
        val first = insight("first", "2024-01-01", "2024-02-02")
        val second = insight("second", "2024-02-02", "2024-02-04")

        val counts = InsightCalendarOverlayEngine.countsByDate(listOf(first, second), YearMonth.of(2024, 2))

        assertEquals(1, counts[LocalDate.parse("2024-02-01")])
        assertEquals(2, counts[LocalDate.parse("2024-02-02")])
        assertEquals(1, counts[LocalDate.parse("2024-02-04")])
        assertEquals(4, counts.size)
    }

    private fun insight(id: String, start: String, end: String) = InsightEntity(
        id = id, title = "Insight $id", description = "Description",
        periodStart = start, periodEnd = end, sampleSize = 3,
        coefficient = null, pValue = null, confidence = "DESCRIPTIVE",
        status = "NEW", detectedAtEpochMs = 0L, limitations = null
    )
}