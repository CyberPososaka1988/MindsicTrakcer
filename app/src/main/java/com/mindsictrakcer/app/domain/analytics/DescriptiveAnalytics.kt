package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate

 data class MetricSummary(
    val label: String,
    val count: Int,
    val average: Double?,
    val median: Double?,
    val minimum: Double?,
    val maximum: Double?,
    val latest: Double?,
    val changeFromPreviousSeven: Double?
)

data class EmotionalSummary(
    val mood: MetricSummary,
    val energy: MetricSummary,
    val stress: MetricSummary,
    val totalEntries: Int
)

object DescriptiveAnalytics {
    const val MINIMUM_ANALYSIS_DAYS = 3

    /** Counts distinct calendar days containing at least one finite emotional observation. */
    fun observedDayCount(entries: List<MoodEntryEntity>): Int = entries.asSequence()
        .filter { entry -> listOfNotNull(entry.mood, entry.energy, entry.stress).any { it.isFinite() } }
        .mapNotNull { entry -> runCatching { LocalDate.parse(entry.occurredAtLocal.take(10)) }.getOrNull() }
        .distinct()
        .count()

    fun summarize(entries: List<MoodEntryEntity>): EmotionalSummary = EmotionalSummary(
        mood = summarizeMetric("Настроение", entries.map { it.mood }),
        energy = summarizeMetric("Энергия", entries.map { it.energy }),
        stress = summarizeMetric("Стресс", entries.map { it.stress }),
        totalEntries = entries.size
    )

    private fun summarizeMetric(label: String, all: List<Double?>): MetricSummary {
        // Imported or restored data may contain NaN/Infinity; they are not observations.
        val valid = all.filterNotNull().filter(Double::isFinite)
        val ordered = valid.sorted()
        val recent = all.take(7).filterNotNull().filter(Double::isFinite)
        val previous = all.drop(7).take(7).filterNotNull().filter(Double::isFinite)
        val recentAverage = recent.averageOrNull()
        val previousAverage = previous.averageOrNull()
        return MetricSummary(
            label = label,
            count = valid.size,
            average = valid.averageOrNull(),
            median = ordered.medianOrNull(),
            minimum = ordered.minOrNull(),
            maximum = ordered.maxOrNull(),
            latest = all.firstOrNull { it != null && it.isFinite() },
            changeFromPreviousSeven = if (recentAverage != null && previousAverage != null) recentAverage - previousAverage else null
        )
    }

    private fun List<Double>.averageOrNull(): Double? = takeIf { it.isNotEmpty() }?.average()

    private fun List<Double>.medianOrNull(): Double? {
        if (isEmpty()) return null
        val middle = size / 2
        return if (size % 2 == 0) (this[middle - 1] + this[middle]) / 2.0 else this[middle]
    }
}
