package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ArtistMoodAnalysisEngineTest {
    @Test fun comparesArtistDaysWithOtherObservedMoodDays() {
        val moods = (1..8).map { mood("m$it", "2026-12-%02d".format(it), it.toDouble()) }
        val events = listOf(event("e1", "2026-12-01", "Artist A, Artist B"), event("e2", "2026-12-02", "Artist A"), event("e3", "2026-12-03", "Artist A"))
        val artist = ArtistMoodAnalysisEngine.analyze(events, moods).first { it.artist == "Artist A" }
        assertEquals(3, artist.activeDays)
        assertEquals(3, artist.eventCount)
        assertEquals(8, artist.matchedMoodDays)
        assertEquals(3, artist.mood.daysWhenRecorded)
        assertEquals(5, artist.mood.daysWhenNotRecorded)
        assertEquals(2.0, artist.mood.averageWhenRecorded!!, 0.0)
        assertEquals(6.0, artist.mood.averageWhenNotRecorded!!, 0.0)
        assertNotNull(artist.mood.association.pearson)
    }

    @Test fun showsPreliminaryAssociationAtTwoMatchedMoodDays() {
        val moods = listOf(
            mood("m1", "2026-12-01", 1.0),
            mood("m2", "2026-12-02", 2.0)
        )
        val events = listOf(event("e1", "2026-12-01", "Artist A"))

        val artist = ArtistMoodAnalysisEngine.analyze(events, moods).single()

        assertEquals(2, artist.mood.association.sampleSize)
        assertEquals(EvidenceLevel.INSUFFICIENT, artist.mood.association.evidenceLevel)
        assertEquals(-1.0, artist.mood.association.pearson!!, 1e-9)
        assertEquals(-1.0, artist.mood.association.spearman!!, 1e-9)
    }

    @Test fun doesNotInventAssociationWhenArtistAppearsEveryMoodDay() {
        val moods = (1..3).map { mood("m$it", "2026-12-%02d".format(it), it.toDouble()) }
        val events = (1..3).map { event("e$it", "2026-12-%02d".format(it), "Artist A") }
        val result = ArtistMoodAnalysisEngine.analyze(events, moods).single()
        assertNull(result.mood.association.pearson)
        assertEquals(3, result.activeDays)
    }

    @Test fun cardSampleCountsUnionOfDaysWhileEachMetricKeepsItsOwnSampleSize() {
        val moods = buildList {
            (1..8).forEach { day ->
                add(mood("mood-$day", "2026-12-%02d".format(day), day.toDouble()).copy(energy = null, stress = null))
            }
            (9..10).forEach { day ->
                add(mood("energy-$day", "2026-12-%02d".format(day), day.toDouble()).copy(mood = null, stress = null))
            }
            (11..12).forEach { day ->
                add(mood("stress-$day", "2026-12-%02d".format(day), day.toDouble()).copy(mood = null, energy = null))
            }
        }
        val insight = ArtistMoodAnalysisEngine.analyze(
            events = listOf(event("e1", "2026-12-01", "Artist A")),
            moodEntries = moods
        ).single()

        assertEquals(12, insight.matchedMoodDays)
        assertEquals(8, insight.mood.association.sampleSize)
        assertEquals(2, insight.energy.association.sampleSize)
        assertEquals(2, insight.stress.association.sampleSize)
        assertEquals(1, insight.mood.daysWhenRecorded)
        assertEquals(7, insight.mood.daysWhenNotRecorded)
    }

    @Test fun ignoresUndatedEvents() {
        val moods = listOf(mood("m1", "2026-12-01", 4.0))
        assertEquals(emptyList<ArtistMoodInsight>(), ArtistMoodAnalysisEngine.analyze(listOf(event("e1", null, "Artist A")), moods))
    }

    private fun mood(id: String, day: String, value: Double) = MoodEntryEntity(
        id = id, sourceKey = id, occurredAtLocal = day + "T12:00", timeZoneId = "UTC",
        mood = value, energy = value, stress = value, sourceRowNumber = 1, sourceBatchId = "test", importedAtEpochMs = 0L
    )

    private fun event(id: String, day: String?, artist: String) = ListeningEventEntity(
        id = id, trackId = id, trackTitle = "Track $id", artist = artist, album = null, genre = null,
        occurredAtEpochMs = null, occurredDate = day, trackDurationMs = null, playedDurationMs = null,
        source = "YANDEX_MUSIC", receivedAtEpochMs = 0L, deduplicationKey = id, eventTimePrecision = "DAY_ONLY"
    )
}