package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate

/** Calendar-day ranges used by the descriptive analytics overview. */
enum class AnalyticsPeriodPreset(val label: String, val days: Long?) {
    LAST_7_DAYS("7 дн.", 7),
    LAST_30_DAYS("30 дн.", 30),
    LAST_90_DAYS("90 дн.", 90),
    ALL_HISTORY("Всё", null)
}

object AnalyticsPeriodFilter {
    /** Keeps newest-first ordering and includes both boundary dates for rolling windows. */
    fun filter(
        entries: List<MoodEntryEntity>,
        period: AnalyticsPeriodPreset,
        today: LocalDate
    ): List<MoodEntryEntity> {
        val days = period.days ?: return entries
        val firstIncludedDay = today.minusDays(days - 1)
        return entries.filter { entry ->
            val date = runCatching { LocalDate.parse(entry.occurredAtLocal.take(10)) }.getOrNull()
            date != null && !date.isBefore(firstIncludedDay) && !date.isAfter(today)
        }
    }
}
