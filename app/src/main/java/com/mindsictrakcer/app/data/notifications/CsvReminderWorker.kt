package com.mindsictrakcer.app.data.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.NotificationHistoryEntity
import com.mindsictrakcer.app.data.importer.CsvReminderSchedule
import com.mindsictrakcer.app.data.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/** Reminds only when no successful Mind Tracker CSV import has been recorded today. */
class CsvReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val slot = inputData.getString(CsvReminderScheduler.SLOT_KEY)
                ?: return Result.failure()
            val rawTimes = SettingsRepository(applicationContext).csvReminderTimes.first()
            val schedule = CsvReminderSchedule.parse(rawTimes)
            if (schedule.times.isEmpty()) return Result.success()

            val now = LocalDateTime.now()
            val nowEpoch = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val startOfDay = now.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val database = MindsicDatabase.get(applicationContext)
            val latestImport = database.importBatchDao().observeLatest().first()
            val importedSuccessfullyToday = latestImport?.status == "completed" &&
                latestImport.importedAtEpochMs >= startOfDay

            if (!importedSuccessfullyToday) {
                val key = "mindtracker-csv-reminder:${now.toLocalDate()}:$slot"
                val item = NotificationHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    category = "CSV_REMINDER",
                    title = "Напоминание об экспорте Mind Tracker",
                    body = "Сегодня ещё не импортирован CSV из Mind Tracker. Экспортируйте дневник и отправьте файл в Mindsic Tracker.",
                    sentAtEpochMs = nowEpoch,
                    read = false,
                    deduplicationKey = key,
                    insightId = null
                )
                val inserted = database.notificationHistoryDao().insertIfAbsent(item)
                if (inserted != -1L) AndroidNotificationDispatcher.post(applicationContext, item)
            }

            CsvReminderScheduler.scheduleNext(applicationContext, rawTimes)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
