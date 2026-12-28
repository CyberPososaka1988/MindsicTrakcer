package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.DailyListeningCount
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DashboardDailyMetrics(
    val date: LocalDate,
    val mood: Double?,
    val energy: Double?,
    val stress: Double?,
    val musicEventCount: Int?
)

data class DashboardTimeline(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val days: List<DashboardDailyMetrics>
)

object DashboardTimelineEngine {
    val SUPPORTED_PERIOD_DAYS = listOf(7, 30, 90, 365)

    fun build(
        entries: List<MoodEntryEntity>,
        startDate: LocalDate,
        endDate: LocalDate,
        musicActivity: List<DailyListeningCount> = emptyList()
    ): DashboardTimeline {
        require(!endDate.isBefore(startDate)) { "Dashboard timeline end date must not precede its start date." }

        val entriesByDay = entries.mapNotNull { entry ->
            val date = runCatching { LocalDate.parse(entry.occurredAtLocal.take(10)) }.getOrNull()
                ?: return@mapNotNull null
            if (date.isBefore(startDate) || date.isAfter(endDate)) return@mapNotNull null
            date to entry
        }.groupBy({ it.first }, { it.second })

        val musicByDay = musicActivity.mapNotNull { activity ->
            val date = runCatching { LocalDate.parse(activity.day) }.getOrNull()
                ?: return@mapNotNull null
            if (date.isBefore(startDate) || date.isAfter(endDate)) return@mapNotNull null
            date to activity.eventCount
        }.groupBy({ it.first }, { it.second })

        val dayCount = ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1
        val days = (0 until dayCount).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            val rows = entriesByDay[date].orEmpty()
            fun mean(selector: (MoodEntryEntity) -> Double?): Double? =
                rows.mapNotNull { row -> selector(row)?.takeIf(Double::isFinite) }
                    .takeIf { it.isNotEmpty() }
                    ?.average()

            DashboardDailyMetrics(
                date = date,
                mood = mean { it.mood },
                energy = mean { it.energy },
                stress = mean { it.stress },
                musicEventCount = musicByDay[date]?.sum()
            )
        }
        return DashboardTimeline(startDate, endDate, days)
    }
}
