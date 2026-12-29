package com.mindsictrakcer.app.data.importer

import java.time.LocalDateTime
import java.time.LocalTime

data class CsvReminderSchedule private constructor(val times: List<LocalTime>) {
    fun nextOccurrence(now: LocalDateTime): LocalDateTime? {
        val nextToday = times.firstOrNull { it.isAfter(now.toLocalTime()) }
        return nextToday?.atDate(now.toLocalDate())
            ?: times.firstOrNull()?.atDate(now.toLocalDate().plusDays(1))
    }

    companion object {
        const val DEFAULT = "09:00,15:00,22:00"
        const val MAX_REMINDERS_PER_DAY = 8

        fun parse(value: String): CsvReminderSchedule {
            if (value.isBlank()) return CsvReminderSchedule(emptyList())
            val parts = value.split(',').map(String::trim)
            require(parts.size <= MAX_REMINDERS_PER_DAY) {
                "Можно указать не более $MAX_REMINDERS_PER_DAY напоминаний в день."
            }
            require(parts.all { it.matches(Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")) }) {
                "Используйте формат HH:mm, например 09:00,15:00,22:00."
            }
            val parsed = parts.map { part ->
                val time = LocalTime.parse(part)
                require(time.hour in 0..23) { "Часы должны быть от 00 до 23." }
                time
            }
            require(parsed.distinct().size == parsed.size) { "Время напоминаний не должно повторяться." }
            return CsvReminderSchedule(parsed.sorted())
        }
    }
}
