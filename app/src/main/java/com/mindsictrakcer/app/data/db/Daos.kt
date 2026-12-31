package com.mindsictrakcer.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ListeningOverview(
    val totalEvents: Int,
    val uniqueTracks: Int,
    val uniqueArtists: Int
)

data class MusicRank(
    val label: String,
    val artist: String?,
    val eventCount: Int
)

data class DailyListeningCount(
    val day: String,
    val eventCount: Int
)

data class MoodMusicDay(
    val day: String,
    val eventCount: Int,
    val averageMood: Double?,
    val averageEnergy: Double?,
    val averageStress: Double?
)

@Dao
interface MoodEntryDao {
    @Query("SELECT * FROM mood_entries ORDER BY occurred_at_local DESC, source_row_number DESC")
    fun observeAll(): Flow<List<MoodEntryEntity>>

    @Query("SELECT * FROM mood_entries ORDER BY occurred_at_local DESC, source_row_number DESC")
    suspend fun getAll(): List<MoodEntryEntity>

    @Query("""
        SELECT * FROM mood_entries
        WHERE substr(occurred_at_local, 1, 10) BETWEEN :startDate AND :endDate
        ORDER BY occurred_at_local ASC, source_row_number ASC
    """)
    suspend fun getForPeriod(startDate: String, endDate: String): List<MoodEntryEntity>

    @Query("SELECT COUNT(*) FROM mood_entries")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entries: List<MoodEntryEntity>): List<Long>

    @Query("""
        SELECT mood_entries.* FROM mood_entries
        INNER JOIN import_batches ON import_batches.id = mood_entries.source_batch_id
        WHERE import_batches.source_file_name = :sourceFileName
          AND mood_entries.source_row_number = :rowNumber
        ORDER BY mood_entries.imported_at_epoch_ms DESC
        LIMIT 1
    """)
    suspend fun findLatestBySourceFileAndRow(sourceFileName: String, rowNumber: Int): MoodEntryEntity?

    @Update(onConflict = OnConflictStrategy.IGNORE)
    suspend fun update(entry: MoodEntryEntity): Int

    @Query("DELETE FROM mood_entries WHERE id = :id")
    suspend fun deleteById(id: String)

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

    @Query("SELECT * FROM listening_events ORDER BY COALESCE(occurred_date, '') DESC, received_at_epoch_ms DESC, id DESC LIMIT :limit OFFSET :offset")
    fun observePage(limit: Int, offset: Int): Flow<List<ListeningEventEntity>>
    
    /** All dated events for exploratory artist/day analysis. */
    @Query("""
        SELECT * FROM listening_events
        WHERE occurred_date IS NOT NULL
          AND (:startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate)
        ORDER BY occurred_date ASC, received_at_epoch_ms ASC
    """)
    fun observeArtistAnalysisEvents(startDate: String?, endDate: String): Flow<List<ListeningEventEntity>>

    @Query("""
        SELECT * FROM listening_events
        WHERE occurred_date BETWEEN :startDate AND :endDate
        ORDER BY occurred_date ASC, received_at_epoch_ms ASC
    """)
    suspend fun getForPeriod(startDate: String, endDate: String): List<ListeningEventEntity>


    @Query("""
        WITH RECURSIVE filtered_events AS (
            SELECT * FROM listening_events
            WHERE :startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate
        ),
        artist_tokens(name, remainder) AS (
            SELECT '', artist || ',' FROM filtered_events WHERE TRIM(artist) <> ''
            UNION ALL
            SELECT TRIM(SUBSTR(remainder, 0, INSTR(remainder, ','))),
                   SUBSTR(remainder, INSTR(remainder, ',') + 1)
            FROM artist_tokens WHERE remainder <> ''
        )
        SELECT (SELECT COUNT(*) FROM filtered_events) AS totalEvents,
               (SELECT COUNT(DISTINCT COALESCE(track_id, track_title || '|' || artist)) FROM filtered_events) AS uniqueTracks,
               (SELECT COUNT(DISTINCT name) FROM artist_tokens WHERE TRIM(name) <> '') AS uniqueArtists
    """)
    fun observeOverviewForPeriod(startDate: String?, endDate: String?): Flow<ListeningOverview>

    @Query("""
        WITH RECURSIVE filtered_events AS (
            SELECT * FROM listening_events
            WHERE (:startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate)
        ),
        artist_tokens(name, remainder) AS (
            SELECT '', artist || ',' FROM filtered_events WHERE TRIM(artist) <> ''
            UNION ALL
            SELECT TRIM(SUBSTR(remainder, 0, INSTR(remainder, ','))),
                   SUBSTR(remainder, INSTR(remainder, ',') + 1)
            FROM artist_tokens WHERE remainder <> ''
        )
        SELECT name AS label, NULL AS artist, COUNT(*) AS eventCount
        FROM artist_tokens
        WHERE TRIM(name) <> ''
        GROUP BY name
        ORDER BY eventCount DESC, label COLLATE NOCASE ASC
        LIMIT :limit
    """)
    fun observeTopArtistsForPeriod(startDate: String?, endDate: String?, limit: Int = 10): Flow<List<MusicRank>>

    @Query("""
        SELECT track_title AS label, artist AS artist, COUNT(*) AS eventCount
        FROM listening_events
        WHERE (:startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate)
        GROUP BY track_title, artist
        ORDER BY eventCount DESC, label COLLATE NOCASE ASC
        LIMIT :limit
    """)
    fun observeTopTracksForPeriod(startDate: String?, endDate: String?, limit: Int = 10): Flow<List<MusicRank>>

    @Query("""
        SELECT album AS label, artist AS artist, COUNT(*) AS eventCount
        FROM listening_events
        WHERE TRIM(COALESCE(album, '')) <> ''
          AND (:startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate)
        GROUP BY album, artist
        ORDER BY eventCount DESC, label COLLATE NOCASE ASC, artist COLLATE NOCASE ASC
        LIMIT :limit
    """)
    fun observeTopAlbumsForPeriod(startDate: String?, endDate: String?, limit: Int = 10): Flow<List<MusicRank>>

    @Query("""
        SELECT genre AS label, NULL AS artist, COUNT(*) AS eventCount
        FROM listening_events
        WHERE TRIM(COALESCE(genre, '')) <> ''
          AND (:startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate)
        GROUP BY genre
        ORDER BY eventCount DESC, label COLLATE NOCASE ASC
        LIMIT :limit
    """)
    fun observeTopGenresForPeriod(startDate: String?, endDate: String?, limit: Int = 10): Flow<List<MusicRank>>

    @Query("""
        SELECT occurred_date AS day, COUNT(*) AS eventCount
        FROM listening_events
        WHERE occurred_date IS NOT NULL
          AND (:startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate)
        GROUP BY occurred_date
        ORDER BY occurred_date DESC
        LIMIT :limit
    """)
    fun observeDailyActivityForPeriod(startDate: String?, endDate: String?, limit: Int = 30): Flow<List<DailyListeningCount>>

    @Query("""
        SELECT m.day AS day, m.eventCount AS eventCount,
               AVG(e.mood) AS averageMood, AVG(e.energy) AS averageEnergy, AVG(e.stress) AS averageStress
        FROM (
            SELECT occurred_date AS day, COUNT(*) AS eventCount
            FROM listening_events
            WHERE occurred_date IS NOT NULL
              AND (:startDate IS NULL OR occurred_date BETWEEN :startDate AND :endDate)
            GROUP BY occurred_date
        ) AS m
        INNER JOIN mood_entries AS e ON substr(e.occurred_at_local, 1, 10) = m.day
        GROUP BY m.day, m.eventCount
        ORDER BY m.day DESC
    """)
    fun observeMoodMusicDaysForPeriod(startDate: String?, endDate: String?): Flow<List<MoodMusicDay>>

    @Query("SELECT COUNT(*) FROM listening_events")
    fun observeCount(): Flow<Int>

    @Query("SELECT MIN(occurred_date) FROM listening_events WHERE source = 'YANDEX_MUSIC' AND occurred_date IS NOT NULL")
    suspend fun getEarliestYandexApiDate(): String?

    @Query("""
        WITH RECURSIVE artist_tokens(name, remainder) AS (
            SELECT '', artist || ',' FROM listening_events WHERE TRIM(artist) <> ''
            UNION ALL
            SELECT TRIM(SUBSTR(remainder, 0, INSTR(remainder, ','))),
                   SUBSTR(remainder, INSTR(remainder, ',') + 1)
            FROM artist_tokens WHERE remainder <> ''
        )
        SELECT (SELECT COUNT(*) FROM listening_events) AS totalEvents,
               (SELECT COUNT(DISTINCT COALESCE(track_id, track_title || '|' || artist)) FROM listening_events) AS uniqueTracks,
               (SELECT COUNT(DISTINCT name) FROM artist_tokens WHERE TRIM(name) <> '') AS uniqueArtists
    """)
    fun observeOverview(): Flow<ListeningOverview>

    @Query("""
        WITH RECURSIVE artist_tokens(name, remainder) AS (
            SELECT '', artist || ',' FROM listening_events WHERE TRIM(artist) <> ''
            UNION ALL
            SELECT TRIM(SUBSTR(remainder, 0, INSTR(remainder, ','))),
                   SUBSTR(remainder, INSTR(remainder, ',') + 1)
            FROM artist_tokens WHERE remainder <> ''
        )
        SELECT name AS label, NULL AS artist, COUNT(*) AS eventCount
        FROM artist_tokens
        WHERE TRIM(name) <> ''
        GROUP BY name
        ORDER BY eventCount DESC, label COLLATE NOCASE ASC
        LIMIT :limit
    """)
    fun observeTopArtists(limit: Int = 10): Flow<List<MusicRank>>

    @Query("""
        SELECT track_title AS label, artist AS artist, COUNT(*) AS eventCount
        FROM listening_events
        GROUP BY track_title, artist
        ORDER BY eventCount DESC, label COLLATE NOCASE ASC
        LIMIT :limit
    """)
    fun observeTopTracks(limit: Int = 10): Flow<List<MusicRank>>

    @Query("""
        SELECT COALESCE(occurred_date, strftime('%Y-%m-%d', occurred_at_epoch_ms / 1000, 'unixepoch')) AS day,
               COUNT(*) AS eventCount
        FROM listening_events
        WHERE occurred_date IS NOT NULL OR occurred_at_epoch_ms IS NOT NULL
        GROUP BY day
        ORDER BY day DESC
        LIMIT :limit
    """)
    fun observeDailyActivity(limit: Int = 30): Flow<List<DailyListeningCount>>

    @Query("""
        SELECT m.day AS day, m.eventCount AS eventCount,
               AVG(e.mood) AS averageMood, AVG(e.energy) AS averageEnergy, AVG(e.stress) AS averageStress
        FROM (
            SELECT occurred_date AS day, COUNT(*) AS eventCount
            FROM listening_events
            WHERE occurred_date IS NOT NULL
            GROUP BY occurred_date
        ) AS m
        INNER JOIN mood_entries AS e ON substr(e.occurred_at_local, 1, 10) = m.day
        GROUP BY m.day, m.eventCount
        ORDER BY m.day DESC
    """)
    fun observeMoodMusicDays(): Flow<List<MoodMusicDay>>
}

@Dao
interface SyncHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SyncHistoryEntity)

    @Query("SELECT * FROM sync_history ORDER BY started_at_epoch_ms DESC LIMIT 100")
    fun observeRecent(): Flow<List<SyncHistoryEntity>>

    @Query("SELECT * FROM sync_history WHERE source IN ('YANDEX_MUSIC', 'YANDEX_MUSIC_ARCHIVE') ORDER BY started_at_epoch_ms DESC LIMIT 1")
    fun observeLatestYandex(): Flow<SyncHistoryEntity?>
}

@Dao
interface InsightDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: InsightEntity)

    /** Keeps a previously dismissed deterministic insight dismissed on subsequent scans. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: InsightEntity): Long

    @Query("UPDATE insights SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("SELECT * FROM insights ORDER BY detected_at_epoch_ms DESC")
    fun observeAll(): Flow<List<InsightEntity>>
}

@Dao
interface ExperimentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(experiment: ExperimentEntity)

    @Query("SELECT * FROM experiments ORDER BY created_at_epoch_ms DESC")
    fun observeAll(): Flow<List<ExperimentEntity>>

    @Query("UPDATE experiments SET configuration_json = :configurationJson, status = :status WHERE id = :id")
    suspend fun updateSnapshot(id: String, configurationJson: String, status: String)

    @Query("DELETE FROM experiments WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: CustomRuleEntity)

    @Query("SELECT * FROM custom_rules ORDER BY created_at_epoch_ms DESC")
    fun observeAll(): Flow<List<CustomRuleEntity>>

    @Query("UPDATE custom_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM custom_rules WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface NotificationHistoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: NotificationHistoryEntity): Long

    @Query("SELECT * FROM notification_history ORDER BY sent_at_epoch_ms DESC LIMIT :limit")
    fun observeRecent(limit: Int = 25): Flow<List<NotificationHistoryEntity>>

    @Query("UPDATE notification_history SET read = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("DELETE FROM notification_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM notification_history WHERE sent_at_epoch_ms >= :startEpochMs")
    suspend fun countSince(startEpochMs: Long): Int

    @Query("SELECT * FROM notification_history WHERE category = 'RULE_PENDING' ORDER BY sent_at_epoch_ms ASC LIMIT 25")
    suspend fun getPendingDelivery(): List<NotificationHistoryEntity>

    @Query("SELECT COUNT(*) FROM notification_history WHERE category = 'RULE' AND sent_at_epoch_ms >= :startEpochMs")
    suspend fun countDeliveredSince(startEpochMs: Long): Int

    @Query("UPDATE notification_history SET category = 'RULE' WHERE id = :id AND category = 'RULE_PENDING'")
    suspend fun markDelivered(id: String): Int
}

@Dao
interface SavedReportDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: SavedReportEntity)

    @Query("SELECT * FROM saved_reports ORDER BY created_at_epoch_ms DESC")
    fun observeAll(): Flow<List<SavedReportEntity>>

    @Query("DELETE FROM saved_reports WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MarkerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MarkerEntity)

    @Query("SELECT * FROM markers ORDER BY occurred_at_local DESC")
    fun observeAll(): Flow<List<MarkerEntity>>

    @Query("DELETE FROM markers WHERE id = :id")
    suspend fun deleteById(id: String)
}
