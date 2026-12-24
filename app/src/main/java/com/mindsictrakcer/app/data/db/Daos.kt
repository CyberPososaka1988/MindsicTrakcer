package com.mindsictrakcer.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodEntryDao {
    @Query("SELECT * FROM mood_entries ORDER BY occurred_at_local DESC, source_row_number DESC")
    fun observeAll(): Flow<List<MoodEntryEntity>>

    @Query("SELECT * FROM mood_entries ORDER BY occurred_at_local DESC, source_row_number DESC")
    suspend fun getAll(): List<MoodEntryEntity>

    @Query("SELECT COUNT(*) FROM mood_entries")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entries: List<MoodEntryEntity>): List<Long>

    @Query("DELETE FROM mood_entries")
    suspend fun deleteAll()
}

@Dao
interface ImportBatchDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(batch: ImportBatchEntity)

    @Query("SELECT * FROM import_batches ORDER BY imported_at_epoch_ms DESC")
    fun observeAll(): Flow<List<ImportBatchEntity>>

    @Query("SELECT * FROM import_batches ORDER BY imported_at_epoch_ms DESC LIMIT 1")
    fun observeLatest(): Flow<ImportBatchEntity?>
}

@Dao
interface ListeningEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(events: List<ListeningEventEntity>): List<Long>

    @Query("SELECT * FROM listening_events ORDER BY occurred_at_epoch_ms DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<ListeningEventEntity>>

    @Query("SELECT COUNT(*) FROM listening_events")
    fun observeCount(): Flow<Int>
}

@Dao
interface SyncHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SyncHistoryEntity)

    @Query("SELECT * FROM sync_history ORDER BY started_at_epoch_ms DESC LIMIT 100")
    fun observeRecent(): Flow<List<SyncHistoryEntity>>
}

@Dao
interface InsightDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: InsightEntity)

    @Query("SELECT * FROM insights ORDER BY detected_at_epoch_ms DESC")
    fun observeAll(): Flow<List<InsightEntity>>
}

@Dao
interface MarkerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MarkerEntity)

    @Query("SELECT * FROM markers ORDER BY occurred_at_local DESC")
    fun observeAll(): Flow<List<MarkerEntity>>
}
