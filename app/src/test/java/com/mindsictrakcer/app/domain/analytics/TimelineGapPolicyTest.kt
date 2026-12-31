package com.mindsictrakcer.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

class TimelineChartGeometryTest {
    @Test
    fun constantValuesAreCenteredAndSingleIndexUsesCanvasCenter() {
        assertEquals(0.5f, TimelineChartGeometry.valueYFraction(7.0, 7.0, 7.0), 0.0001f)
        assertEquals(0.5f, TimelineChartGeometry.indexXFraction(0, 1)!!, 0.0001f)

        val point = TimelineChartGeometry.indexSegments(listOf(7.0)).single().single()
        assertEquals(0.5f, point.xFraction, 0.0001f)
        assertEquals(0.5f, point.yFraction, 0.0001f)
    }

    @Test
    fun indexSeriesKeepsGapsAndEveryCoordinateWithinBounds() {
        val segments = TimelineChartGeometry.indexSegments(
            listOf(1.0, 2.0, null, Double.NaN, 5.0, 5.0)
        )

        assertEquals(2, segments.size)
        assertEquals(2, segments[0].size)
        assertEquals(2, segments[1].size)
        (segments.flatten()).forEach { point ->
            assertTrue(point.xFraction in 0f..1f)
            assertTrue(point.yFraction in 0f..1f)
        }
        assertEquals(1f, segments[0].first().yFraction, 0.0001f)
        assertEquals(0.75f, segments[0].last().yFraction, 0.0001f)
        assertEquals(0f, segments[1].first().yFraction, 0.0001f)
    }

    @Test
    fun dateSeriesSortsUnorderedInputAndPreservesCalendarGaps() {
        val start = java.time.LocalDate.parse("2026-12-01")
        val end = java.time.LocalDate.parse("2026-12-05")
        val segments = TimelineChartGeometry.dateSegments(
            listOf(
                java.time.LocalDate.parse("2026-12-05") to 5.0,
                java.time.LocalDate.parse("2026-12-01") to 1.0,
                java.time.LocalDate.parse("2026-12-04") to 4.0,
                java.time.LocalDate.parse("2026-12-02") to 2.0,
                java.time.LocalDate.parse("2026-12-03") to null
            ),
            start,
            end
        )

        assertEquals(2, segments.size)
        assertEquals(listOf(0f, 0.25f), segments[0].map { it.xFraction })
        assertEquals(listOf(0.75f, 1f), segments[1].map { it.xFraction })
        segments.flatten().forEach { point ->
            assertTrue(point.xFraction in 0f..1f)
            assertTrue(point.yFraction in 0f..1f)
        }
    }

    @Test
    fun oneDayDateRangeCentersThePointAndRejectsOutOfRangeDates() {
        val date = java.time.LocalDate.parse("2026-12-31")
        assertEquals(0.5f, TimelineChartGeometry.dateXFraction(date, date, date)!!, 0.0001f)
        assertEquals(null, TimelineChartGeometry.dateXFraction(date.minusDays(1), date, date))
        assertEquals(null, TimelineChartGeometry.dateXFraction(date, date, date.minusDays(1)))
        assertEquals(
            listOf(0.5f),
            TimelineChartGeometry.markerXFractions(listOf(date, date.minusDays(1)), date, date)
        )
    }

    @Test
    fun markerDatesAreSortedAndClippedToTimelineBounds() {
        val start = java.time.LocalDate.parse("2026-12-01")
        val end = java.time.LocalDate.parse("2026-12-05")
        assertEquals(
            listOf(0f, 0.5f, 1f),
            TimelineChartGeometry.markerXFractions(
                listOf(end, start.plusDays(2), start.minusDays(1), start),
                start,
                end
            )
        )
    }
}
