package com.mindsictrakcer.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Values are retained exactly as exported. Normalized values remain null until the scale is known. */
@Entity(
    tableName = "mood_entries",
    indices = [Index(value = ["source_key"], unique = true), Index(value = ["occurred_at_local"])]
)
data class MoodEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "source_key") val sourceKey: String,
    @ColumnInfo(name = "occurred_at_local") val occurredAtLocal: String,
    @ColumnInfo(name = "time_zone_id") val timeZoneId: String,
    val mood: Double?,
    val energy: Double?,
    val stress: Double?,
    @ColumnInfo(name = "mood_normalized") val moodNormalized: Double? = null,
    @ColumnInfo(name = "energy_normalized") val energyNormalized: Double? = null,
    @ColumnInfo(name = "stress_normalized") val stressNormalized: Double? = null,
    @ColumnInfo(name = "mood_scale_min") val moodScaleMin: Double? = null,
    @ColumnInfo(name = "mood_scale_max") val moodScaleMax: Double? = null,
    @ColumnInfo(name = "energy_scale_min") val energyScaleMin: Double? = null,
    @ColumnInfo(name = "energy_scale_max") val energyScaleMax: Double? = null,
    @ColumnInfo(name = "stress_scale_min") val stressScaleMin: Double? = null,
    @ColumnInfo(name = "stress_scale_max") val stressScaleMax: Double? = null,
    @ColumnInfo(name = "source_row_number") val sourceRowNumber: Int,
    @ColumnInfo(name = "source_batch_id") val sourceBatchId: String,
    @ColumnInfo(name = "imported_at_epoch_ms") val importedAtEpochMs: Long
)

@Entity(tableName = "listening_events", indices = [Index(value = ["occurred_at_epoch_ms"]), Index(value = ["track_id"]), Index(value = ["deduplication_key"], unique = true)])
data class ListeningEventEntity(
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

@Entity(tableName = "sync_history", indices = [Index(value = ["source"]), Index(value = ["started_at_epoch_ms"])])
data class SyncHistoryEntity(
    @PrimaryKey val id: String,
    val source: String,
    val status: String,
    @ColumnInfo(name = "started_at_epoch_ms") val startedAtEpochMs: Long,
    @ColumnInfo(name = "finished_at_epoch_ms") val finishedAtEpochMs: Long?,
    @ColumnInfo(name = "new_records") val newRecords: Int,
    @ColumnInfo(name = "duplicate_records") val duplicateRecords: Int,
    val message: String?
)

@Entity(tableName = "import_batches", indices = [Index(value = ["imported_at_epoch_ms"])])
data class ImportBatchEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "source_file_name") val sourceFileName: String,
    @ColumnInfo(name = "imported_at_epoch_ms") val importedAtEpochMs: Long,
    @ColumnInfo(name = "total_rows") val totalRows: Int,
    @ColumnInfo(name = "accepted_rows") val acceptedRows: Int,
    @ColumnInfo(name = "inserted_rows") val insertedRows: Int,
    @ColumnInfo(name = "duplicate_rows") val duplicateRows: Int,
    @ColumnInfo(name = "skipped_rows") val skippedRows: Int,
    val status: String,
    val details: String?
)

@Entity(tableName = "insights", indices = [Index(value = ["detected_at_epoch_ms"]), Index(value = ["status"])])
data class InsightEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    @ColumnInfo(name = "period_start") val periodStart: String?,
    @ColumnInfo(name = "period_end") val periodEnd: String?,
    @ColumnInfo(name = "sample_size") val sampleSize: Int,
    @ColumnInfo(name = "coefficient") val coefficient: Double?,
    @ColumnInfo(name = "p_value") val pValue: Double?,
    val confidence: String,
    val status: String,
    @ColumnInfo(name = "detected_at_epoch_ms") val detectedAtEpochMs: Long,
    val limitations: String?
)

@Entity(tableName = "custom_rules")
data class CustomRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "condition_json") val conditionJson: String,
    @ColumnInfo(name = "action_json") val actionJson: String,
    val enabled: Boolean,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long
)

@Entity(tableName = "notification_templates")
data class NotificationTemplateEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val body: String,
    val enabled: Boolean,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long
)

@Entity(tableName = "notification_history", indices = [Index(value = ["sent_at_epoch_ms"]), Index(value = ["deduplication_key"], unique = true)])
data class NotificationHistoryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val body: String,
    @ColumnInfo(name = "sent_at_epoch_ms") val sentAtEpochMs: Long,
    val read: Boolean,
    @ColumnInfo(name = "deduplication_key") val deduplicationKey: String,
    @ColumnInfo(name = "insight_id") val insightId: String?
)

@Entity(tableName = "markers", indices = [Index(value = ["occurred_at_local"])])
data class MarkerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "occurred_at_local") val occurredAtLocal: String,
    val title: String,
    val description: String?,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long
)

@Entity(tableName = "experiments", indices = [Index(value = ["status"])])
data class ExperimentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val hypothesis: String,
    @ColumnInfo(name = "configuration_json") val configurationJson: String,
    @ColumnInfo(name = "period_start") val periodStart: String?,
    @ColumnInfo(name = "period_end") val periodEnd: String?,
    val status: String,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    @ColumnInfo(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long
)

@Entity(tableName = "saved_reports", indices = [Index(value = ["created_at_epoch_ms"])])
data class SavedReportEntity(
    @PrimaryKey val id: String,
    val title: String,
    @ColumnInfo(name = "period_start") val periodStart: String,
    @ColumnInfo(name = "period_end") val periodEnd: String,
    @ColumnInfo(name = "report_json") val reportJson: String,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long
)
