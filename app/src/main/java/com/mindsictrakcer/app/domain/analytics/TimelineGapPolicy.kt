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
