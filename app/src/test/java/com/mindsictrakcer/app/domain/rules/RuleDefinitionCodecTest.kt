package com.mindsictrakcer.app.domain.rules

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleDefinitionCodecTest {
    @Test
    fun roundTripsNestedTypedAndOrNotTree() {
        val definition = RuleDefinition(
            name = "Музыка и энергия",
            condition = RuleCondition.And(
                listOf(
                    RuleCondition.PercentChange(
                        RuleMetric.LISTENING_EVENTS,
                        NumericOperator.GREATER_OR_EQUAL,
                        25.0
                    ),
                    RuleCondition.Not(
                        RuleCondition.Or(
                            listOf(
                                RuleCondition.AbovePersonalBaseline(RuleMetric.ENERGY),
                                RuleCondition.Compare(RuleMetric.STRESS, NumericOperator.GREATER_THAN, 8.0)
                            )
                        )
                    )
                )
            )
        )

        val restored = RuleDefinitionCodec.decode(RuleDefinitionCodec.encode(definition))

        assertEquals(definition, restored)
    }

    @Test
    fun rejectsBlankOrOversizedRuleNamesAndNonFiniteThresholds() {
        assertTrue(
            RuleDefinitionValidator.validate(
                RuleDefinition("  ", RuleCondition.Compare(RuleMetric.MOOD, NumericOperator.GREATER_THAN, 5.0))
            ) != null
        )
        assertTrue(
            RuleDefinitionValidator.validate(
                RuleDefinition("x".repeat(RuleDefinitionValidator.MAX_NAME_LENGTH + 1), RuleCondition.Compare(RuleMetric.MOOD, NumericOperator.GREATER_THAN, 5.0))
            ) != null
        )
        assertTrue(
            RuleDefinitionValidator.validate(
                RuleDefinition("test", RuleCondition.Compare(RuleMetric.MOOD, NumericOperator.GREATER_THAN, Double.NaN))
            ) != null
        )
    }

    @Test
    fun rejectsUnknownConditionTypesAndOperatorsInsteadOfExecutingThem() {
        val unknownType = JSONObject()
            .put("version", RuleDefinitionCodec.VERSION)
            .put("name", "Unsafe")
            .put("condition", JSONObject().put("type", "execute_sql").put("query", "DROP TABLE"))
            .toString()
        assertThrows(IllegalArgumentException::class.java) {
            RuleDefinitionCodec.decode(unknownType)
        }

        val unknownOperator = JSONObject()
            .put("version", RuleDefinitionCodec.VERSION)
            .put("name", "Invalid")
            .put(
                "condition",
                JSONObject()
                    .put("type", "compare")
                    .put("metric", RuleMetric.MOOD.name)
                    .put("operator", "LIKE")
                    .put("threshold", 5.0)
            )
            .toString()
        assertThrows(IllegalArgumentException::class.java) {
            RuleDefinitionCodec.decode(unknownOperator)
        }
    }

    @Test
    fun rejectsEmptyAndOversizedGroups() {
        assertThrows(IllegalArgumentException::class.java) {
            RuleDefinitionCodec.encode(RuleDefinition("Empty", RuleCondition.And(emptyList())))
        }
        val tooMany = RuleCondition.Or(
            List(RuleDefinitionValidator.MAX_CHILDREN_PER_GROUP + 1) {
                RuleCondition.Compare(RuleMetric.ENERGY, NumericOperator.GREATER_THAN, 5.0)
            }
        )
        assertTrue(RuleDefinitionValidator.validate(RuleDefinition("Large", tooMany)) != null)
    }
}
