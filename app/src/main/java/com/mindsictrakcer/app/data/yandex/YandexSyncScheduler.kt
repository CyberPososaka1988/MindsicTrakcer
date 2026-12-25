package com.mindsictrakcer.app.data.yandex

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object YandexSyncScheduler {
    const val MIN_INTERVAL_HOURS = 1L
    const val MAX_INTERVAL_HOURS = 336L
    const val DEFAULT_INTERVAL_HOURS = 24L
    private const val UNIQUE_WORK_NAME = "yandex-music-periodic-sync"

    fun schedule(context: Context, intervalHours: Long = DEFAULT_INTERVAL_HOURS) {
        require(intervalHours in MIN_INTERVAL_HOURS..MAX_INTERVAL_HOURS)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<YandexMusicSyncWorker>(
            intervalHours,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(UNIQUE_WORK_NAME)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
