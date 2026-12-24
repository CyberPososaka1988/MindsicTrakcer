package com.mindsictrakcer.app.data.db

import android.content.Context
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
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MindsicDatabase::class.java,
                DATABASE_NAME
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }

        fun closeForRestore() = synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}
