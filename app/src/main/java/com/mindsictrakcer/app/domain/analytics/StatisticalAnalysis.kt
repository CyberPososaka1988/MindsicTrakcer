package com.mindsictrakcer.app.domain.analytics

import java.time.LocalDate

enum class EvidenceLevel { INSUFFICIENT, PRELIMINARY, EXPLORATORY, STABILITY_REVIEW }

data class AssociationResult(
    val sampleSize: Int,
    val pearson: Double?,
    val spearman: Double?,
    val evidenceLevel: EvidenceLevel
)

object StatisticalAnalysis {
    /** Minimum matched days for the result to leave the insufficient-evidence category. */
    const val MINIMUM_ASSOCIATION_DAYS = 8
    /** Two points are the mathematical minimum for a Pearson/Spearman coefficient. */
    const val MINIMUM_COEFFICIENT_DAYS = 2

    fun assess(points: List<Pair<Double, Double>>): AssociationResult {
        val valid = points.filter { it.first.isFinite() && it.second.isFinite() }
        val n = valid.size
        val level = when {
            n < MINIMUM_ASSOCIATION_DAYS -> EvidenceLevel.INSUFFICIENT
            n < 20 -> EvidenceLevel.PRELIMINARY
            n < 30 -> EvidenceLevel.EXPLORATORY
            else -> EvidenceLevel.STABILITY_REVIEW
        }
        if (n < MINIMUM_COEFFICIENT_DAYS) return AssociationResult(n, null, null, level)
        return AssociationResult(
            sampleSize = n,
            pearson = correlation(valid.map { it.first }, valid.map { it.second }),
            spearman = correlation(ranks(valid.map { it.first }), ranks(valid.map { it.second })),
            evidenceLevel = level
        )
    }

    /**
     * lagDays=0 compares same calendar dates. Positive values mean music precedes mood
     * by that many complete calendar days. Negative values mean mood precedes music.
     * Missing dates are omitted, never interpolated.
     */
    fun alignDailyLag(
        musicByDay: Map<LocalDate, Double>,
        moodByDay: Map<LocalDate, Double>,
        lagDays: Long
    ): List<Pair<Double, Double>> = musicByDay.entries.mapNotNull { (musicDay, musicValue) ->
        val moodDay = musicDay.plusDays(lagDays)
        moodByDay[moodDay]?.let { moodValue -> musicValue to moodValue }
    }.filter { it.first.isFinite() && it.second.isFinite() }

    /** Benjamini–Hochberg adjusted p-values. Caller must supply valid p-values from a suitable model. */
    fun benjaminiHochberg(pValues: List<Double>): List<Double> {
        require(pValues.all { it.isFinite() && it in 0.0..1.0 }) { "p-values must be finite and within [0, 1]" }
        if (pValues.isEmpty()) return emptyList()
        val sorted = pValues.withIndex().sortedBy { it.value }
        val adjustedSorted = DoubleArray(sorted.size)
        var runningMinimum = 1.0
        for (index in sorted.indices.reversed()) {
            val rank = index + 1
            val candidate = (sorted[index].value * sorted.size / rank).coerceAtMost(1.0)
            runningMinimum = minOf(runningMinimum, candidate)
            adjustedSorted[index] = runningMinimum
        }
        val result = DoubleArray(pValues.size)
        sorted.forEachIndexed { index, indexed -> result[indexed.index] = adjustedSorted[index] }
        return result.toList()
    }

    private fun ranks(values: List<Double>): List<Double> {
        val sorted = values.withIndex().sortedBy { it.value }
        val output = DoubleArray(values.size)
        var start = 0
        while (start < sorted.size) {
            var end = start + 1
            while (end < sorted.size && sorted[end].value == sorted[start].value) end++
            val averageRank = ((start + 1) + end) / 2.0
            for (index in start until end) output[sorted[index].index] = averageRank
            start = end
        }
        return output.toList()
    }

    private fun correlation(x: List<Double>, y: List<Double>): Double? {
        if (x.size != y.size || x.size < 2) return null
        val xMean = x.average()
        val yMean = y.average()
        val numerator = x.indices.sumOf { (x[it] - xMean) * (y[it] - yMean) }
        val xSquares = x.sumOf { (it - xMean) * (it - xMean) }
        val ySquares = y.sumOf { (it - yMean) * (it - yMean) }
        val denominator = kotlin.math.sqrt(xSquares * ySquares)
        if (denominator == 0.0 || !denominator.isFinite()) return null
        return (numerator / denominator).coerceIn(-1.0, 1.0)
    }
}
