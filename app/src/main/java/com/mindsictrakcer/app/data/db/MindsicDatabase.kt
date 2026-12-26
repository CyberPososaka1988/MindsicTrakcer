package com.mindsictrakcer.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    abstract fun markerDao(): MarkerDao

    companion object {
        const val DATABASE_NAME = "mindsic.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "DELETE FROM listening_events WHERE rowid NOT IN " +
                        "(SELECT MIN(rowid) FROM listening_events GROUP BY deduplication_key)"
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
                recoverInterruptedRestore(context.applicationContext)
                Room.databaseBuilder(
                    context.applicationContext,
                    MindsicDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
        }

        /** Opens the swapped-in database for restore validation without consuming the rollback file. */
        fun getForRestore(context: Context): MindsicDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MindsicDatabase::class.java,
                DATABASE_NAME
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }

        /**
         * Restore uses a same-directory .previous file as a rollback point. If Android
         * kills the process between the file swap and the final integrity check, recover
         * that previous database before Room opens the database on the next launch.
         */
        private fun recoverInterruptedRestore(context: Context) {
            val current = context.getDatabasePath(DATABASE_NAME)
            val directory = current.parentFile ?: return
            val previous = File(directory, "$DATABASE_NAME.previous")
            val temporary = File(directory, "$DATABASE_NAME.restore.tmp")
            if (!previous.isFile) {
                temporary.delete()
                return
            }

            val currentIsValid = current.isFile && isValidDatabase(current)
            val previousIsValid = isValidDatabase(previous)
            when {
                currentIsValid -> previous.delete()
                previousIsValid -> {
                    current.delete()
                    File(current.path + "-wal").delete()
                    File(current.path + "-shm").delete()
                    if (!previous.renameTo(current)) {
                        throw IllegalStateException("Не удалось восстановить предыдущую базу после прерванного восстановления.")
                    }
                }
                else -> throw IllegalStateException(
                    "Текущая база и резервная копия предыдущей базы повреждены. Файлы сохранены для ручного восстановления."
                )
            }
            temporary.delete()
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
