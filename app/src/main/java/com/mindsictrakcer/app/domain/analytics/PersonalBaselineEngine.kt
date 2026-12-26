package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate

enum class BaselineSignal {
    INSUFFICIENT_BASELINE_DATA,
    INSUFFICIENT_RECENT_DATA,
    NO_BASELINE_VARIABILITY,
    WITHIN_TYPICAL_RANGE,
    ABOVE_TYPICAL_RANGE,
    BELOW_TYPICAL_RANGE
}

data class MetricBaselineResult(
    val label: String,
    val baselineDays: Int,
    val recentDays: Int,
    val baselineMedian: Double?,
    val lowerQuartile: Double?,
    val upperQuartile: Double?,
    val recentAverage: Double?,
    val differenceFromMedian: Double?,
    val signal: BaselineSignal
)

data class PersonalBaselineSummary(
    val asOfDate: LocalDate,
    val baselineStart: LocalDate,
    val baselineEnd: LocalDate,
    val recentStart: LocalDate,
    val recentEnd: LocalDate,
    val mood: MetricBaselineResult,
    val energy: MetricBaselineResult,
    val stress: MetricBaselineResult
)

/**
 * Compares equal-weight daily averages over a 30-day reference period with the most
 * recent 7 calendar days. It is descriptive, not an inferential test. At least 14
 * reference days and 3 recent days are required for a directional comparison.
 */
object PersonalBaselineEngine {
    const val BASELINE_WINDOW_DAYS = 30L
    const val RECENT_WINDOW_DAYS = 7L
    const val MIN_BASELINE_DAYS = 14
    const val MIN_RECENT_DAYS = 3

    fun analyze(entries: List<MoodEntryEntity>, asOfDate: LocalDate): PersonalBaselineSummary {
        val recentEnd = asOfDate
        val recentStart = asOfDate.minusDays(RECENT_WINDOW_DAYS - 1)
        val baselineEnd = recentStart.minusDays(1)
        val baselineStart = baselineEnd.minusDays(BASELINE_WINDOW_DAYS - 1)

        fun values(selector: (MoodEntryEntity) -> Double?): Pair<Map<LocalDate, Double>, Map<LocalDate, Double>> {
            val daily = entries.mapNotNull { entry ->
                val date = runCatching { LocalDate.parse(entry.occurredAtLocal.take(10)) }.getOrNull()
                    ?: return@mapNotNull null
                val value = selector(entry)?.takeIf { it.isFinite() } ?: return@mapNotNull null
                date to value
            }.groupBy({ it.first }, { it.second })
                .mapValues { (_, dayValues) -> dayValues.average() }

            val baseline = daily.filterKeys { !it.isBefore(baselineStart) && !it.isAfter(baselineEnd) }
            val recent = daily.filterKeys { !it.isBefore(recentStart) && !it.isAfter(recentEnd) }
            return baseline to recent
        }

        fun summarize(label: String, selector: (MoodEntryEntity) -> Double?): MetricBaselineResult {
            val (baselineByDay, recentByDay) = values(selector)
            val baseline = baselineByDay.values.sorted()
            val recent = recentByDay.values
            val median = baseline.medianOrNull()
            val q1 = baseline.quantileOrNull(0.25)
            val q3 = baseline.quantileOrNull(0.75)
            val recentAverage = recent.takeIf { it.isNotEmpty() }?.average()
            val difference = if (median != null && recentAverage != null) recentAverage - median else null
            val signal = when {
                baseline.size < MIN_BASELINE_DAYS -> BaselineSignal.INSUFFICIENT_BASELINE_DATA
                recent.size < MIN_RECENT_DAYS -> BaselineSignal.INSUFFICIENT_RECENT_DATA
                q1 == null || q3 == null || q3 <= q1 -> BaselineSignal.NO_BASELINE_VARIABILITY
                recentAverage == null -> BaselineSignal.INSUFFICIENT_RECENT_DATA
                recentAverage > q3 + 1.5 * (q3 - q1) -> BaselineSignal.ABOVE_TYPICAL_RANGE
                recentAverage < q1 - 1.5 * (q3 - q1) -> BaselineSignal.BELOW_TYPICAL_RANGE
                else -> BaselineSignal.WITHIN_TYPICAL_RANGE
            }
            return MetricBaselineResult(
                label = label,
                baselineDays = baseline.size,
                recentDays = recent.size,
                baselineMedian = median,
                lowerQuartile = q1,
                upperQuartile = q3,
                recentAverage = recentAverage,
                differenceFromMedian = difference,
                signal = signal
            )
        }

        return PersonalBaselineSummary(
            asOfDate = asOfDate,
            baselineStart = baselineStart,
            baselineEnd = baselineEnd,
            recentStart = recentStart,
            recentEnd = recentEnd,
            mood = summarize("Настроение", MoodEntryEntity::mood),
            energy = summarize("Энергия", MoodEntryEntity::energy),
            stress = summarize("Стресс", MoodEntryEntity::stress)
        )
    }

    private fun List<Double>.medianOrNull(): Double? = when {
        isEmpty() -> null
        size % 2 == 1 -> this[size / 2]
        else -> (this[size / 2 - 1] + this[size / 2]) / 2.0
    }

    private fun List<Double>.quantileOrNull(probability: Double): Double? {
        if (isEmpty()) return null
        val position = (size - 1) * probability
        val lower = position.toInt()
        val upper = (lower + 1).coerceAtMost(size - 1)
        val fraction = position - lower
        return this[lower] + (this[upper] - this[lower]) * fraction
    }
}
