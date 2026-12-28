package com.mindsictrakcer.app.domain.rules

import com.mindsictrakcer.app.data.db.CustomRuleEntity
import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RuleExecutionEngineTest {
    private val asOf = LocalDate.parse("2026-03-31")

    @Test
    fun evaluatesStoredRulesAgainstRecentPreviousAndPersonalBaselineWindows() {
        val moods = buildList {
            for (dayOffset in 0L..19L) {
                val day = asOf.minusDays(8 + dayOffset)
                val value = 4.0 + (dayOffset % 4)
                add(mood("base-$dayOffset", day, value, value, value))
            }
            add(mood("recent-1", asOf.minusDays(1), 8.0, 9.0, 2.0))
            add(mood("recent-2", asOf.minusDays(3), 9.0, 10.0, 3.0))
            add(mood("recent-3", asOf.minusDays(6), 10.0, 8.0, 4.0))
            add(mood("previous-1", asOf.minusDays(8), 4.0, 5.0, 6.0))
            add(mood("previous-2", asOf.minusDays(10), 5.0, 4.0, 7.0))
            add(mood("previous-3", asOf.minusDays(13), 6.0, 5.0, 8.0))
        }
        val events = buildList {
            for (dayOffset in listOf(1L, 3L, 6L)) {
                repeat(2) { index -> add(event("current-$dayOffset-$index", asOf.minusDays(dayOffset), "Track-$index", "Artist A")) }
            }
            for (dayOffset in listOf(8L, 10L, 13L)) {
                add(event("previous-$dayOffset", asOf.minusDays(dayOffset), "Previous", "Artist B"))
            }
        }
        val condition = RuleCondition.And(
            listOf(
                RuleCondition.Compare(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_OR_EQUAL, 5.0),
                RuleCondition.PercentChange(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_THAN, 50.0),
                RuleCondition.AbovePersonalBaseline(RuleMetric.ENERGY)
            )
        )
        val rule = CustomRuleEntity(
            id = "rule-1",
            name = "Музыка и энергия",
            conditionJson = RuleDefinitionCodec.encode(RuleDefinition("Музыка и энергия", condition)),
            actionJson = """{"type":"IN_APP_RESULT"}""",
            enabled = true,
            createdAtEpochMs = 0L
        )

        val context = RuleExecutionEngine.buildContext(events, moods, asOf)
        val results = RuleExecutionEngine.evaluate(listOf(rule), context)

        assertEquals(6.0, context.context.current[RuleMetric.LISTENING_EVENTS]!!, 0.0)
        assertEquals(3.0, context.context.previous[RuleMetric.LISTENING_EVENTS]!!, 0.0)
        assertTrue(context.context.current[RuleMetric.ENERGY]!! > context.context.personalBaseline[RuleMetric.ENERGY]!!)
        assertTrue(results.single().requiredMetricsAvailable)
        assertTrue(results.single().matched)
    }

    @Test
    fun refusesToMakeMoodDecisionWithFewerThanThreeObservedDays() {
        val moods = listOf(
            mood("one", asOf.minusDays(1), 8.0, 8.0, 8.0),
            mood("two", asOf.minusDays(3), 9.0, 9.0, 9.0)
        )
        val rule = rule("mood-rule", RuleCondition.Compare(RuleMetric.MOOD, NumericOperator.GREATER_THAN, 5.0))

        val context = RuleExecutionEngine.buildContext(emptyList(), moods, asOf)
        val result = RuleExecutionEngine.evaluate(listOf(rule), context).single()

        assertFalse(result.requiredMetricsAvailable)
        assertFalse(result.matched)
        assertTrue(result.explanation.contains("нет текущих данных"))
    }

    @Test
    fun disabledRulesAreNotEvaluated() {
        val rule = rule("disabled", RuleCondition.Compare(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_THAN, 0.0))
            .copy(enabled = false)
        val context = RuleExecutionEngine.buildContext(emptyList(), emptyList(), asOf)

        assertTrue(RuleExecutionEngine.evaluate(listOf(rule), context).isEmpty())
    }

    @Test
    fun malformedStoredRulesFailClosedAndAreReported() {
        val rule = rule("bad", RuleCondition.Compare(RuleMetric.MOOD, NumericOperator.GREATER_THAN, 5.0))
            .copy(conditionJson = """{"version":1,"name":"bad","condition":{"type":"script"}}""")
        val context = RuleExecutionEngine.buildContext(emptyList(), emptyList(), asOf)

        val result = RuleExecutionEngine.evaluate(listOf(rule), context).single()

        assertFalse(result.requiredMetricsAvailable)
        assertFalse(result.matched)
        assertTrue(result.explanation.contains("некорректное"))
    }

    private fun rule(id: String, condition: RuleCondition) = CustomRuleEntity(
        id = id,
        name = id,
        conditionJson = RuleDefinitionCodec.encode(RuleDefinition(id, condition)),
        actionJson = """{"type":"IN_APP_RESULT"}""",
        enabled = true,
        createdAtEpochMs = 0L
    )

    private fun mood(id: String, day: LocalDate, mood: Double?, energy: Double?, stress: Double?) =
        MoodEntryEntity(
            id = id, sourceKey = id, occurredAtLocal = day.atTime(12, 0).toString(),
            timeZoneId = "Europe/Stockholm", mood = mood, energy = energy, stress = stress,
            sourceRowNumber = 1, sourceBatchId = "test", importedAtEpochMs = 0L
        )

    private fun event(id: String, day: LocalDate, title: String, artist: String) =
        ListeningEventEntity(
            id = id, trackId = id, trackTitle = title, artist = artist,
            album = null, genre = null, occurredAtEpochMs = null,
            occurredDate = day.toString(), trackDurationMs = null, playedDurationMs = null,
            source = "YANDEX_MUSIC", receivedAtEpochMs = 0L,
            deduplicationKey = id, eventTimePrecision = "DAY_ONLY"
        )
}
