package com.mindsictrakcer.app.domain.rules

import com.mindsictrakcer.app.data.db.CustomRuleEntity
import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import com.mindsictrakcer.app.domain.analytics.PersonalBaselineEngine
import java.time.LocalDate

data class RuleMetricEvidence(
    val currentObservedDays: Int,
    val previousObservedDays: Int,
    val baselineObservedDays: Int
)

data class RuleExecutionContext(
    val evaluationDate: LocalDate,
    val context: RuleEvaluationContext,
    val evidence: Map<RuleMetric, RuleMetricEvidence>
)

data class RuleExecutionResult(
    val ruleId: String,
    val ruleName: String,
    val matched: Boolean,
    val requiredMetricsAvailable: Boolean,
    val explanation: String
)

object RuleExecutionEngine {
    const val WINDOW_DAYS = 7L
    const val MIN_OBSERVED_DAYS = 3

    fun buildContext(
        events: List<ListeningEventEntity>,
        moods: List<MoodEntryEntity>,
        asOfDate: LocalDate
    ): RuleExecutionContext {
        val currentStart = asOfDate.minusDays(WINDOW_DAYS - 1)
        val previousEnd = currentStart.minusDays(1)
        val previousStart = previousEnd.minusDays(WINDOW_DAYS - 1)
        val currentMusic = events.mapNotNull { event ->
            val day = event.occurredDate?.let(::parseDate) ?: return@mapNotNull null
            if (day.isBefore(currentStart) || day.isAfter(asOfDate)) null else day to event
        }
        val previousMusic = events.mapNotNull { event ->
            val day = event.occurredDate?.let(::parseDate) ?: return@mapNotNull null
            if (day.isBefore(previousStart) || day.isAfter(previousEnd)) null else day to event
        }
        val currentMood = dailyMoodMeans(moods, currentStart, asOfDate)
        val previousMood = dailyMoodMeans(moods, previousStart, previousEnd)
        val baseline = PersonalBaselineEngine.analyze(moods, asOfDate)

        val current = linkedMapOf<RuleMetric, Double>()
        val previous = linkedMapOf<RuleMetric, Double>()
        val personalBaseline = linkedMapOf<RuleMetric, Double>()
        val evidence = linkedMapOf<RuleMetric, RuleMetricEvidence>()

        fun addMusicMetrics(
            rows: List<Pair<LocalDate, ListeningEventEntity>>,
            target: MutableMap<RuleMetric, Double>,
            isCurrent: Boolean
        ) {
            val activeDays = rows.map { it.first }.distinct().size
            val artists = rows.flatMap { (_, event) ->
                event.artist.split(',').map(String::trim).filter(String::isNotBlank)
            }.distinct()
            val tracks = rows.map { (_, event) ->
                event.trackId?.takeIf { it.isNotBlank() } ?: "${event.trackTitle}|${event.artist}"
            }.distinct()
            val artistCoverage = if (rows.isEmpty()) 0.0 else {
                rows.count { (_, event) -> event.artist.split(',').any { it.isNotBlank() } }.toDouble() / rows.size
            }
            if (activeDays >= MIN_OBSERVED_DAYS) {
                target[RuleMetric.LISTENING_EVENTS] = rows.size.toDouble()
                target[RuleMetric.UNIQUE_TRACKS] = tracks.size.toDouble()
                if (artistCoverage >= 0.60 && artists.isNotEmpty()) {
                    target[RuleMetric.UNIQUE_ARTISTS] = artists.size.toDouble()
                }
            }
            listOf(RuleMetric.LISTENING_EVENTS, RuleMetric.UNIQUE_TRACKS, RuleMetric.UNIQUE_ARTISTS).forEach { metric ->
                val old = evidence[metric] ?: RuleMetricEvidence(0, 0, 0)
                evidence[metric] = if (isCurrent) old.copy(currentObservedDays = activeDays)
                else old.copy(previousObservedDays = activeDays)
            }
        }

        addMusicMetrics(currentMusic, current, true)
        addMusicMetrics(previousMusic, previous, false)

        fun addMoodMetric(
            metric: RuleMetric,
            currentValues: Map<LocalDate, Double>,
            previousValues: Map<LocalDate, Double>,
            baselineMedian: Double?,
            baselineDays: Int
        ) {
            if (currentValues.size >= MIN_OBSERVED_DAYS) current[metric] = currentValues.values.average()
            if (previousValues.size >= MIN_OBSERVED_DAYS) previous[metric] = previousValues.values.average()
            if (baselineDays >= PersonalBaselineEngine.MIN_BASELINE_DAYS && baselineMedian != null) {
                personalBaseline[metric] = baselineMedian
            }
            evidence[metric] = RuleMetricEvidence(
                currentObservedDays = currentValues.size,
                previousObservedDays = previousValues.size,
                baselineObservedDays = baselineDays
            )
        }

        addMoodMetric(
            RuleMetric.MOOD,
            currentMood.mood,
            previousMood.mood,
            baseline.mood.baselineMedian,
            baseline.mood.baselineDays
        )
        addMoodMetric(
            RuleMetric.ENERGY,
            currentMood.energy,
            previousMood.energy,
            baseline.energy.baselineMedian,
            baseline.energy.baselineDays
        )
        addMoodMetric(
            RuleMetric.STRESS,
            currentMood.stress,
            previousMood.stress,
            baseline.stress.baselineMedian,
            baseline.stress.baselineDays
        )

        return RuleExecutionContext(
            evaluationDate = asOfDate,
            context = RuleEvaluationContext(current, previous, personalBaseline),
            evidence = evidence
        )
    }

    fun evaluate(
        rules: List<CustomRuleEntity>,
        execution: RuleExecutionContext
    ): List<RuleExecutionResult> = rules
        .filter { it.enabled }
        .map { rule ->
            val definition = runCatching { RuleDefinitionCodec.decode(rule.conditionJson) }.getOrNull()
            if (definition == null) {
                RuleExecutionResult(
                    ruleId = rule.id,
                    ruleName = rule.name,
                    matched = false,
                    requiredMetricsAvailable = false,
                    explanation = "Правило содержит некорректное или неподдерживаемое условие. Оно не запускалось."
                )
            } else {
                val required = definition.condition.requiredMetrics()
                val missingCurrent = required.filter { it !in execution.context.current }
                val previousRequired = definition.condition.previousMetrics()
                val missingPrevious = previousRequired.filter { it !in execution.context.previous }
                val baselineRequired = definition.condition.baselineMetrics()
                val missingBaseline = baselineRequired.filter { it !in execution.context.personalBaseline }
                val available = missingCurrent.isEmpty() && missingPrevious.isEmpty() && missingBaseline.isEmpty()
                val matched = available && RuleEvaluator.evaluate(definition.condition, execution.context)
                val details = buildList {
                    if (missingCurrent.isNotEmpty()) add("нет текущих данных: ${missingCurrent.joinToString { it.label() }}")
                    if (missingPrevious.isNotEmpty()) add("нет предыдущего периода: ${missingPrevious.joinToString { it.label() }}")
                    if (missingBaseline.isNotEmpty()) add("личная база недостаточна: ${missingBaseline.joinToString { it.label() }}")
                }
                RuleExecutionResult(
                    ruleId = rule.id,
                    ruleName = rule.name,
                    matched = matched,
                    requiredMetricsAvailable = available,
                    explanation = when {
                        !available -> details.joinToString("; ")
                        matched -> "Условие выполнено для окна 7 календарных дней."
                        else -> "Условие не выполнено для окна 7 календарных дней."
                    }
                )
            }
        }

    private data class MoodDailyValues(
        val mood: Map<LocalDate, Double>,
        val energy: Map<LocalDate, Double>,
        val stress: Map<LocalDate, Double>
    )

    private fun dailyMoodMeans(
        entries: List<MoodEntryEntity>,
        start: LocalDate,
        end: LocalDate
    ): MoodDailyValues {
        val dated = entries.mapNotNull { entry ->
            val day = parseDate(entry.occurredAtLocal) ?: return@mapNotNull null
            if (day.isBefore(start) || day.isAfter(end)) return@mapNotNull null
            day to entry
        }.groupBy({ it.first }, { it.second })

        fun average(selector: (MoodEntryEntity) -> Double?): Map<LocalDate, Double> =
            dated.mapNotNull { (day, rows) ->
                rows.mapNotNull { selector(it)?.takeIf(Double::isFinite) }
                    .takeIf { it.isNotEmpty() }?.average()?.let { day to it }
            }.toMap()

        return MoodDailyValues(
            mood = average { it.mood },
            energy = average { it.energy },
            stress = average { it.stress }
        )
    }

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value.take(10)) }.getOrNull()

    private fun RuleCondition.requiredMetrics(): Set<RuleMetric> = when (this) {
        is RuleCondition.Compare -> setOf(metric)
        is RuleCondition.PercentChange -> setOf(metric)
        is RuleCondition.AbovePersonalBaseline -> setOf(metric)
        is RuleCondition.BelowPersonalBaseline -> setOf(metric)
        is RuleCondition.And -> conditions.flatMap { it.requiredMetrics() }.toSet()
        is RuleCondition.Or -> conditions.flatMap { it.requiredMetrics() }.toSet()
        is RuleCondition.Not -> condition.requiredMetrics()
    }

    private fun RuleCondition.previousMetrics(): Set<RuleMetric> = when (this) {
        is RuleCondition.PercentChange -> setOf(metric)
        is RuleCondition.And -> conditions.flatMap { it.previousMetrics() }.toSet()
        is RuleCondition.Or -> conditions.flatMap { it.previousMetrics() }.toSet()
        is RuleCondition.Not -> condition.previousMetrics()
        else -> emptySet()
    }

    private fun RuleCondition.baselineMetrics(): Set<RuleMetric> = when (this) {
        is RuleCondition.AbovePersonalBaseline -> setOf(metric)
        is RuleCondition.BelowPersonalBaseline -> setOf(metric)
        is RuleCondition.And -> conditions.flatMap { it.baselineMetrics() }.toSet()
        is RuleCondition.Or -> conditions.flatMap { it.baselineMetrics() }.toSet()
        is RuleCondition.Not -> condition.baselineMetrics()
        else -> emptySet()
    }

    private fun RuleMetric.label(): String = when (this) {
        RuleMetric.LISTENING_EVENTS -> "события музыки"
        RuleMetric.UNIQUE_TRACKS -> "уникальные треки"
        RuleMetric.UNIQUE_ARTISTS -> "исполнители"
        RuleMetric.MOOD -> "настроение"
        RuleMetric.ENERGY -> "энергия"
        RuleMetric.STRESS -> "стресс"
    }
}
