package com.mindsictrakcer.app.domain.notifications

import java.time.LocalDate

/** In-app notification policy for user-triggered rules and deterministic insights. */
object LocalNotificationPolicy {
    const val DEFAULT_MAX_SUBSTANTIVE_PER_DAY = 3
    const val NOTIFICATION_CENTER_LIMIT = 25

    fun remainingForToday(alreadyCreated: Int): Int =
        (DEFAULT_MAX_SUBSTANTIVE_PER_DAY - alreadyCreated.coerceAtLeast(0)).coerceAtLeast(0)

    fun ruleDeduplicationKey(ruleId: String, date: LocalDate): String =
        "rule:$ruleId:$date"
}
