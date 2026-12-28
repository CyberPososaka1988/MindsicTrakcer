package com.mindsictrakcer.app.domain.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class NotificationTimePolicyTest {
    private val overnight = QuietHoursWindow(
        enabled = true,
        start = LocalTime.of(22, 0),
        end = LocalTime.of(8, 0)
    )

    @Test
    fun recognizesQuietHoursAcrossMidnight() {
        assertTrue(NotificationTimePolicy.isQuietHours(LocalDateTime.parse("2026-12-26T23:00"), overnight))
        assertTrue(NotificationTimePolicy.isQuietHours(LocalDateTime.parse("2026-12-27T02:00"), overnight))
        assertFalse(NotificationTimePolicy.isQuietHours(LocalDateTime.parse("2026-12-27T08:00"), overnight))
        assertFalse(NotificationTimePolicy.isQuietHours(LocalDateTime.parse("2026-12-27T12:00"), overnight))
    }

    @Test
    fun computesDelayUntilOvernightQuietWindowEnds() {
        assertEquals(
            6L * 60L * 60L * 1000L,
            NotificationTimePolicy.delayUntilQuietHoursEnd(
                LocalDateTime.parse("2026-12-27T02:00"),
                overnight
            )
        )
        assertEquals(
            9L * 60L * 60L * 1000L,
            NotificationTimePolicy.delayUntilQuietHoursEnd(
                LocalDateTime.parse("2026-12-26T23:00"),
                overnight
            )
        )
    }

    @Test
    fun supportsSameDayQuietWindowAndDisabledWindow() {
        val daytime = QuietHoursWindow(true, LocalTime.of(12, 0), LocalTime.of(14, 0))
        assertTrue(NotificationTimePolicy.isQuietHours(LocalDateTime.parse("2026-12-26T13:00"), daytime))
        assertEquals(
            60L * 60L * 1000L,
            NotificationTimePolicy.delayUntilQuietHoursEnd(
                LocalDateTime.parse("2026-12-26T13:00"),
                daytime
            )
        )
        assertFalse(
            NotificationTimePolicy.isQuietHours(
                LocalDateTime.parse("2026-12-26T23:00"),
                daytime.copy(enabled = false)
            )
        )
    }
}
