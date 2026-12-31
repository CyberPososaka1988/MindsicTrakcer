package com.mindsictrakcer.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ListeningEventDaoPeriodInstrumentedTest {
    @Test
    fun periodQueriesBoundAnalyticsToKnownSourceDatesAndKeepAllTimeCountsHonest() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(
            context,
            MindsicDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val dao = database.listeningEventDao()
            dao.insertIgnore(
                listOf(
                    event("in-period", "2026-12-27", "Current track", "Artist A, Artist B", "Current Album", "Rock"),
                    event("outside-period", "2026-11-01", "Older track", "Artist C", "Older Album", "Jazz"),
                    event("unknown-date", null, "Undated track", "Artist D")
                )
            )
            database.moodEntryDao().insertIgnore(
                listOf(
                    mood("mood-current", "2026-12-27T12:00:00", 4.0),
                    mood("mood-older", "2026-11-01T12:00:00", 2.0)
                )
            )

            val overview = dao.observeOverviewForPeriod("2026-12-21", "2026-12-27").first()
            assertEquals(1, overview.totalEvents)
            assertEquals(1, overview.uniqueTracks)
            assertEquals(2, overview.uniqueArtists)

            val artists = dao.observeTopArtistsForPeriod("2026-12-21", "2026-12-27").first()
            assertEquals(listOf("Artist A", "Artist B"), artists.map { it.label }.sorted())

            val tracks = dao.observeTopTracksForPeriod("2026-12-21", "2026-12-27").first()
            assertEquals(listOf("Current track"), tracks.map { it.label })

            val albums = dao.observeTopAlbumsForPeriod("2026-12-21", "2026-12-27").first()
            assertEquals(listOf("Current Album"), albums.map { it.label })
            assertEquals("Artist A, Artist B", albums.single().artist)

            val genres = dao.observeTopGenresForPeriod("2026-12-21", "2026-12-27").first()
            assertEquals(listOf("Rock"), genres.map { it.label })

            val daily = dao.observeDailyActivityForPeriod("2026-12-21", "2026-12-27").first()
            assertEquals(listOf("2026-12-27"), daily.map { it.day })

            val moodDays = dao.observeMoodMusicDaysForPeriod("2026-12-21", "2026-12-27").first()
            assertEquals(1, moodDays.size)
            assertEquals("2026-12-27", moodDays.single().day)
            assertEquals(4.0, moodDays.single().averageMood!!, 0.0001)

            val allTime = dao.observeOverviewForPeriod(null, "2026-12-27").first()
            assertEquals(3, allTime.totalEvents)
            assertEquals(3, allTime.uniqueTracks)
            assertEquals(4, allTime.uniqueArtists)

            val allTimeDaily = dao.observeDailyActivityForPeriod(null, "2026-12-27").first()
            assertEquals(listOf("2026-12-27", "2026-11-01"), allTimeDaily.map { it.day })
        } finally {
            database.close()
        }
    }

    @Test
    fun pagedEventsUseIdAsStableTieBreakerWhenDateAndReceiveTimeMatch() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(
            context,
            MindsicDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val dao = database.listeningEventDao()
            dao.insertIgnore(
                listOf(
                    event("event-a", "2026-12-27", "Track A", "Artist"),
                    event("event-b", "2026-12-27", "Track B", "Artist")
                )
            )

            val page = dao.observePage(limit = 10, offset = 0).first()

            assertEquals(listOf("event-b", "event-a"), page.map { it.id })
        } finally {
            database.close()
        }
    }

    private fun event(
        id: String,
        date: String?,
        title: String,
        artist: String,
        album: String? = null,
        genre: String? = null
    ) = ListeningEventEntity(
        id = id,
        trackId = id,
        trackTitle = title,
        artist = artist,
        album = album,
        genre = genre,
        occurredAtEpochMs = null,
        occurredDate = date,
        trackDurationMs = 180_000L,
        playedDurationMs = null,
        source = "yandex",
        receivedAtEpochMs = 1_000L,
        deduplicationKey = id,
        eventTimePrecision = if (date == null) "UNKNOWN" else "DAY_ONLY"
    )

    private fun mood(id: String, localDateTime: String, value: Double) = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = localDateTime,
        timeZoneId = "UTC",
        mood = value,
        energy = null,
        stress = null,
        sourceRowNumber = 1,
        sourceBatchId = "batch-$id",
        importedAtEpochMs = 1_000L
    )
}
