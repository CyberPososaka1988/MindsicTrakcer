package com.mindsictrakcer.app.domain.analytics

/** Day-level association only; the result is descriptive and does not imply causality. */
object MusicCorrelation {
    fun pearson(points: List<Pair<Double, Double>>): Pair<Double, Int>? {
        if (points.size < 3) return null
        if (points.any { !it.first.isFinite() || !it.second.isFinite() }) return null
        val xMean = points.map { it.first }.average()
        val yMean = points.map { it.second }.average()
        val numerator = points.sumOf { (x, y) -> (x - xMean) * (y - yMean) }
        val xSquares = points.sumOf { (x, _) -> (x - xMean) * (x - xMean) }
        val ySquares = points.sumOf { (_, y) -> (y - yMean) * (y - yMean) }
        val denominator = kotlin.math.sqrt(xSquares * ySquares)
        if (denominator == 0.0) return null
        return (numerator / denominator).coerceIn(-1.0, 1.0) to points.size
    }
}
