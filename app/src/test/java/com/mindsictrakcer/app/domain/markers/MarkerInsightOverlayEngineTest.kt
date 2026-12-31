package com.mindsictrakcer.app.domain.markers

import com.mindsictrakcer.app.data.db.InsightEntity
import com.mindsictrakcer.app.data.db.MarkerEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkerInsightOverlayEngineTest {
    private val marker = MarkerEntity(
        id = "marker",
        occurredAtLocal = "2026-03-10T18:30:00",
        title = "Событие",
        description = null,
        createdAtEpochMs = 0L
    )
    private val comparison = MarkerPeriodComparisonEngine.analyze(
        marker = marker,
        windowDays = 7,
        moodEntries = emptyList<MoodEntryEntity>(),
        musicEvents = emptyList()
    )

    @Test
    fun linksInsightsToBeforeAndAfterWindowsByExplicitPeriodOverlap() {
        val before = insight("before", "2026-03-04", "2026-03-06", detectedAt = 1L)
        val after = insight("after", "2026-03-14", "2026-03-16", detectedAt = 2L)
        val unrelated = insight("unrelated", "2026-02-01", "2026-02-02")

        val result = MarkerInsightOverlayEngine.findRelated(comparison, listOf(before, after, unrelated))

        assertEquals(2, result.size)
        assertEquals("after", result[0].insight.id)
        assertEquals(MarkerInsightTemporalRelation.AFTER, result[0].relation)
        assertEquals("before", result[1].insight.id)
        assertEquals(MarkerInsightTemporalRelation.BEFORE, result[1].relation)
    }

    @Test
    fun classifiesAnInsightSpanningBothWindowsWithoutTreatingMarkerDayAsEvidence() {
        val spanning = insight("spanning", "2026-03-03", "2026-03-17")

        val result = MarkerInsightOverlayEngine.findRelated(comparison, listOf(spanning))

        assertEquals(1, result.size)
        assertEquals(MarkerInsightTemporalRelation.BOTH, result.single().relation)
    }

    @Test
    fun ignoresDismissedMalformedAndReversedInsightPeriods() {
        val dismissed = insight("dismissed", "2026-03-04", "2026-03-06").copy(status = "DISMISSED")
        val malformed = insight("malformed", "not-a-date", "2026-03-06")
        val reversed = insight("reversed", "2026-03-16", "2026-03-14")

        val result = MarkerInsightOverlayEngine.findRelated(comparison, listOf(dismissed, malformed, reversed))

        assertTrue(result.isEmpty())
    }

    private fun insight(
        id: String,
        start: String,
        end: String,
        detectedAt: Long = 0L
    ) = InsightEntity(
        id = id,
        title = "Наблюдение $id",
        description = "Описательное наблюдение",
        periodStart = start,
        periodEnd = end,
        sampleSize = 4,
        coefficient = null,
        pValue = null,
        confidence = "DESCRIPTIVE",
        status = "NEW",
        detectedAtEpochMs = detectedAt,
        limitations = "Не является причинным выводом."
    )
}
