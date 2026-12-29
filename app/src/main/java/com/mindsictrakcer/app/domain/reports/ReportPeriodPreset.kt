package com.mindsictrakcer.app.domain.reports

import java.time.LocalDate

data class ReportDateRange(
    val startDate: LocalDate,
    val endDate: LocalDate
)

/** Ready-to-use report ranges. Rolling presets include today; calendar presets start at the current period boundary. */
enum class ReportPeriodPreset(val label: String) {
    TODAY("1 день"),
    LAST_3_DAYS("3 дня"),
    LAST_7_DAYS("7 дней"),
    LAST_30_DAYS("30 дней"),
    THIS_MONTH("Этот месяц"),
    THIS_QUARTER("Этот квартал"),
    THIS_YEAR("Этот год");

    fun resolve(today: LocalDate): ReportDateRange {
        val start = when (this) {
            TODAY -> today
            LAST_3_DAYS -> today.minusDays(2)
            LAST_7_DAYS -> today.minusDays(6)
            LAST_30_DAYS -> today.minusDays(29)
            THIS_MONTH -> today.withDayOfMonth(1)
            THIS_QUARTER -> today.withMonth(((today.monthValue - 1) / 3) * 3 + 1).withDayOfMonth(1)
            THIS_YEAR -> today.withDayOfYear(1)
        }
        return ReportDateRange(startDate = start, endDate = today)
    }
}
