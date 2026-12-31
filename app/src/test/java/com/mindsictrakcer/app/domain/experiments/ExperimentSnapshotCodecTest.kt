package com.mindsictrakcer.app.domain.experiments

import com.mindsictrakcer.app.domain.analytics.EvidenceLevel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class ExperimentSnapshotCodecTest {
    @Test
    fun roundTripsDefinitionAndFrozenResult() {
        val snapshot = ExperimentSnapshot(
            definition = ExperimentDefinition(
                title = "Музыка → настроение",
                hypothesis = "Более активная история музыки связана с оценкой настроения.",
                startDate = LocalDate.parse("2026-03-01"),
                endDate = LocalDate.parse("2026-03-31"),
                predictor = ExperimentPredictor.LISTENING_EVENTS,
                outcome = ExperimentOutcome.MOOD,
                lagDays = 1,
                minimumSampleDays = 12,
                minimumAbsoluteSpearman = 0.4
            ),
            result = ExperimentResult(
                status = ExperimentResultStatus.CRITERION_MET,
                sampleSize = 17,
                pearson = 0.52,
                spearman = 0.61,
                evidenceLevel = EvidenceLevel.PRELIMINARY,
                explanation = "Описательная ассоциация; не доказательство причинности."
            )
        )

        val restored = ExperimentSnapshotCodec.decode(ExperimentSnapshotCodec.encode(snapshot))

        assertEquals(snapshot, restored)
    }

    @Test
    fun roundTripsDraftWithoutResult() {
        val definition = ExperimentDefinition(
            title = "Draft",
            hypothesis = "There may be a day-level association.",
            startDate = LocalDate.parse("2026-01-01"),
            endDate = LocalDate.parse("2026-01-31"),
            predictor = ExperimentPredictor.UNIQUE_TRACKS,
            outcome = ExperimentOutcome.ENERGY,
            lagDays = -2
        )

        val restored = ExperimentSnapshotCodec.decode(
            ExperimentSnapshotCodec.encode(ExperimentSnapshot(definition, null))
        )

        assertEquals(definition, restored.definition)
        assertEquals(null, restored.result)
    }

    @Test
    fun rejectsUnsupportedSnapshotVersion() {
        val definition = ExperimentDefinition(
            title = "Draft",
            hypothesis = "There may be a day-level association.",
            startDate = LocalDate.parse("2026-01-01"),
            endDate = LocalDate.parse("2026-01-31"),
            predictor = ExperimentPredictor.UNIQUE_TRACKS,
            outcome = ExperimentOutcome.ENERGY,
            lagDays = 0
        )
        val json = JSONObject(ExperimentSnapshotCodec.encode(ExperimentSnapshot(definition, null)))
            .put("version", 99)
            .toString()

        assertThrows(IllegalArgumentException::class.java) {
            ExperimentSnapshotCodec.decode(json)
        }
    }
}
