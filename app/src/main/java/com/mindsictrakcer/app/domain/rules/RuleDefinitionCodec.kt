package com.mindsictrakcer.app.domain.rules

import org.json.JSONArray
import org.json.JSONObject

data class RuleDefinition(
    val name: String,
    val condition: RuleCondition
)

object RuleDefinitionValidator {
    const val MAX_NAME_LENGTH = 64
    const val MAX_CONDITION_NODES = 32
    const val MAX_DEPTH = 8
    const val MAX_CHILDREN_PER_GROUP = 8

    fun validate(definition: RuleDefinition): String? {
        val name = definition.name.trim()
        if (name.isEmpty()) return "У правила должно быть название."
        if (name.length > MAX_NAME_LENGTH) return "Название правила не должно превышать $MAX_NAME_LENGTH символов."
        var nodes = 0

        fun visit(condition: RuleCondition, depth: Int): String? {
            nodes++
            if (nodes > MAX_CONDITION_NODES) return "Слишком много условий: максимум $MAX_CONDITION_NODES."
            if (depth > MAX_DEPTH) return "Слишком глубокая вложенность: максимум $MAX_DEPTH уровней."
            return when (condition) {
                is RuleCondition.Compare -> {
                    if (!condition.threshold.isFinite()) "Порог должен быть конечным числом." else null
                }
                is RuleCondition.PercentChange -> {
                    if (!condition.thresholdPercent.isFinite()) "Процентное изменение должно быть конечным числом." else null
                }
                is RuleCondition.AbovePersonalBaseline,
                is RuleCondition.BelowPersonalBaseline -> null
                is RuleCondition.And -> validateGroup(condition.conditions, depth, ::visit)
                is RuleCondition.Or -> validateGroup(condition.conditions, depth, ::visit)
                is RuleCondition.Not -> visit(condition.condition, depth + 1)
            }
        }
        return visit(definition.condition, 1)
    }

    private fun validateGroup(
        conditions: List<RuleCondition>,
        depth: Int,
        visit: (RuleCondition, Int) -> String?
    ): String? {
        if (conditions.isEmpty()) return "Логическая группа не может быть пустой."
        if (conditions.size > MAX_CHILDREN_PER_GROUP) {
            return "В одной логической группе допускается не более $MAX_CHILDREN_PER_GROUP условий."
        }
        conditions.forEach { child ->
            visit(child, depth + 1)?.let { return it }
        }
        return null
    }
}

/**
 * Safe, versioned JSON codec for the typed rule AST.
 * Unknown node types/operators/metrics are rejected. No expression or code evaluation exists.
 */
object RuleDefinitionCodec {
    const val VERSION = 1

    fun encode(definition: RuleDefinition): String {
        RuleDefinitionValidator.validate(definition)?.let { throw IllegalArgumentException(it) }
        return JSONObject()
            .put("version", VERSION)
            .put("name", definition.name.trim())
            .put("condition", encodeCondition(definition.condition))
            .toString()
    }

    fun decode(json: String): RuleDefinition {
        val root = JSONObject(json)
        require(root.getInt("version") == VERSION) { "Неизвестная версия сохранённого правила." }
        val name = root.getString("name")
        val condition = decodeCondition(root.getJSONObject("condition"), 1, Counter())
        val definition = RuleDefinition(name, condition)
        RuleDefinitionValidator.validate(definition)?.let { throw IllegalArgumentException(it) }
        return definition
    }

    private fun encodeCondition(condition: RuleCondition): JSONObject = when (condition) {
        is RuleCondition.Compare -> JSONObject()
            .put("type", "compare")
            .put("metric", condition.metric.name)
            .put("operator", condition.operator.name)
            .put("threshold", condition.threshold)
        is RuleCondition.PercentChange -> JSONObject()
            .put("type", "percent_change")
            .put("metric", condition.metric.name)
            .put("operator", condition.operator.name)
            .put("threshold_percent", condition.thresholdPercent)
        is RuleCondition.AbovePersonalBaseline -> JSONObject()
            .put("type", "above_personal_baseline")
            .put("metric", condition.metric.name)
        is RuleCondition.BelowPersonalBaseline -> JSONObject()
            .put("type", "below_personal_baseline")
            .put("metric", condition.metric.name)
        is RuleCondition.And -> groupJson("and", condition.conditions)
        is RuleCondition.Or -> groupJson("or", condition.conditions)
        is RuleCondition.Not -> JSONObject()
            .put("type", "not")
            .put("condition", encodeCondition(condition.condition))
    }

    private fun groupJson(type: String, conditions: List<RuleCondition>): JSONObject {
        val children = JSONArray()
        conditions.forEach { children.put(encodeCondition(it)) }
        return JSONObject().put("type", type).put("conditions", children)
    }

    private data class Counter(var nodes: Int = 0)

    private fun decodeCondition(node: JSONObject, depth: Int, counter: Counter): RuleCondition {
        counter.nodes++
        require(counter.nodes <= RuleDefinitionValidator.MAX_CONDITION_NODES) { "В сохранённом правиле слишком много условий." }
        require(depth <= RuleDefinitionValidator.MAX_DEPTH) { "В сохранённом правиле слишком глубокая вложенность." }

        fun metric(): RuleMetric = enumValueOf(node.getString("metric"))
        fun operator(): NumericOperator = enumValueOf(node.getString("operator"))
        return when (node.getString("type")) {
            "compare" -> RuleCondition.Compare(
                metric(),
                operator(),
                node.getDouble("threshold")
            )
            "percent_change" -> RuleCondition.PercentChange(
                metric(),
                operator(),
                node.getDouble("threshold_percent")
            )
            "above_personal_baseline" -> RuleCondition.AbovePersonalBaseline(metric())
            "below_personal_baseline" -> RuleCondition.BelowPersonalBaseline(metric())
            "and" -> decodeGroup(node.getJSONArray("conditions"), depth, counter, true)
            "or" -> decodeGroup(node.getJSONArray("conditions"), depth, counter, false)
            "not" -> RuleCondition.Not(decodeCondition(node.getJSONObject("condition"), depth + 1, counter))
            else -> throw IllegalArgumentException("Неизвестный тип условия правила.")
        }
    }

    private fun decodeGroup(
        children: JSONArray,
        depth: Int,
        counter: Counter,
        and: Boolean
    ): RuleCondition {
        require(children.length() in 1..RuleDefinitionValidator.MAX_CHILDREN_PER_GROUP) {
            "Недопустимое количество условий в логической группе."
        }
        val conditions = (0 until children.length()).map { index ->
            decodeCondition(children.getJSONObject(index), depth + 1, counter)
        }
        return if (and) RuleCondition.And(conditions) else RuleCondition.Or(conditions)
    }
}
