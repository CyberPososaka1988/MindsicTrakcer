package com.mindsictrakcer.app.domain.analytics

/** Splits chart series at missing/non-finite observations so lines never bridge gaps. */
internal object TimelineGapPolicy {
    fun contiguousSegments(values: List<Double?>): List<List<Pair<Int, Double>>> {
        val segments = mutableListOf<MutableList<Pair<Int, Double>>>()
        values.forEachIndexed { index, value ->
            val finite = value?.takeIf(Double::isFinite) ?: return@forEachIndexed
            if (segments.isEmpty() || segments.last().last().first != index - 1) {
                segments.add(mutableListOf())
            }
            segments.last() += index to finite
        }
        return segments.map { it.toList() }
    }
}

/** Normalized chart coordinates shared by analytics timelines and sparklines. */
internal data class TimelineChartPoint(
    val xFraction: Float,
    val yFraction: Float,
    val value: Double
)

/**
 * Pure geometry for sparse time series. Fractions are finite and bounded to [0, 1];
 * Compose converts them to pixels using the actual canvas dimensions.
 */
internal object TimelineChartGeometry {
    fun valueYFraction(value: Double, minimum: Double, maximum: Double): Float {
        if (!value.isFinite() || !minimum.isFinite() || !maximum.isFinite() || maximum <= minimum) {
            return 0.5f
        }
        val normalized = ((value - minimum) / (maximum - minimum)).coerceIn(0.0, 1.0)
        return (1.0 - normalized).toFloat().coerceIn(0f, 1f)
    }

    fun indexXFraction(index: Int, count: Int): Float? {
        if (count <= 0 || index !in 0 until count) return null
        if (count == 1) return 0.5f
        return (index.toFloat() / (count - 1).toFloat()).coerceIn(0f, 1f)
    }

    fun dateXFraction(date: java.time.LocalDate, start: java.time.LocalDate, end: java.time.LocalDate): Float? {
        if (end.isBefore(start) || date.isBefore(start) || date.isAfter(end)) return null
        val span = java.time.temporal.ChronoUnit.DAYS.between(start, end)
        if (span == 0L) return 0.5f
        val offset = java.time.temporal.ChronoUnit.DAYS.between(start, date)
        return (offset.toDouble() / span.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    fun indexSegments(values: List<Double?>): List<List<TimelineChartPoint>> {
        val finiteValues = values.mapNotNull { it?.takeIf(Double::isFinite) }
        if (finiteValues.isEmpty()) return emptyList()
        val minimum = finiteValues.minOrNull()!!
        val maximum = finiteValues.maxOrNull()!!
        return TimelineGapPolicy.contiguousSegments(values).map { segment ->
            segment.mapNotNull { (index, value) ->
                indexXFraction(index, values.size)?.let { x ->
                    TimelineChartPoint(x, valueYFraction(value, minimum, maximum), value)
                }
            }
        }
    }

    fun dateSegments(
        values: List<Pair<java.time.LocalDate, Double?>>,
        start: java.time.LocalDate,
        end: java.time.LocalDate
    ): List<List<TimelineChartPoint>> {
        if (end.isBefore(start)) return emptyList()
        val finiteValues = values.mapNotNull { (date, value) ->
            value?.takeIf(Double::isFinite)?.let { date to it }
        }.filter { (date, _) -> !date.isBefore(start) && !date.isAfter(end) }
            .sortedBy { it.first }
        if (finiteValues.isEmpty()) return emptyList()

        val minimum = finiteValues.minOf { it.second }
        val maximum = finiteValues.maxOf { it.second }
        val segments = mutableListOf<MutableList<TimelineChartPoint>>()
        var previousDate: java.time.LocalDate? = null
        finiteValues.forEach { (date, value) ->
            val x = dateXFraction(date, start, end) ?: return@forEach
            if (previousDate?.plusDays(1) != date) segments.add(mutableListOf())
            segments.last().add(TimelineChartPoint(x, valueYFraction(value, minimum, maximum), value))
            previousDate = date
        }
        return segments.map { it.toList() }
    }

    fun markerXFractions(
        dates: Iterable<java.time.LocalDate>,
        start: java.time.LocalDate,
        end: java.time.LocalDate
    ): List<Float> = dates.mapNotNull { dateXFraction(it, start, end) }.sorted()
}
