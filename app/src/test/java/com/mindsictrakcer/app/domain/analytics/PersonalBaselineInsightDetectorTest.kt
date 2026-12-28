package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.MoodEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PersonalBaselineInsightDetectorTest {
    private val asOf = LocalDate.parse("2026-03-31")

    @Test
    fun createsDescriptiveInsightOnlyForGuardedBaselineDeviation() {
        val entries = buildList {
            for (daysAgo in 7L..36L) {
                val value = (37L - daysAgo).toDouble()
                add(entry("base-$daysAgo", asOf.minusDays(daysAgo), value, null, null))
            }
            add(entry("recent-1", asOf.minusDays(1), 100.0, null, null))
            add(entry("recent-2", asOf.minusDays(3), 101.0, null, null))
            add(entry("recent-3", asOf.minusDays(6), 102.0, null, null))
        }

        val insights = PersonalBaselineInsightDetector.detect(entries, asOf, 1234L)

        assertEquals(1, insights.size)
        val insight = insights.single()
        assertEquals("personal-baseline:mood:2026-03-31:ABOVE_TYPICAL_RANGE", insight.id)
        assertEquals("2026-03-25", insight.periodStart)
        assertEquals("2026-03-31", insight.periodEnd)
        assertEquals(33, insight.sampleSize)
        assertEquals("DESCRIPTIVE", insight.confidence)
        assertEquals("NEW", insight.status)
        assertNull(insight.coefficient)
        assertNull(insight.pValue)
        assertEquals(1234L, insight.detectedAtEpochMs)
        assertFalse(insight.limitations.isNullOrBlank())
    }

    @Test
    fun doesNotCreateInsightForInsufficientOrConstantBaselineData() {
        val insufficient = (7L..19L).map { daysAgo ->
            entry("short-$daysAgo", asOf.minusDays(daysAgo), 5.0, null, null)
        } + listOf(
            entry("recent-1", asOf.minusDays(1), 9.0, null, null),
            entry("recent-2", asOf.minusDays(3), 9.0, null, null),
            entry("recent-3", asOf.minusDays(6), 9.0, null, null)
        )
        assertEquals(
            emptyList<Any>(),
            PersonalBaselineInsightDetector.detect(insufficient, asOf, 1L)
        )

        val constant = buildList {
            for (daysAgo in 7L..36L) add(entry("base-$daysAgo", asOf.minusDays(daysAgo), 5.0, null, null))
            add(entry("recent-1", asOf.minusDays(1), 9.0, null, null))
            add(entry("recent-2", asOf.minusDays(3), 9.0, null, null))
            add(entry("recent-3", asOf.minusDays(6), 9.0, null, null))
        }
        assertEquals(emptyList<Any>(), PersonalBaselineInsightDetector.detect(constant, asOf, 1L))
    }

    @Test
    fun createsBelowBaselineInsightForStressWhenRecentValuesAreLower() {
        val entries = buildList {
            for (daysAgo in 7L..36L) {
                val value = 10.0 + ((daysAgo - 7L) % 10L).toDouble()
                add(entry("base-$daysAgo", asOf.minusDays(daysAgo), null, null, value))
            }
            add(entry("recent-1", asOf.minusDays(1), null, null, 0.0))
            add(entry("recent-2", asOf.minusDays(3), null, null, 1.0))
            add(entry("recent-3", asOf.minusDays(6), null, null, 0.0))
        }

        val insight = PersonalBaselineInsightDetector.detect(entries, asOf, 1L).single()

        assertEquals("personal-baseline:stress:2026-03-31:BELOW_TYPICAL_RANGE", insight.id)
        assertTrueText(insight.title.contains("ниже"))
    }

    private fun entry(
        id: String,
        date: LocalDate,
        mood: Double?,
        energy: Double?,
        stress: Double?
    ) = MoodEntryEntity(
        id = id,
        sourceKey = id,
        occurredAtLocal = date.atTime(12, 0).toString(),
        timeZoneId = "Europe/Stockholm",
        mood = mood,
        energy = energy,
        stress = stress,
        sourceRowNumber = 1,
        sourceBatchId = "test",
        importedAtEpochMs = 0L
    )

    private fun assertTrueText(value: Boolean) {
        org.junit.Assert.assertTrue(value)
    }
}
