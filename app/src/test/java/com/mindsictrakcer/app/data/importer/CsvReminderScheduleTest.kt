package com.mindsictrakcer.app.data.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class CsvReminderScheduleTest {
    @Test
    fun parsesAndSortsDefaultReminderTimes() {
        assertEquals(
            listOf(LocalTime.of(9, 0), LocalTime.of(15, 0), LocalTime.of(22, 0)),
            CsvReminderSchedule.parse("22:00,09:00,15:00").times
        )
    }

    @Test
    fun blankScheduleDisablesReminders() {
        val schedule = CsvReminderSchedule.parse("  ")
        assertEquals(emptyList<LocalTime>(), schedule.times)
        assertNull(schedule.nextOccurrence(LocalDateTime.of(2026, 12, 29, 8, 0)))
    }

    @Test
    fun nextOccurrenceUsesNextTimeToday() {
        val schedule = CsvReminderSchedule.parse("09:00,15:00,22:00")
        assertEquals(
            LocalDateTime.of(2026, 12, 29, 15, 0),
            schedule.nextOccurrence(LocalDateTime.of(2026, 12, 29, 10, 30))
        )
    }

    @Test
    fun nextOccurrenceRollsToTomorrowAfterLastTime() {
        val schedule = CsvReminderSchedule.parse("09:00,15:00,22:00")
        assertEquals(
            LocalDateTime.of(2026, 12, 30, 9, 0),
            schedule.nextOccurrence(LocalDateTime.of(2026, 12, 29, 22, 0))
        )
    }

    @Test
    fun rejectsInvalidAndDuplicateTimes() {
        assertThrows(IllegalArgumentException::class.java) { CsvReminderSchedule.parse("25:00") }
        assertThrows(IllegalArgumentException::class.java) { CsvReminderSchedule.parse("09:00,09:00") }
        assertThrows(IllegalArgumentException::class.java) { CsvReminderSchedule.parse("9:00") }
    }
}
