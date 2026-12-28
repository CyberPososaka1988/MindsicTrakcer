package com.mindsictrakcer.app.data.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.settings.SettingsRepository
import com.mindsictrakcer.app.domain.rules.RuleExecutionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Periodic local rule checks; no network access is required. */
class RuleEvaluationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val database = MindsicDatabase.get(applicationContext)
        return try {
            if (inputData.getBoolean(RuleEvaluationScheduler.FLUSH_PENDING_ONLY, false)) {
                RuleNotificationService.flushPending(applicationContext, database)
                return Result.success()
            }

            val settings = SettingsRepository(applicationContext)
            if (!settings.automaticRuleChecksEnabled.first()) return Result.success()

            val end = LocalDate.now()
            val start = end.minusDays(36)
            val (events, moods, rules) = withContext(Dispatchers.IO) {
                Triple(
                    database.listeningEventDao().getForPeriod(start.toString(), end.toString()),
                    database.moodEntryDao().getForPeriod(start.toString(), end.toString()),
                    database.customRuleDao().observeAll().first()
                )
            }
            val execution = withContext(Dispatchers.Default) {
                RuleExecutionEngine.buildContext(events, moods, end)
            }
            val results = withContext(Dispatchers.Default) {
                RuleExecutionEngine.evaluate(rules, execution)
            }
            RuleNotificationService.persistMatchesAndFlush(applicationContext, database, results)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
