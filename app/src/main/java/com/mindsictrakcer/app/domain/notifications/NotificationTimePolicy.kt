package com.mindsictrakcer.app.domain.notifications

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

data class QuietHoursWindow(
    val enabled: Boolean,
    val start: LocalTime,
    val end: LocalTime
)

/** Handles both same-day and overnight quiet-hour windows using local wall-clock time. */
object NotificationTimePolicy {
    fun isQuietHours(now: LocalDateTime, window: QuietHoursWindow): Boolean {
        if (!window.enabled || window.start == window.end) return false
        val time = now.toLocalTime()
        return if (window.start.isBefore(window.end)) {
            !time.isBefore(window.start) && time.isBefore(window.end)
        } else {
            !time.isBefore(window.start) || time.isBefore(window.end)
        }
    }

    /** Returns zero outside quiet hours; otherwise returns the delay until the configured end. */
    fun delayUntilQuietHoursEnd(now: LocalDateTime, window: QuietHoursWindow): Long {
        if (!isQuietHours(now, window)) return 0L
        val endDate = when {
            window.start.isAfter(window.end) && !now.toLocalTime().isBefore(window.start) ->
                now.toLocalDate().plusDays(1)
            else -> now.toLocalDate()
        }
        return Duration.between(now, endDate.atTime(window.end))
            .toMillis()
            .coerceAtLeast(60_000L)
    }
}
