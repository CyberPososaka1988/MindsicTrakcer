package com.mindsictrakcer.app.data.yandex

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.security.TokenVault
import kotlinx.coroutines.CancellationException

/**
 * Local periodic sync. WorkManager execution is inexact and may be deferred by Doze/OEM
 * power management; the UI must never promise wall-clock execution.
 */
class YandexMusicSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val token = runCatching { TokenVault(applicationContext).readYandexToken() }
            .getOrElse { return Result.failure() }
            ?.takeIf { it.isNotBlank() }
            ?: return Result.success()

        return try {
            val database = MindsicDatabase.get(applicationContext)
            YandexSyncRepository(database).sync(HttpYandexMusicDataSource(token))
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (YandexSyncRetryPolicy.shouldRetry(error, runAttemptCount)) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}
