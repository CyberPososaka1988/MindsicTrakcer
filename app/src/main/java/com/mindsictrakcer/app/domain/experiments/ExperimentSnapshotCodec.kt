package com.mindsictrakcer.app.domain.experiments

import com.mindsictrakcer.app.domain.analytics.EvidenceLevel
import org.json.JSONObject
import java.time.LocalDate

object ExperimentSnapshotCodec {
    const val VERSION = 1

    fun encode(snapshot: ExperimentSnapshot): String {
        ExperimentEngine.validate(snapshot.definition)?.let { throw IllegalArgumentException(it) }
        val definition = snapshot.definition
        val root = JSONObject()
            .put("version", VERSION)
            .put("title", definition.title.trim())
            .put("hypothesis", definition.hypothesis.trim())
            .put("start_date", definition.startDate.toString())
            .put("end_date", definition.endDate.toString())
            .put("predictor", definition.predictor.name)
            .put("outcome", definition.outcome.name)
            .put("lag_days", definition.lagDays)
            .put("minimum_sample_days", definition.minimumSampleDays)
            .put("minimum_absolute_spearman", definition.minimumAbsoluteSpearman)
        val result = snapshot.result
        if (result == null) {
            root.put("result", JSONObject.NULL)
        } else {
            root.put(
                "result",
                JSONObject()
                    .put("status", result.status.name)
                    .put("sample_size", result.sampleSize)
                    .putNullable("pearson", result.pearson)
                    .putNullable("spearman", result.spearman)
                    .put("evidence_level", result.evidenceLevel.name)
                    .put("explanation", result.explanation)
            )
        }
        return root.toString()
    }

    fun decode(json: String): ExperimentSnapshot {
        val root = JSONObject(json)
        require(root.getInt("version") == VERSION) { "Неизвестная версия снимка эксперимента." }
        val definition = ExperimentDefinition(
            title = root.getString("title"),
            hypothesis = root.getString("hypothesis"),
            startDate = LocalDate.parse(root.getString("start_date")),
            endDate = LocalDate.parse(root.getString("end_date")),
            predictor = enumValueOf(root.getString("predictor")),
            outcome = enumValueOf(root.getString("outcome")),
            lagDays = root.getInt("lag_days"),
            minimumSampleDays = root.getInt("minimum_sample_days"),
            minimumAbsoluteSpearman = root.getDouble("minimum_absolute_spearman")
        )
        ExperimentEngine.validate(definition)?.let { throw IllegalArgumentException(it) }
        val result = if (root.isNull("result")) null else {
            val item = root.getJSONObject("result")
            val sample = item.getInt("sample_size")
            require(sample >= 0) { "Некорректный размер выборки в снимке эксперимента." }
            ExperimentResult(
                status = enumValueOf(item.getString("status")),
                sampleSize = sample,
                pearson = item.doubleOrNull("pearson"),
                spearman = item.doubleOrNull("spearman"),
                evidenceLevel = enumValueOf(item.getString("evidence_level")),
                explanation = item.getString("explanation")
            )
        }
        return ExperimentSnapshot(definition, result)
    }

    private fun JSONObject.putNullable(key: String, value: Double?): JSONObject =
        put(key, value ?: JSONObject.NULL)

    private fun JSONObject.doubleOrNull(key: String): Double? =
        if (isNull(key)) null else getDouble(key)
}
