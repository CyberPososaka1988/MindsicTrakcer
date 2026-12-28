package com.mindsictrakcer.app.data.yandex

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mindsictrakcer.app.data.importer.SyncInterval
import java.util.concurrent.TimeUnit

object YandexSyncScheduler {
    const val DEFAULT_INTERVAL = "24:00:00"
    private const val UNIQUE_WORK_NAME = "yandex-music-periodic-sync"

    /**
     * The user-facing interval supports HH:MM:SS up to 336 hours. WorkManager
     * has a 15-minute periodic minimum, so shorter values are clamped by SyncInterval.
     * Execution remains inexact under Doze and OEM power management.
     */
    fun schedule(context: Context, interval: SyncInterval = SyncInterval.parse(DEFAULT_INTERVAL)) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<YandexMusicSyncWorker>(
            interval.workManagerIntervalMillis,
            TimeUnit.MILLISECONDS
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
