package com.mindsictrakcer.app.data.yandex

import androidx.room.withTransaction
import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.SyncHistoryEntity
import java.security.MessageDigest
import java.util.UUID

data class YandexSyncResult(
    val received: Int,
    val inserted: Int,
    val duplicates: Int,
    val sourceDescription: String
) {
    /** Exposes source completeness and unresolved-item warnings in the immediate UI feedback. */
    fun toUserMessage(): String = buildString {
        append("Элементов обработано: $received; добавлено: $inserted; дубликатов: $duplicates.")
        if (sourceDescription.isNotBlank()) {
            append(" ")
            append(sourceDescription)
        }
    }
}

class YandexSyncRepository(private val database: MindsicDatabase) {
    suspend fun sync(source: YandexMusicDataSource): YandexSyncResult =
        syncPage(sourceName = "YANDEX_MUSIC") { source.fetchHistory() }

    suspend fun importArchive(page: YandexHistoryPage): YandexSyncResult =
        syncPage(sourceName = "YANDEX_MUSIC_ARCHIVE") { page }

    private suspend fun syncPage(
        sourceName: String,
        fetchPage: suspend () -> YandexHistoryPage
    ): YandexSyncResult {
        val startedAt = System.currentTimeMillis()
        val syncId = UUID.randomUUID().toString()
        return try {
            val page = fetchPage()
            val receivedAt = System.currentTimeMillis()
            val (effectivePage, insertedCount) = database.withTransaction {
                // A preview may remain open while the background API sync extends the local
                // history. Re-read its oldest API date and apply the overlap guard atomically
                // with insertion, so archive rows cannot race past a newly moved boundary.
                val checkedPage = if (sourceName == "YANDEX_MUSIC_ARCHIVE") {
                    YandexMusicArchiveImporter.revalidateForCurrentApiBoundary(
                        page,
                        database.listeningEventDao().getEarliestYandexApiDate()
                    )
                } else {
                    page
                }
                val entities = checkedPage.tracks.mapNotNull { track ->
                    val key = track.eventId ?: fallbackKey(track)
                    if (key.isBlank()) return@mapNotNull null
                    ListeningEventEntity(
                        id = key,
                        trackId = track.trackId,
                        trackTitle = track.title,
                        artist = track.artists.joinToString(", "),
                        album = track.albumTitle,
                        genre = track.genre,
                        occurredAtEpochMs = track.exactPlayedAtEpochMs,
                        occurredDate = track.historyDate,
                        trackDurationMs = track.trackDurationMs,
                        playedDurationMs = null,
                        source = sourceName,
                        receivedAtEpochMs = receivedAt,
                        deduplicationKey = key,
                        eventTimePrecision = track.timePrecision.name
                    )
                }
                val ids = if (entities.isEmpty()) emptyList() else database.listeningEventDao().insertIgnore(entities)
                val inserted = ids.count { it != -1L }
                database.syncHistoryDao().insert(
                    SyncHistoryEntity(
                        id = syncId,
                        source = sourceName,
                        status = "SUCCESS",
                        startedAtEpochMs = startedAt,
                        finishedAtEpochMs = System.currentTimeMillis(),
                        newRecords = inserted,
                        duplicateRecords = entities.size - inserted,
                        message = checkedPage.sourceDescription
                    )
                )
                checkedPage to inserted
            }
            val received = effectivePage.tracks.size
            YandexSyncResult(
                received = received,
                inserted = insertedCount,
                duplicates = received - insertedCount,
                sourceDescription = effectivePage.sourceDescription
            )
        } catch (error: Exception) {
            database.withTransaction {
                database.syncHistoryDao().insert(
                    SyncHistoryEntity(
                        id = syncId,
                        source = sourceName,
                        status = "FAILED",
                        startedAtEpochMs = startedAt,
                        finishedAtEpochMs = System.currentTimeMillis(),
                        newRecords = 0,
                        duplicateRecords = 0,
                        message = error.message?.take(500) ?: "Ошибка синхронизации."
                    )
                )
            }
            throw error
        }
    }

    private fun fallbackKey(track: YandexTrackSummary): String {
        val raw = listOf(
            track.historyDate.orEmpty(),
            track.trackId.orEmpty(),
            track.title,
            track.artists.joinToString(",")
        ).joinToString("|")
        return MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
