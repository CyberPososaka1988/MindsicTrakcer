package com.mindsictrakcer.app.data.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mindsictrakcer.app.data.importer.SyncInterval
import com.mindsictrakcer.app.domain.notifications.NotificationTimePolicy
import com.mindsictrakcer.app.domain.notifications.QuietHoursWindow
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object RuleEvaluationScheduler {
    const val FLUSH_PENDING_ONLY = "flush_pending_only"
    private const val PERIODIC_WORK_NAME = "mindsic-rule-evaluation-periodic"
    private const val DEFERRED_WORK_NAME = "mindsic-rule-notification-deferred"

    /** WorkManager execution is inexact and can be deferred by Doze and OEM battery policies. */
    fun schedule(
        context: Context,
        interval: SyncInterval,
        quietHours: QuietHoursWindow
    ) {
        val delay = NotificationTimePolicy.delayUntilQuietHoursEnd(LocalDateTime.now(), quietHours)
        val request = PeriodicWorkRequestBuilder<RuleEvaluationWorker>(
            interval.workManagerIntervalMillis,
            TimeUnit.MILLISECONDS
        )
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(PERIODIC_WORK_NAME)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun scheduleDeferredDelivery(context: Context, delayMillis: Long) {
        val request = OneTimeWorkRequestBuilder<RuleEvaluationWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(60_000L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(FLUSH_PENDING_ONLY to true))
            .addTag(DEFERRED_WORK_NAME)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            DEFERRED_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}
