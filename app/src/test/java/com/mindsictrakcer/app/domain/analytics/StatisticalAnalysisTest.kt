package com.mindsictrakcer.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class StatisticalAnalysisTest {
    @Test
    fun suppressesQuantitativeResultsBelowEightObservations() {
        val result = StatisticalAnalysis.assess((1..7).map { it.toDouble() to (it * 2.0) })
        assertEquals(EvidenceLevel.INSUFFICIENT, result.evidenceLevel)
        assertNull(result.pearson)
        assertNull(result.spearman)
    }

    @Test
    fun threeToSevenObservationsRemainInsufficient() {
        val result = StatisticalAnalysis.assess((1..3).map { it.toDouble() to (it * 3.0) })
        assertEquals(EvidenceLevel.INSUFFICIENT, result.evidenceLevel)
        assertNull(result.pearson)
        assertNull(result.spearman)
    }

    @Test
    fun eightToNineteenIsPreliminaryAndProvidesBothCorrelations() {
        val result = StatisticalAnalysis.assess((1..8).map { it.toDouble() to (it * 3.0) })
        assertEquals(EvidenceLevel.PRELIMINARY, result.evidenceLevel)
        assertEquals(1.0, result.pearson!!, 1e-9)
        assertEquals(1.0, result.spearman!!, 1e-9)
    }

    @Test
    fun evidenceLevelsAdvanceAtTwentyAndThirtyMatchedDays() {
        val nineteen = StatisticalAnalysis.assess((1..19).map { it.toDouble() to (it * 2.0) })
        val twenty = StatisticalAnalysis.assess((1..20).map { it.toDouble() to (it * 2.0) })
        val twentyNine = StatisticalAnalysis.assess((1..29).map { it.toDouble() to (it * 2.0) })
        val thirty = StatisticalAnalysis.assess((1..30).map { it.toDouble() to (it * 2.0) })

        assertEquals(EvidenceLevel.PRELIMINARY, nineteen.evidenceLevel)
        assertEquals(EvidenceLevel.EXPLORATORY, twenty.evidenceLevel)
        assertEquals(EvidenceLevel.EXPLORATORY, twentyNine.evidenceLevel)
        assertEquals(EvidenceLevel.STABILITY_REVIEW, thirty.evidenceLevel)
    }

    @Test
    fun tiedRanksUseAverageRank() {
        val result = StatisticalAnalysis.assess(listOf(
            1.0 to 1.0, 1.0 to 2.0, 2.0 to 3.0, 3.0 to 4.0,
            4.0 to 5.0, 5.0 to 6.0, 6.0 to 7.0, 7.0 to 8.0
        ))
        assertEquals(0.9940297973880048, result.spearman!!, 1e-9)
    }

    @Test
    fun alignsOnlyObservedDatesAndUsesExplicitDayLag() {
        val first = LocalDate.parse("2026-01-01")
        val music = mapOf(first to 10.0, first.plusDays(1) to 20.0)
        val mood = mapOf(first to 1.0, first.plusDays(1) to 2.0, first.plusDays(2) to 3.0)
        assertEquals(listOf(10.0 to 2.0, 20.0 to 3.0), StatisticalAnalysis.alignDailyLag(music, mood, 1))
        assertEquals(listOf(10.0 to 1.0, 20.0 to 2.0), StatisticalAnalysis.alignDailyLag(music, mood, 0))
    }

    @Test
    fun benjaminiHochbergPreservesOriginalOrderAndMonotonicity() {
        val adjusted = StatisticalAnalysis.benjaminiHochberg(listOf(0.01, 0.04, 0.03, 0.002))
        assertEquals(listOf(0.02, 0.04, 0.04, 0.008), adjusted.map { kotlin.math.round(it * 1000) / 1000 },)
    }

    @Test
    fun rejectsInvalidPValues() {
        assertThrows(IllegalArgumentException::class.java) {
            StatisticalAnalysis.benjaminiHochberg(listOf(0.1, 1.2))
        }
    }
}
