package com.mindsictrakcer.app.domain.rules

enum class RuleMetric { LISTENING_EVENTS, UNIQUE_TRACKS, UNIQUE_ARTISTS, MOOD, ENERGY, STRESS }
enum class NumericOperator { GREATER_THAN, GREATER_OR_EQUAL, LESS_THAN, LESS_OR_EQUAL, EQUAL }

sealed interface RuleCondition {
    data class Compare(
        val metric: RuleMetric,
        val operator: NumericOperator,
        val threshold: Double
    ) : RuleCondition

    data class PercentChange(
        val metric: RuleMetric,
        val operator: NumericOperator,
        val thresholdPercent: Double
    ) : RuleCondition

    data class AbovePersonalBaseline(val metric: RuleMetric) : RuleCondition
    data class BelowPersonalBaseline(val metric: RuleMetric) : RuleCondition
    data class And(val conditions: List<RuleCondition>) : RuleCondition
    data class Or(val conditions: List<RuleCondition>) : RuleCondition
    data class Not(val condition: RuleCondition) : RuleCondition
}

data class RuleEvaluationContext(
    val current: Map<RuleMetric, Double>,
    val previous: Map<RuleMetric, Double> = emptyMap(),
    val personalBaseline: Map<RuleMetric, Double> = emptyMap()
)

/** Pure typed evaluator. No executable expressions, SQL or scripts are accepted from users. */
object RuleEvaluator {
    fun evaluate(condition: RuleCondition, context: RuleEvaluationContext): Boolean = when (condition) {
        is RuleCondition.Compare -> context.current[condition.metric]?.let {
            compare(it, condition.operator, condition.threshold)
        } ?: false
        is RuleCondition.PercentChange -> {
            val current = context.current[condition.metric]
            val previous = context.previous[condition.metric]
            if (current == null || previous == null || previous == 0.0) false
            else compare(((current - previous) / kotlin.math.abs(previous)) * 100.0, condition.operator, condition.thresholdPercent)
        }
        is RuleCondition.AbovePersonalBaseline -> {
            val current = context.current[condition.metric]
            val baseline = context.personalBaseline[condition.metric]
            current != null && baseline != null && current > baseline
        }
        is RuleCondition.BelowPersonalBaseline -> {
            val current = context.current[condition.metric]
            val baseline = context.personalBaseline[condition.metric]
            current != null && baseline != null && current < baseline
        }
        is RuleCondition.And -> condition.conditions.isNotEmpty() && condition.conditions.all { evaluate(it, context) }
        is RuleCondition.Or -> condition.conditions.isNotEmpty() && condition.conditions.any { evaluate(it, context) }
        is RuleCondition.Not -> !evaluate(condition.condition, context)
    }

    private fun compare(actual: Double, operator: NumericOperator, expected: Double): Boolean {
        if (!actual.isFinite() || !expected.isFinite()) return false
        return when (operator) {
            NumericOperator.GREATER_THAN -> actual > expected
            NumericOperator.GREATER_OR_EQUAL -> actual >= expected
            NumericOperator.LESS_THAN -> actual < expected
            NumericOperator.LESS_OR_EQUAL -> actual <= expected
            NumericOperator.EQUAL -> actual == expected
        }
    }
}
