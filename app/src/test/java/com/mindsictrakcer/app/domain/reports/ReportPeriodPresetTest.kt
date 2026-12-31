package com.mindsictrakcer.app.domain.reports

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReportPeriodPresetTest {
    @Test
    fun rollingPresetsIncludeTodayAndUseInclusiveDayCounts() {
        val today = LocalDate.parse("2024-02-29")

        assertRange(ReportPeriodPreset.TODAY, today, today)
        assertRange(ReportPeriodPreset.LAST_3_DAYS, today.minusDays(2), today)
        assertRange(ReportPeriodPreset.LAST_7_DAYS, today.minusDays(6), today)
        assertRange(ReportPeriodPreset.LAST_30_DAYS, today.minusDays(29), today)
    }

    @Test
    fun calendarPresetsStartAtCurrentMonthQuarterAndYearBoundaries() {
        val today = LocalDate.parse("2024-05-17")

        assertRange(ReportPeriodPreset.THIS_MONTH, LocalDate.parse("2024-05-01"), today)
        assertRange(ReportPeriodPreset.THIS_QUARTER, LocalDate.parse("2024-04-01"), today)
        assertRange(ReportPeriodPreset.THIS_YEAR, LocalDate.parse("2024-01-01"), today)
    }

    @Test
    fun calendarPresetLabelsStayCompactForMobileButtons() {
        assertEquals("Месяц", ReportPeriodPreset.THIS_MONTH.label)
        assertEquals("Квартал", ReportPeriodPreset.THIS_QUARTER.label)
        assertEquals("Год", ReportPeriodPreset.THIS_YEAR.label)
    }

    @Test
    fun quarterBoundariesAreCorrectForAllFourQuarters() {
        val cases = mapOf(
            "2024-01-31" to "2024-01-01",
            "2024-04-01" to "2024-04-01",
            "2024-08-19" to "2024-07-01",
            "2024-12-31" to "2024-10-01"
        )
        cases.forEach { (date, expectedStart) ->
            val today = LocalDate.parse(date)
            assertEquals(LocalDate.parse(expectedStart), ReportPeriodPreset.THIS_QUARTER.resolve(today).startDate)
        }
    }

    private fun assertRange(preset: ReportPeriodPreset, start: LocalDate, end: LocalDate) {
        val range = preset.resolve(end)
        assertEquals(start, range.startDate)
        assertEquals(end, range.endDate)
    }
}
