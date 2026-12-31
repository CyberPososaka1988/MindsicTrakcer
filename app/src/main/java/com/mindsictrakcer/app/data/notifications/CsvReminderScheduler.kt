package com.mindsictrakcer.app.data.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mindsictrakcer.app.data.importer.CsvReminderSchedule
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** One persisted one-time work chain advances through the user's daily reminder times. */
object CsvReminderScheduler {
    const val SLOT_KEY = "csv_reminder_slot"
    private const val UNIQUE_WORK_NAME = "mindsic-csv-export-reminder"

    fun schedule(
        context: Context,
        rawTimes: String,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP
    ) {
        val now = LocalDateTime.now()
        val next = CsvReminderSchedule.parse(rawTimes).nextOccurrence(now)
        val manager = WorkManager.getInstance(context.applicationContext)
        if (next == null) {
            manager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val delay = Duration.between(now, next).toMillis().coerceAtLeast(1_000L)
        val request = OneTimeWorkRequestBuilder<CsvReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(SLOT_KEY to next.toLocalTime().toString()))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(UNIQUE_WORK_NAME)
            .build()
        manager.enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
    }

    fun scheduleNext(context: Context, rawTimes: String) {
        schedule(context, rawTimes, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }
}
