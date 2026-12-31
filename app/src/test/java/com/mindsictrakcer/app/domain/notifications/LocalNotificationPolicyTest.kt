package com.mindsictrakcer.app.domain.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LocalNotificationPolicyTest {
    @Test
    fun appliesDailySubstantiveNotificationLimit() {
        assertEquals(3, LocalNotificationPolicy.remainingForToday(0))
        assertEquals(1, LocalNotificationPolicy.remainingForToday(2))
        assertEquals(0, LocalNotificationPolicy.remainingForToday(3))
        assertEquals(0, LocalNotificationPolicy.remainingForToday(10))
    }

    @Test
    fun producesStableRuleAndDateDeduplicationKey() {
        val date = LocalDate.parse("2026-12-26")
        assertEquals("rule:r-1:2026-12-26", LocalNotificationPolicy.ruleDeduplicationKey("r-1", date))
        assertEquals(
            LocalNotificationPolicy.ruleDeduplicationKey("r-1", date),
            LocalNotificationPolicy.ruleDeduplicationKey("r-1", date)
        )
        assertNotEquals(LocalNotificationPolicy.ruleDeduplicationKey("r-1", date), LocalNotificationPolicy.ruleDeduplicationKey("r-2", date))
        assertNotEquals(LocalNotificationPolicy.ruleDeduplicationKey("r-1", date), LocalNotificationPolicy.ruleDeduplicationKey("r-1", date.plusDays(1)))
    }

    private fun assertNotEquals(expected: Any, actual: Any) {
        org.junit.Assert.assertNotEquals(expected, actual)
    }
}
