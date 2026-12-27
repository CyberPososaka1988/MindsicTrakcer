package com.mindsictrakcer.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase

/**
 * Reconstructs the original Room v1 entity model from repository commit
 * 90c274110839331b0d44e761decb8c4c38a9092b. The original and current Room
 * compiler versions are both 2.8.5. The only entity-model difference from
 * current Entities.kt is the v2 unique index on listening_events.deduplication_key.
 */
@Entity(
    tableName = "listening_events",
    indices = [
        Index(value = ["occurred_at_epoch_ms"]),
        Index(value = ["track_id"])
    ]
)
data class HistoricalListeningEventV1Entity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "track_id") val trackId: String?,
    @ColumnInfo(name = "track_title") val trackTitle: String,
    val artist: String,
    val album: String?,
    val genre: String?,
    @ColumnInfo(name = "occurred_at_epoch_ms") val occurredAtEpochMs: Long?,
    @ColumnInfo(name = "occurred_date") val occurredDate: String?,
    @ColumnInfo(name = "track_duration_ms") val trackDurationMs: Long?,
    @ColumnInfo(name = "played_duration_ms") val playedDurationMs: Long?,
    val source: String,
    @ColumnInfo(name = "received_at_epoch_ms") val receivedAtEpochMs: Long,
    @ColumnInfo(name = "deduplication_key") val deduplicationKey: String,
    @ColumnInfo(name = "event_time_precision") val eventTimePrecision: String
)

@Dao
interface HistoricalListeningEventV1Dao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(events: List<HistoricalListeningEventV1Entity>)
}

/**
 * The entity order and table definitions match the initial version-1 database.
 * Other entity classes are reused because their definitions are byte-for-byte
 * identical to the initial source; ListeningEventEntity is the sole exception.
 */
@Database(
    entities = [
        MoodEntryEntity::class,
        HistoricalListeningEventV1Entity::class,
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
    exportSchema = false
)
abstract class HistoricalMindsicDatabaseV1 : RoomDatabase() {
    abstract fun listeningEventDao(): HistoricalListeningEventV1Dao
}
