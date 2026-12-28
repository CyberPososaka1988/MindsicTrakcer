package com.mindsictrakcer.app.data.notifications

import android.content.Context
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.NotificationHistoryEntity
import com.mindsictrakcer.app.data.settings.SettingsRepository
import com.mindsictrakcer.app.domain.notifications.LocalNotificationPolicy
import com.mindsictrakcer.app.domain.notifications.NotificationTimePolicy
import com.mindsictrakcer.app.domain.notifications.QuietHoursWindow
import com.mindsictrakcer.app.domain.rules.RuleExecutionResult
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Persists rule matches to the local center first. Android delivery is a best-effort
 * transport layered on top of Room; missing permission never deletes the local message.
 */
object RuleNotificationService {
    suspend fun persistMatchesAndFlush(
        context: Context,
        database: MindsicDatabase,
        results: List<RuleExecutionResult>,
        now: LocalDateTime = LocalDateTime.now()
    ) {
        val matches = results.filter { it.matched }
        if (matches.isNotEmpty()) {
            val dao = database.notificationHistoryDao()
            val startOfDay = now.toLocalDate().atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli()
            var remaining = LocalNotificationPolicy.remainingForToday(dao.countSince(startOfDay))
            for (result in matches) {
                if (remaining <= 0) break
                val inserted = dao.insertIfAbsent(
                    NotificationHistoryEntity(
                        id = java.util.UUID.randomUUID().toString(),
                        category = "RULE_PENDING",
                        title = result.ruleName,
                        body = result.explanation,
                        sentAtEpochMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                        read = false,
                        deduplicationKey = LocalNotificationPolicy.ruleDeduplicationKey(
                            result.ruleId,
                            now.toLocalDate()
                        ),
                        insightId = null
                    )
                )
                if (inserted != -1L) remaining--
            }
        }
        flushPending(context, database, now)
    }

    suspend fun flushPending(
        context: Context,
        database: MindsicDatabase,
        now: LocalDateTime = LocalDateTime.now()
    ) {
        val dao = database.notificationHistoryDao()
        val pending = dao.getPendingDelivery()
        if (pending.isEmpty()) return

        val settings = SettingsRepository(context)
        val quietHours = QuietHoursWindow(
            enabled = settings.notificationQuietHoursEnabled.first(),
            start = LocalTime.parse(settings.notificationQuietHoursStart.first()),
            end = LocalTime.parse(settings.notificationQuietHoursEnd.first())
        )
        if (NotificationTimePolicy.isQuietHours(now, quietHours)) {
            RuleEvaluationScheduler.scheduleDeferredDelivery(
                context,
                NotificationTimePolicy.delayUntilQuietHoursEnd(now, quietHours)
            )
            return
        }

        val startOfDay = now.toLocalDate().atStartOfDay(ZoneId.systemDefault())
            .toInstant().toEpochMilli()
        var remaining = LocalNotificationPolicy.remainingForToday(
            dao.countDeliveredSince(startOfDay)
        )
        if (remaining <= 0) {
            RuleEvaluationScheduler.scheduleDeferredDelivery(context, delayUntilNextDay())
            return
        }

        for (item in pending) {
            if (remaining <= 0) break
            if (!AndroidNotificationDispatcher.post(context, item)) break
            dao.markDelivered(item.id)
            remaining--
        }

        if (remaining <= 0 && dao.getPendingDelivery().isNotEmpty()) {
            RuleEvaluationScheduler.scheduleDeferredDelivery(context, delayUntilNextDay())
        }
    }

    private fun delayUntilNextDay(): Long {
        val now = LocalDateTime.now()
        val nextDelivery = now.toLocalDate().plusDays(1).atTime(9, 0)
        return java.time.Duration.between(now, nextDelivery).toMillis().coerceAtLeast(60_000L)
    }
}
