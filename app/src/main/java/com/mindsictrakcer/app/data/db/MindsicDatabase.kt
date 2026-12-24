package com.mindsictrakcer.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    version = 1,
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

        @Volatile private var instance: MindsicDatabase? = null

        fun get(context: Context): MindsicDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MindsicDatabase::class.java,
                DATABASE_NAME
            ).build().also { instance = it }
        }

        fun closeForRestore() = synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}
