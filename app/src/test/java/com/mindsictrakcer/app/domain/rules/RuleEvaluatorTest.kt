package com.mindsictrakcer.app.domain.rules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEvaluatorTest {
    private val context = RuleEvaluationContext(
        current = mapOf(RuleMetric.LISTENING_EVENTS to 30.0, RuleMetric.ENERGY to 7.0),
        previous = mapOf(RuleMetric.LISTENING_EVENTS to 20.0),
        personalBaseline = mapOf(RuleMetric.LISTENING_EVENTS to 18.0, RuleMetric.ENERGY to 6.0)
    )

    @Test
    fun evaluatesNestedAndOrNotTree() {
        val condition = RuleCondition.And(listOf(
            RuleCondition.Compare(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_THAN, 25.0),
            RuleCondition.Or(listOf(
                RuleCondition.Compare(RuleMetric.ENERGY, NumericOperator.GREATER_OR_EQUAL, 7.0),
                RuleCondition.Not(RuleCondition.Compare(RuleMetric.ENERGY, NumericOperator.LESS_THAN, 4.0))
            ))
        ))
        assertTrue(RuleEvaluator.evaluate(condition, context))
    }

    @Test
    fun calculatesPercentChangeRelativeToPreviousPeriod() {
        assertTrue(RuleEvaluator.evaluate(
            RuleCondition.PercentChange(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_OR_EQUAL, 50.0),
            context
        ))
        assertFalse(RuleEvaluator.evaluate(
            RuleCondition.PercentChange(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_THAN, 60.0),
            context
        ))
    }

    @Test
    fun handlesMissingPreviousAndZeroDenominatorAsFalse() {
        val missing = RuleEvaluationContext(current = mapOf(RuleMetric.LISTENING_EVENTS to 5.0))
        assertFalse(RuleEvaluator.evaluate(
            RuleCondition.PercentChange(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_THAN, 5.0),
            missing
        ))
        val zero = RuleEvaluationContext(
            current = mapOf(RuleMetric.LISTENING_EVENTS to 5.0),
            previous = mapOf(RuleMetric.LISTENING_EVENTS to 0.0)
        )
        assertFalse(RuleEvaluator.evaluate(
            RuleCondition.PercentChange(RuleMetric.LISTENING_EVENTS, NumericOperator.GREATER_THAN, 5.0),
            zero
        ))
    }

    @Test
    fun comparesAgainstPersonalBaselineOnlyWhenBothValuesExist() {
        assertTrue(RuleEvaluator.evaluate(RuleCondition.AbovePersonalBaseline(RuleMetric.ENERGY), context))
        assertFalse(RuleEvaluator.evaluate(RuleCondition.BelowPersonalBaseline(RuleMetric.ENERGY), context))
        assertFalse(RuleEvaluator.evaluate(RuleCondition.AbovePersonalBaseline(RuleMetric.MOOD), context))
    }

    @Test
    fun emptyLogicalGroupsFailClosed() {
        assertFalse(RuleEvaluator.evaluate(RuleCondition.And(emptyList()), context))
        assertFalse(RuleEvaluator.evaluate(RuleCondition.Or(emptyList()), context))
    }
}
