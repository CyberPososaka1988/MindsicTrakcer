package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class CrossDomainInsightsEngineTest {
    private val start = LocalDate.parse("2026-01-01")
    private val end = start.plusDays(20)

    @Test
    fun alignsMusicWithSameDayAndFutureMoodUsingExplicitPositiveLag() {
        val events = buildList {
            for (day in 0L..9L) {
                repeat((day + 1).toInt()) { occurrence ->
                    add(event("music-$day-$occurrence", start.plusDays(day).toString()))
                }
            }
        }
        val moods = (0L..10L).map { day ->
            mood("mood-$day", start.plusDays(day), day.toDouble())
        }

        val result = CrossDomainInsightsEngine.analyze(moods, events, start, end, listOf(0, 1))
        val moodSameDay = result.associations.single { it.metric == "Настроение" && it.lagDays == 0 }
        val moodNextDay = result.associations.single { it.metric == "Настроение" && it.lagDays == 1 }

        assertEquals(55, result.datedMusicEventCount)
        assertEquals(10, result.datedMusicDays)
        assertEquals(10, moodSameDay.sampleSize)
        assertEquals(10, moodNextDay.sampleSize)
        assertEquals(1.0, moodSameDay.pearson!!, 1e-9)
        assertEquals(1.0, moodNextDay.pearson!!, 1e-9)
        assertEquals(EvidenceLevel.PRELIMINARY, moodSameDay.evidenceLevel)
    }

    @Test
    fun averagesMoodWithinDayAndDoesNotInventZeroMusicDays() {
        val events = buildList {
            for (day in 0L..7L) repeat((day + 1).toInt()) { occurrence ->
                add(event("event-$day-$occurrence", start.plusDays(day).toString()))
            }
            add(event("undated", null))
        }
        val moods = buildList {
            for (day in 0L..7L) add(mood("mood-$day", start.plusDays(day), day.toDouble()))
            add(mood("same-day-extra", start, 2.0))
            add(mood("outside", start.minusDays(1), 100.0))
        }

        val result = CrossDomainInsightsEngine.analyze(moods, events, start, end, listOf(0))
        val association = result.associations.single { it.metric == "Настроение" }
        val expected = StatisticalAnalysis.assess(
            (1..8).mapIndexed { index, count ->
                count.toDouble() to if (index == 0) 1.0 else index.toDouble()
            }
        )

        assertEquals(36, result.datedMusicEventCount)
        assertEquals(8, result.datedMusicDays)
        assertEquals(8, association.sampleSize)
        assertEquals(8, association.moodObservedDays)
        assertEquals(expected.pearson!!, association.pearson!!, 1e-9)
    }

    @Test
    fun showsPreliminaryCoefficientsAtTwoMatchedDates() {
        val events = listOf(
            event("day-1-event", start.toString()),
            event("day-2-event-1", start.plusDays(1).toString()),
            event("day-2-event-2", start.plusDays(1).toString())
        )
        val moods = listOf(
            mood("mood-1", start, 1.0),
            mood("mood-2", start.plusDays(1), 2.0)
        )

        val association = CrossDomainInsightsEngine.analyze(moods, events, start, end, listOf(0))
            .associations.single { it.metric == "Настроение" }

        assertEquals(2, association.sampleSize)
        assertEquals(EvidenceLevel.INSUFFICIENT, association.evidenceLevel)
        assertEquals(1.0, association.pearson!!, 1e-9)
        assertEquals(1.0, association.spearman!!, 1e-9)
    }

    @Test
    fun showsPreliminaryCoefficientsButKeepsInsufficientEvidenceBelowEightMatchedDates() {
        val events = buildList {
            for (day in 0L..6L) repeat((day + 1).toInt()) { occurrence ->
                add(event("event-$day-$occurrence", start.plusDays(day).toString()))
            }
        }
        val moods = (0L..6L).map { day -> mood("mood-$day", start.plusDays(day), day.toDouble()) }

        val association = CrossDomainInsightsEngine.analyze(moods, events, start, end, listOf(0))
            .associations.single { it.metric == "Настроение" }

        assertEquals(7, association.sampleSize)
        assertEquals(EvidenceLevel.INSUFFICIENT, association.evidenceLevel)
        assertEquals(1.0, association.pearson!!, 1e-9)
        assertEquals(1.0, association.spearman!!, 1e-9)
    }

    @Test
    fun filtersBothSourcesToTheRequestedMusicWindowAndIgnoresInvalidDates() {
        val events = listOf(
            event("before", start.minusDays(1).toString()),
            event("inside-1", start.toString()),
            event("inside-2", start.plusDays(1).toString()),
            event("after", end.plusDays(1).toString()),
            event("invalid", "not-a-date"),
            event("undated", null)
        )
        val moods = listOf(
            mood("before", start.minusDays(1), 100.0),
            mood("inside-1", start, 1.0),
            mood("inside-2", start.plusDays(1), 2.0),
            mood("inside-3", start.plusDays(2), 3.0),
            mood("lag-tail", end.plusDays(1), 4.0)
        )

        val result = CrossDomainInsightsEngine.analyze(moods, events, start, end, listOf(0, 1))

        assertEquals(2, result.datedMusicDays)
        val sameDay = result.associations.single { it.metric == "Настроение" && it.lagDays == 0 }
        val nextDay = result.associations.single { it.metric == "Настроение" && it.lagDays == 1 }
        assertEquals(2, sameDay.sampleSize)
        assertEquals(2, nextDay.sampleSize)
        assertEquals(EvidenceLevel.INSUFFICIENT, sameDay.evidenceLevel)
        assertNull(sameDay.pearson)
        assertNull(sameDay.spearman)
        assertNull(nextDay.pearson)
        assertNull(nextDay.spearman)
    }

    @Test
    fun rejectsReversedPeriodsAndUnsupportedLags() {
        assertThrows(IllegalArgumentException::class.java) {
            CrossDomainInsightsEngine.analyze(emptyList(), emptyList(), end, start)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CrossDomainInsightsEngine.analyze(emptyList(), emptyList(), start, end, listOf(-1))
        }
    }

    private fun mood(id: String, date: LocalDate, value: Double) = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = date.atTime(12, 0).toString(),
        timeZoneId = "Europe/Stockholm",
        mood = value,
        energy = value,
        stress = value,
        sourceRowNumber = 1,
        sourceBatchId = "test",
        importedAtEpochMs = 0L
    )

    private fun event(id: String, date: String?) = ListeningEventEntity(
        id = id,
        trackId = id,
        trackTitle = "Track $id",
        artist = "Artist",
        album = null,
        genre = null,
        occurredAtEpochMs = null,
        occurredDate = date,
        trackDurationMs = null,
        playedDurationMs = null,
        source = "TEST",
        receivedAtEpochMs = 0L,
        deduplicationKey = id,
        eventTimePrecision = "DAY_ONLY"
    )
}
