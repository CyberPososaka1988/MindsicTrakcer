package com.mindsictrakcer.app.domain.experiments

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import com.mindsictrakcer.app.domain.analytics.EvidenceLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class ExperimentEngineTest {
    private val firstMusicDay = LocalDate.parse("2026-03-01")
    private val definition = ExperimentDefinition(
        title = "Музыка и настроение",
        hypothesis = "Рост числа музыкальных событий связан с более высокой оценкой настроения.",
        startDate = firstMusicDay.plusDays(1),
        endDate = firstMusicDay.plusDays(8),
        predictor = ExperimentPredictor.LISTENING_EVENTS,
        outcome = ExperimentOutcome.MOOD,
        lagDays = 1,
        minimumSampleDays = 8,
        minimumAbsoluteSpearman = 0.8
    )

    @Test
    fun alignsMusicBeforeMoodByExplicitCalendarDayLag() {
        val events = buildList {
            for (day in 0..7) {
                repeat(day + 1) { index ->
                    add(event("music-$day-$index", firstMusicDay.plusDays(day.toLong())))
                }
            }
        }
        val moods = (1..8).map { day ->
            mood("mood-$day", firstMusicDay.plusDays(day.toLong()), day.toDouble())
        }

        val result = ExperimentEngine.run(definition, events, moods)

        assertEquals(8, result.sampleSize)
        assertEquals(ExperimentResultStatus.CRITERION_MET, result.status)
        assertEquals(1.0, result.spearman!!, 1e-9)
        assertEquals(EvidenceLevel.PRELIMINARY, result.evidenceLevel)
        assertNotNull(result.pearson)
        assertTrueContains(result.explanation, "не доказательство причинности")
    }

    @Test
    fun supportsUniqueAlbumAndGenrePredictorsWithSufficientMetadataCoverage() {
        val moods = (1..8).map { day ->
            mood("mood-$day", firstMusicDay.plusDays(day.toLong()), day.toDouble())
        }

        listOf(
            ExperimentPredictor.UNIQUE_ALBUMS to "album",
            ExperimentPredictor.UNIQUE_GENRES to "genre"
        ).forEach { (predictor, dimension) ->
            val events = buildList {
                for (day in 0..7) {
                    repeat(day + 1) { index ->
                        val value = "$dimension-$index"
                        add(
                            event(
                                "$dimension-$day-$index",
                                firstMusicDay.plusDays(day.toLong()),
                                album = value.takeIf { dimension == "album" },
                                genre = value.takeIf { dimension == "genre" }
                            )
                        )
                    }
                }
            }

            val result = ExperimentEngine.run(definition.copy(predictor = predictor), events, moods)

            assertEquals(8, result.sampleSize)
            assertEquals(ExperimentResultStatus.CRITERION_MET, result.status)
            assertEquals(1.0, result.spearman!!, 1e-9)
        }
    }

    @Test
    fun excludesDaysWithInsufficientAlbumOrGenreMetadataCoverage() {
        val moods = (1..8).map { day ->
            mood("mood-$day", firstMusicDay.plusDays(day.toLong()), day.toDouble())
        }

        listOf(
            ExperimentPredictor.UNIQUE_ALBUMS to "album",
            ExperimentPredictor.UNIQUE_GENRES to "genre"
        ).forEach { (predictor, dimension) ->
            val events = buildList {
                for (day in 0..7) {
                    add(
                        event(
                            "$dimension-known-$day",
                            firstMusicDay.plusDays(day.toLong()),
                            album = "Known album".takeIf { dimension == "album" },
                            genre = "Known genre".takeIf { dimension == "genre" }
                        )
                    )
                    add(event("$dimension-missing-$day", firstMusicDay.plusDays(day.toLong())))
                }
            }

            val result = ExperimentEngine.run(definition.copy(predictor = predictor), events, moods)

            assertEquals(0, result.sampleSize)
            assertEquals(ExperimentResultStatus.INSUFFICIENT_DATA, result.status)
        }
    }

    @Test
    fun returnsInsufficientDataInsteadOfClassifyingShortSeries() {
        val events = (0..4).map { event("e$it", firstMusicDay.plusDays(it.toLong())) }
        val moods = (1..5).map { mood("m$it", firstMusicDay.plusDays(it.toLong()), it.toDouble()) }

        val result = ExperimentEngine.run(definition, events, moods)

        assertEquals(5, result.sampleSize)
        assertEquals(ExperimentResultStatus.INSUFFICIENT_DATA, result.status)
        assertEquals(null, result.spearman)
    }

    @Test
    fun suppressesCoefficientsUntilUserDefinedSampleThresholdIsMet() {
        val stricter = definition.copy(endDate = firstMusicDay.plusDays(9), minimumSampleDays = 12)
        val events = buildList {
            for (day in 0..8) {
                repeat(day + 1) { index ->
                    add(event("music-$day-$index", firstMusicDay.plusDays(day.toLong())))
                }
            }
        }
        val moods = (1..9).map { day ->
            mood("mood-$day", firstMusicDay.plusDays(day.toLong()), day.toDouble())
        }

        val result = ExperimentEngine.run(stricter, events, moods)

        assertEquals(9, result.sampleSize)
        assertEquals(ExperimentResultStatus.INSUFFICIENT_DATA, result.status)
        assertEquals(null, result.pearson)
        assertEquals(null, result.spearman)
    }

    @Test
    fun reportsNoVariabilityWhenPredictorIsConstant() {
        val events = (0..7).map { event("e$it", firstMusicDay.plusDays(it.toLong())) }
        val moods = (1..8).map { mood("m$it", firstMusicDay.plusDays(it.toLong()), it.toDouble()) }

        val result = ExperimentEngine.run(definition, events, moods)

        assertEquals(8, result.sampleSize)
        assertEquals(ExperimentResultStatus.NO_VARIABILITY, result.status)
        assertEquals(null, result.spearman)
    }

    @Test
    fun validatesLagPeriodSampleAndEffectThreshold() {
        assertNotNull(ExperimentEngine.validate(definition.copy(lagDays = 31)))
        assertNotNull(ExperimentEngine.validate(definition.copy(minimumSampleDays = 7)))
        assertNotNull(ExperimentEngine.validate(definition.copy(minimumAbsoluteSpearman = 1.1)))
        assertNotNull(ExperimentEngine.validate(definition.copy(startDate = definition.endDate.plusDays(1))))
    }

    @Test
    fun returnsInsufficientWhenArtistCoverageIsMissing() {
        val def = definition.copy(predictor = ExperimentPredictor.UNIQUE_ARTISTS)
        val events = buildList {
            for (day in 0..7) repeat(day + 1) { index ->
                add(event("music-$day-$index", firstMusicDay.plusDays(day.toLong()), artist = ""))
            }
        }
        val moods = (1..8).map { mood("m$it", firstMusicDay.plusDays(it.toLong()), it.toDouble()) }

        val result = ExperimentEngine.run(def, events, moods)

        assertEquals(0, result.sampleSize)
        assertEquals(ExperimentResultStatus.INSUFFICIENT_DATA, result.status)
    }

    private fun assertTrueContains(value: String, part: String) {
        org.junit.Assert.assertTrue(value.contains(part))
    }

    private fun event(
        id: String,
        date: LocalDate,
        artist: String = "Artist",
        album: String? = null,
        genre: String? = null
    ) = ListeningEventEntity(
        id = id, trackId = id, trackTitle = "Track $id", artist = artist,
        album = album, genre = genre, occurredAtEpochMs = null,
        occurredDate = date.toString(), trackDurationMs = null, playedDurationMs = null,
        source = "YANDEX_MUSIC", receivedAtEpochMs = 0L,
        deduplicationKey = id, eventTimePrecision = "DAY_ONLY"
    )

    private fun mood(id: String, date: LocalDate, value: Double) = MoodEntryEntity(
        id = id, sourceKey = id, occurredAtLocal = date.atTime(12, 0).toString(),
        timeZoneId = "Europe/Stockholm", mood = value, energy = value, stress = value,
        sourceRowNumber = 1, sourceBatchId = "test", importedAtEpochMs = 0L
    )
}
