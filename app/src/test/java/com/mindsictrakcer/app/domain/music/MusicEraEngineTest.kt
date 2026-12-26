package com.mindsictrakcer.app.domain.music

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MusicEraEngineTest {
    @Test
    fun confirmsPersistentArtistProfileChangeAcrossTwoMonthWindows() {
        val events = buildList {
            addMonth(this, YearMonth.of(2026, 1), "Artist A", "Artist B")
            addMonth(this, YearMonth.of(2026, 2), "Artist A", "Artist B")
            addMonth(this, YearMonth.of(2026, 3), "Artist C", "Artist D")
            addMonth(this, YearMonth.of(2026, 4), "Artist C", "Artist D")
        }

        val result = MusicEraEngine.analyze(events)

        assertEquals(MusicEraReadiness.PROFILE_CHANGES_DETECTED, result.readiness)
        assertEquals(4, result.monthlyProfiles.size)
        assertEquals(1, result.transitions.size)
        assertEquals(MusicEraTransitionStatus.CONFIRMED, result.transitions.single().status)
        assertTrue(result.transitions.single().profileDistance >= MusicEraEngine.CHANGE_DISTANCE_THRESHOLD)
        assertEquals(2, result.eras.size)
        assertEquals(YearMonth.of(2026, 1), result.eras[0].startMonth)
        assertEquals(YearMonth.of(2026, 2), result.eras[0].endMonth)
        assertEquals(YearMonth.of(2026, 3), result.eras[1].startMonth)
        assertEquals("Artist A", result.eras[0].dominantArtist)
        assertEquals("Artist C", result.eras[1].dominantArtist)
        assertTrue(result.eras.all { it.sufficientEvidence })
    }

    @Test
    fun oneMonthSpikeIsProvisionalAndDoesNotSplitAnEra() {
        val events = buildList {
            addMonth(this, YearMonth.of(2026, 1), "Artist A", "Artist B")
            addMonth(this, YearMonth.of(2026, 2), "Artist A", "Artist B")
            addMonth(this, YearMonth.of(2026, 3), "Artist C", "Artist D")
            addMonth(this, YearMonth.of(2026, 4), "Artist A", "Artist B")
        }

        val result = MusicEraEngine.analyze(events)

        assertEquals(MusicEraReadiness.PROFILE_AVAILABLE, result.readiness)
        assertTrue(result.transitions.isNotEmpty())
        assertTrue(result.transitions.all { it.status == MusicEraTransitionStatus.PROVISIONAL })
        assertEquals(1, result.eras.size)
        assertEquals(4, result.eras.single().monthCount)
    }

    @Test
    fun missingArtistMetadataDoesNotProduceAnEraClaim() {
        val events = buildList {
            for (month in 1..3) {
                val yearMonth = YearMonth.of(2026, month)
                for (day in 1..4) {
                    for (n in 1..3) add(event("id-$month-$day-$n", yearMonth.atDay(day), "", ""))
                }
            }
        }

        val result = MusicEraEngine.analyze(events)

        assertEquals(MusicEraReadiness.INSUFFICIENT_HISTORY, result.readiness)
        assertFalse(result.monthlyProfiles.any { it.eligibleForComparison })
        assertTrue(result.eras.isNotEmpty())
        assertFalse(result.eras.single().sufficientEvidence)
        assertEquals(0.0, result.monthlyProfiles.first().artistCoverage!!, 0.0)
    }

    @Test
    fun undatedEventsAreNotAssignedToAnInventedMonth() {
        val result = MusicEraEngine.analyze(listOf(event("unknown", null, "Artist", "Track")))

        assertEquals(MusicEraReadiness.NO_DATED_HISTORY, result.readiness)
        assertTrue(result.monthlyProfiles.isEmpty())
        assertTrue(result.eras.isEmpty())
        assertNull(result.monthlyProfiles.firstOrNull())
    }

    @Test
    fun missingMonthBreaksSegmentsInsteadOfBridgingUnknownHistory() {
        val events = buildList {
            addMonth(this, YearMonth.of(2026, 1), "Artist A", "Artist B")
            addMonth(this, YearMonth.of(2026, 3), "Artist A", "Artist B")
        }

        val result = MusicEraEngine.analyze(events)

        assertEquals(3, result.monthlyProfiles.size)
        assertEquals(2, result.eras.size)
        assertEquals(YearMonth.of(2026, 1), result.eras.first().startMonth)
        assertEquals(YearMonth.of(2026, 3), result.eras.last().startMonth)
    }

    private fun addMonth(
        target: MutableList<ListeningEventEntity>,
        month: YearMonth,
        dominantArtist: String,
        secondaryArtist: String
    ) {
        for (day in 1..8) {
            for (n in 1..1) {
                val artist = if (day <= 6) dominantArtist else secondaryArtist
                target += event(
                    id = "${month}-$day-$n",
                    date = month.atDay(day),
                    artist = artist,
                    title = "Track-${month}-$day-$n"
                )
            }
            if (day == 1 || day == 2 || day == 3 || day == 4) {
                val artist = if (day <= 3) dominantArtist else secondaryArtist
                target += event(
                    id = "${month}-$day-extra",
                    date = month.atDay(day),
                    artist = artist,
                    title = "Extra-${month}-$day"
                )
            }
        }
    }

    private fun event(
        id: String,
        date: LocalDate?,
        artist: String,
        title: String
    ) = ListeningEventEntity(
        id = id,
        trackId = id,
        trackTitle = title,
        artist = artist,
        album = null,
        genre = null,
        occurredAtEpochMs = null,
        occurredDate = date?.toString(),
        trackDurationMs = null,
        playedDurationMs = null,
        source = "YANDEX_MUSIC",
        receivedAtEpochMs = 0L,
        deduplicationKey = id,
        eventTimePrecision = "DAY_ONLY"
    )
}
