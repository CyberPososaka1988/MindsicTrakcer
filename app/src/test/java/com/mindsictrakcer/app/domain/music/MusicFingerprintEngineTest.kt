package com.mindsictrakcer.app.domain.music

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MusicFingerprintEngineTest {
    @Test
    fun genreSharesUseAllDatedEventsAndKeepMissingMetadataVisible() {
        val events = listOf(
            event("1", "2026-01-01", "A", "Track 1", "Rock"),
            event("2", "2026-01-01", "B", "Track 2", "rock"),
            event("3", "2026-01-02", "C", "Track 3", "Jazz"),
            event("4", "2026-01-02", "D", "Track 4", null),
            event("5", null, "E", "Track 5", "Pop")
        )

        val result = MusicFingerprintEngine.analyze(events)

        assertEquals(4, result.datedEventCount)
        assertEquals(1, result.unknownGenreEventCount)
        assertEquals(0.25, result.unknownGenreShare, 0.0)
        assertEquals(2, result.genres.size)
        assertEquals("Rock", result.genres.first().name)
        assertEquals(2, result.genres.first().eventCount)
        assertEquals(0.5, result.genres.first().share, 0.0)
        assertEquals(0.25, result.genres.last().share, 0.0)
        assertEquals(1.0, result.genres.sumOf { it.share } + result.unknownGenreShare, 0.0)
    }

    @Test
    fun unknownGenreEventsListTracksAndArtistsSeparately() {
        val events = listOf(
            event("1", "2026-01-01", "Artist A, Artist B", "Track A", null, trackId = "track-a"),
            event("2", "2026-01-02", "Artist A, Artist B", "Track A", null, trackId = "track-a"),
            event("3", "2026-01-03", "Artist C", "Track C", "Rock", trackId = "track-c")
        )

        val result = MusicFingerprintEngine.analyze(events)

        assertEquals(1, result.unknownGenreTrackCount)
        assertEquals("Track A — Artist A, Artist B", result.unknownGenreTracks.single().label)
        assertEquals(2, result.unknownGenreTracks.single().eventCount)
        assertEquals(2, result.unknownGenreArtistCount)
        assertEquals(listOf("Artist A", "Artist B"), result.unknownGenreArtists.map { it.label }.sorted())
        assertTrue(result.unknownGenreArtists.all { it.eventCount == 2 })
    }

    @Test
    fun diversityCountsDistinctTracksArtistsAndRepeatOccurrences() {
        val events = listOf(
            event("1", "2026-01-01", "Artist A", "Track 1", "Rock", trackId = "track-1"),
            event("2", "2026-01-01", "Artist A", "Track 1", "Rock", trackId = "track-1"),
            event("3", "2026-01-02", "Artist B, Artist C", "Track 2", "Jazz", trackId = "track-2"),
            event("4", "2026-01-02", "Artist C", "Track 3", "Jazz", trackId = "track-3")
        )

        val profile = MusicFingerprintEngine.analyze(events).diversity

        assertEquals(4, profile.eventCount)
        assertEquals(3, profile.uniqueTracks)
        assertEquals(3, profile.uniqueArtists)
        assertEquals(1, profile.repeatEventCount)
        assertEquals(0.25, profile.repeatEventShare, 0.0)
        assertEquals(1.0, profile.artistCoverage, 0.0)
        assertTrue(profile.topFiveArtistShare!! > 0.99)
        assertTrue(profile.normalizedArtistEvenness!! > 0.0)
    }

    @Test
    fun unknownTrackIdentityDoesNotCollapseUnrelatedBlankRows() {
        val events = listOf(
            event("1", "2026-01-01", "", "", null),
            event("2", "2026-01-01", "", "", null)
        )

        val profile = MusicFingerprintEngine.analyze(events).diversity

        assertEquals(2, profile.uniqueTracks)
        assertEquals(0, profile.repeatEventCount)
    }

    @Test
    fun comparisonIsDescriptiveAndOnlyUsesExplicitlyDatedEvents() {
        val current = listOf(
            event("c1", "2026-01-03", "A", "C1", null),
            event("c2", "2026-01-04", "A", "C2", null),
            event("c3", "2026-01-04", "B", "C3", null)
        )
        val previous = listOf(
            event("p1", "2025-12-30", "A", "P1", null),
            event("p2", "2025-12-31", "B", "P2", null),
            event("p3", null, "C", "P3", null)
        )

        val result = MusicFingerprintEngine.analyze(current, previous, compareWithPrevious = true)

        assertEquals(3, result.datedEventCount)
        assertEquals(2, result.comparison!!.currentActiveDays)
        assertEquals(2, result.comparison.previousActiveDays)
        assertEquals(2, result.comparison.previousEventCount)
        assertTrue(result.comparison.evennessDelta.isFinite())
        assertTrue(result.comparison.topFiveShareDelta.isFinite())
    }

    @Test
    fun comparisonExplainsMissingPriorOrArtistMetadataInsteadOfInventingChange() {
        val current = listOf(event("c1", "2026-01-03", "A", "C1", null))

        val noPrevious = MusicFingerprintEngine.analyze(current, compareWithPrevious = true)
        assertNull(noPrevious.comparison)
        assertTrue(noPrevious.comparisonUnavailableReason!!.contains("предыдущем"))

        val noArtists = MusicFingerprintEngine.analyze(
            currentEvents = listOf(event("c2", "2026-01-04", "", "C2", null)),
            previousEvents = listOf(event("p1", "2026-01-01", "", "P1", null)),
            compareWithPrevious = true
        )
        assertNull(noArtists.comparison)
        assertTrue(noArtists.comparisonUnavailableReason!!.contains("исполнителями"))
    }

    @Test
    fun allTimeModeDoesNotInventPreviousWindow() {
        val result = MusicFingerprintEngine.analyze(
            currentEvents = listOf(event("1", "2026-01-01", "A", "T", "Rock"))
        )

        assertNull(result.comparison)
        assertNull(result.comparisonUnavailableReason)
    }

    @Test
    fun noGenreMetadataIsShownAsUnknownRatherThanGuessed() {
        val result = MusicFingerprintEngine.analyze(
            listOf(event("1", "2026-01-01", "Artist", "Track", null))
        )

        assertTrue(result.genres.isEmpty())
        assertEquals(1, result.unknownGenreEventCount)
        assertEquals(1.0, result.unknownGenreShare, 0.0)
        assertFalse(result.genres.any { it.name == "Other" })
    }

    private fun event(
        id: String,
        date: String?,
        artist: String,
        title: String,
        genre: String?,
        trackId: String? = id
    ) = ListeningEventEntity(
        id = id,
        trackId = trackId,
        trackTitle = title,
        artist = artist,
        album = null,
        genre = genre,
        occurredAtEpochMs = null,
        occurredDate = date,
        trackDurationMs = null,
        playedDurationMs = null,
        source = "YANDEX_MUSIC",
        receivedAtEpochMs = 0L,
        deduplicationKey = id,
        eventTimePrecision = "DAY_ONLY"
    )
}
