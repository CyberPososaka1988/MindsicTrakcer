package com.mindsictrakcer.app.domain.calendar

import com.mindsictrakcer.app.data.db.InsightEntity
import java.time.LocalDate
import java.time.YearMonth

/** Calendar overlay based only on explicit persisted insight period boundaries. */
object InsightCalendarOverlayEngine {
    fun forDate(insights: List<InsightEntity>, date: LocalDate): List<InsightEntity> =
        insights.filter { insight ->
            if (insight.status != "NEW") return@filter false
            val start = insight.periodStart?.let(::parseDate) ?: return@filter false
            val end = insight.periodEnd?.let(::parseDate) ?: return@filter false
            !end.isBefore(start) && date in start..end
        }.sortedWith(
            compareByDescending<InsightEntity> { it.detectedAtEpochMs }.thenBy { it.id }
        )

    fun countsByDate(insights: List<InsightEntity>, month: YearMonth): Map<LocalDate, Int> {
        val monthStart = month.atDay(1)
        val monthEnd = month.atEndOfMonth()
        val counts = mutableMapOf<LocalDate, Int>()
        insights.filter { it.status == "NEW" }.forEach { insight ->
            val start = insight.periodStart?.let(::parseDate) ?: return@forEach
            val end = insight.periodEnd?.let(::parseDate) ?: return@forEach
            if (end.isBefore(start)) return@forEach
            val first = maxOf(start, monthStart)
            val last = minOf(end, monthEnd)
            if (last.isBefore(first)) return@forEach
            var date = first
            while (!date.isAfter(last)) {
                counts[date] = (counts[date] ?: 0) + 1
                date = date.plusDays(1)
            }
        }
        return counts
    }

    private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()
}