package com.mindsictrakcer.app.domain.markers

import com.mindsictrakcer.app.data.db.InsightEntity
import java.time.LocalDate

enum class MarkerInsightTemporalRelation {
    BEFORE,
    AFTER,
    BOTH
}

data class MarkerInsightOverlay(
    val insight: InsightEntity,
    val relation: MarkerInsightTemporalRelation
)

/**
 * Associates persisted descriptive insights with a marker comparison only when
 * their explicit calendar period overlaps one or both comparison windows.
 * This is a presentation-level temporal association: it does not persist a marker
 * relation, change insight lifecycle, or infer causality.
 */
object MarkerInsightOverlayEngine {
    fun findRelated(
        comparison: MarkerPeriodComparison,
        insights: List<InsightEntity>
    ): List<MarkerInsightOverlay> = insights.mapNotNull { insight ->
        if (insight.status != "NEW") return@mapNotNull null
        val start = insight.periodStart?.let(::parseDate) ?: return@mapNotNull null
        val end = insight.periodEnd?.let(::parseDate) ?: return@mapNotNull null
        if (end.isBefore(start)) return@mapNotNull null

        val overlapsBefore = !end.isBefore(comparison.beforeStart) &&
            !start.isAfter(comparison.beforeEnd)
        val overlapsAfter = !end.isBefore(comparison.afterStart) &&
            !start.isAfter(comparison.afterEnd)
        val relation = when {
            overlapsBefore && overlapsAfter -> MarkerInsightTemporalRelation.BOTH
            overlapsBefore -> MarkerInsightTemporalRelation.BEFORE
            overlapsAfter -> MarkerInsightTemporalRelation.AFTER
            else -> return@mapNotNull null
        }
        MarkerInsightOverlay(insight, relation)
    }.sortedWith(
        compareByDescending<MarkerInsightOverlay> { it.insight.detectedAtEpochMs }
            .thenBy { it.insight.id }
    )

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value) }.getOrNull()
}
