package com.mindsictrakcer.app.data.db

import com.mindsictrakcer.app.data.backup.DatabaseBackupManager

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

@Database(
    entities = [
        MoodEntryEntity::class,
        ListeningEventEntity::class,
        SyncHistoryEntity::class,
        ImportBatchEntity::class,
        InsightEntity::class,
        CustomRuleEntity::class,
        NotificationTemplateEntity::class,
        NotificationHistoryEntity::class,
        MarkerEntity::class,
        ExperimentEntity::class,
        AppSettingEntity::class,
        SavedReportEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class MindsicDatabase : RoomDatabase() {
    abstract fun moodEntryDao(): MoodEntryDao
    abstract fun importBatchDao(): ImportBatchDao
    abstract fun listeningEventDao(): ListeningEventDao
    abstract fun syncHistoryDao(): SyncHistoryDao
    abstract fun insightDao(): InsightDao
    abstract fun customRuleDao(): CustomRuleDao
    abstract fun notificationHistoryDao(): NotificationHistoryDao
    abstract fun experimentDao(): ExperimentDao
    abstract fun savedReportDao(): SavedReportDao
    abstract fun markerDao(): MarkerDao

    companion object {
        const val DATABASE_NAME = "mindsic.db"

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // A matching key is not proof that two legacy rows are the same real-world event.
                // Keep every row; make only the additional colliding keys unique before indexing.
                database.execSQL(
                    "UPDATE listening_events SET deduplication_key = " +
                        "deduplication_key || '#migration-preserved:' || rowid " +
                        "WHERE rowid NOT IN (SELECT MIN(rowid) FROM listening_events GROUP BY deduplication_key)"
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_listening_events_deduplication_key " +
                        "ON listening_events(deduplication_key)"
                )
            }
        }

        @Volatile private var instance: MindsicDatabase? = null

        fun get(context: Context): MindsicDatabase = instance ?: synchronized(this) {
            instance ?: run {
                val appContext = context.applicationContext
                val shouldApplyRestoreSettings = recoverInterruptedRestore(appContext)
                val current = appContext.getDatabasePath(DATABASE_NAME)
                val previous = File(current.parentFile, "$DATABASE_NAME.previous")
                val freshInstallRestorePending =
                    DatabaseBackupManager.hasFreshInstallRestorePending(appContext)
                val mustValidateRestore = previous.isFile || freshInstallRestorePending
                var applyRestoredSettings = shouldApplyRestoreSettings
                val opened = if (mustValidateRestore) {
                    try {
                        buildAndValidate(appContext)
                    } catch (openError: Exception) {
                        if (!previous.isFile) throw openError
                        applyRestoredSettings = false
                        rollbackToPreviousAndOpen(appContext, openError)
                    }
                } else {
                    buildDatabase(appContext)
                }
                if (mustValidateRestore || previous.isFile) {
                    try {
                        runBlocking(Dispatchers.IO) {
                            DatabaseBackupManager.completeRestoreRecovery(
                                appContext,
                                applySettings = applyRestoredSettings
                            )
                        }
                    } catch (recoveryError: Exception) {
                        opened.close()
                        throw recoveryError
                    }
                }
                opened.also { instance = it }
            }
        }

        /** Opens and validates a staged restore without discarding its rollback file. */
        fun getForRestore(context: Context): MindsicDatabase = instance ?: synchronized(this) {
            instance ?: buildAndValidate(context.applicationContext).also { instance = it }
        }

        /**
         * Restore uses a same-directory .previous file as a rollback point. If Android
         * kills the process between the file swap and the final integrity check, recover
         * that previous database before Room opens the database on the next launch.
         */
        private fun buildDatabase(context: Context): MindsicDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MindsicDatabase::class.java,
                DATABASE_NAME
            ).addMigrations(MIGRATION_1_2).build()

        private fun buildAndValidate(context: Context): MindsicDatabase {
            val database = buildDatabase(context)
            return try {
                // get() is called from Compose's main thread. Open Room on IO so that
                // validation does not violate Room's main-thread query policy.
                // Keep the call synchronous here because startup must know whether rollback is needed.
                runBlocking(Dispatchers.IO) {
                    database.openHelper.writableDatabase
                }
                database
            } catch (error: Exception) {
                database.close()
                throw error
            }
        }

        private fun rollbackToPreviousAndOpen(
            context: Context,
            originalOpenError: Exception
        ): MindsicDatabase {
            val current = context.getDatabasePath(DATABASE_NAME)
            val previous = File(current.parentFile, "$DATABASE_NAME.previous")
            if (!previous.isFile || !isValidDatabase(previous)) throw originalOpenError

            deleteDatabaseAndSidecars(current)
            try {
                // Keep .previous intact until Room has opened and validated this copy.
                // If the process is interrupted while copying, the next startup can retry
                // from the untouched rollback file.
                previous.copyTo(current, overwrite = true)
            } catch (copyError: Exception) {
                throw IllegalStateException(
                    "Не удалось вернуть предыдущую базу; rollback-файл сохранён.",
                    copyError
                )
            }

            return try {
                buildAndValidate(context)
            } catch (rollbackError: Exception) {
                throw IllegalStateException(
                    "Предыдущая база возвращена на место, но Room не смог её открыть. Файл базы сохранён.",
                    rollbackError
                )
            }
        }

        private fun deleteDatabaseAndSidecars(database: File) {
            listOf(
                File(database.path + "-wal"),
                File(database.path + "-shm"),
                File(database.path + "-journal")
            ).forEach { sidecar ->
                if (sidecar.exists() && !sidecar.delete()) {
                    throw IllegalStateException("Не удалось удалить временный файл базы данных: ${sidecar.name}.")
                }
            }
            if (database.exists() && !database.delete()) {
                throw IllegalStateException("Не удалось удалить невалидный файл базы данных.")
            }
        }

        /**
         * If the replacement passes SQLite integrity, keep .previous until Room has opened
         * it and validated the schema. A SQLite-valid file can still have an incompatible
         * Room schema or identity hash.
         */
        private fun recoverInterruptedRestore(context: Context): Boolean {
            val current = context.getDatabasePath(DATABASE_NAME)
            val directory = current.parentFile ?: return false
            val previous = File(directory, "$DATABASE_NAME.previous")
            if (!previous.isFile) {
                // An orphaned replacement file is not the live database; cleanup failure
                // must not prevent Room from opening an otherwise valid current database.
                DatabaseBackupManager.discardRestoreTemporaryFiles(context)
                return DatabaseBackupManager.discardUnstartedRestoreMarker(context)
            }

            val currentIsValid = current.isFile &&
                isValidDatabase(current) &&
                DatabaseBackupManager.hasValidRestoreMarker(context)
            val previousIsValid = isValidDatabase(previous)
            when {
                currentIsValid -> {
                    // Keep the rollback file until Room has opened the replacement schema.
                    DatabaseBackupManager.discardRestoreTemporaryFiles(context)
                    return true
                }
                previousIsValid -> {
                    deleteDatabaseAndSidecars(current)
                    try {
                        // Do not consume the rollback file until get() forces Room to
                        // validate the recovered schema. A partial copy is retryable.
                        previous.copyTo(current, overwrite = true)
                    } catch (copyError: Exception) {
                        throw IllegalStateException(
                            "Не удалось скопировать предыдущую базу после прерванного восстановления; rollback-файл сохранён.",
                            copyError
                        )
                    }
                    DatabaseBackupManager.discardRestoreTemporaryFiles(context)
                    return false
                }
                else -> throw IllegalStateException(
                    "Текущая база и резервная копия предыдущей базы повреждены. Файлы сохранены для ручного восстановления."
                )
            }
        }

        private fun isValidDatabase(file: File): Boolean = runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    cursor.moveToFirst() && cursor.getString(0) == "ok" && db.version in 1..2
                }
            }
        }.getOrDefault(false)

        fun closeForRestore() = synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}
