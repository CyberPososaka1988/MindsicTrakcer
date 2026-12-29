package com.mindsictrakcer.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineGapPolicyTest {
    @Test
    fun nullObservationSplitsTheSeriesIntoSeparateSegments() {
        assertEquals(
            listOf(
                listOf(0 to 1.0, 1 to 2.0),
                listOf(3 to 4.0, 4 to 5.0)
            ),
            TimelineGapPolicy.contiguousSegments(listOf(1.0, 2.0, null, 4.0, 5.0))
        )
    }

    @Test
    fun nonFiniteObservationAlsoBreaksTheSeries() {
        assertEquals(
            listOf(listOf(0 to 1.0), listOf(2 to 3.0)),
            TimelineGapPolicy.contiguousSegments(listOf(1.0, Double.NaN, 3.0))
        )
    }

    @Test
    fun isolatedPointsAreNotConnectedAcrossMissingValues() {
        assertEquals(
            listOf(listOf(0 to 1.0), listOf(2 to 2.0), listOf(4 to 3.0)),
            TimelineGapPolicy.contiguousSegments(listOf(1.0, null, 2.0, null, 3.0))
        )
    }
}
