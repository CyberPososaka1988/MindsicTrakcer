package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.InsightEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate

/**
 * Produces deterministic, descriptive observations only when the guarded personal
 * baseline engine reports a value outside its historical Tukey fences.
 * No p-value or causal interpretation is generated.
 */
object PersonalBaselineInsightDetector {
    fun detect(
        entries: List<MoodEntryEntity>,
        asOfDate: LocalDate,
        detectedAtEpochMs: Long
    ): List<InsightEntity> {
        val summary = PersonalBaselineEngine.analyze(entries, asOfDate)
        return listOf(
            insight("mood", summary.mood, summary.baselineStart, summary.baselineEnd, summary.recentStart, summary.recentEnd, detectedAtEpochMs),
            insight("energy", summary.energy, summary.baselineStart, summary.baselineEnd, summary.recentStart, summary.recentEnd, detectedAtEpochMs),
            insight("stress", summary.stress, summary.baselineStart, summary.baselineEnd, summary.recentStart, summary.recentEnd, detectedAtEpochMs)
        ).filterNotNull()
    }

    private fun insight(
        key: String,
        metric: MetricBaselineResult,
        baselineStart: LocalDate,
        baselineEnd: LocalDate,
        recentStart: LocalDate,
        recentEnd: LocalDate,
        detectedAtEpochMs: Long
    ): InsightEntity? {
        val direction = when (metric.signal) {
            BaselineSignal.ABOVE_TYPICAL_RANGE -> "выше"
            BaselineSignal.BELOW_TYPICAL_RANGE -> "ниже"
            else -> return null
        }
        val median = metric.baselineMedian ?: return null
        val recent = metric.recentAverage ?: return null
        val q1 = metric.lowerQuartile ?: return null
        val q3 = metric.upperQuartile ?: return null
        val title = "${metric.label}: значение ${direction} личного типичного диапазона"
        val description = buildString {
            append("Среднее за ${recentStart} — ${recentEnd}: ${format(recent)}. ")
            append("Медиана личной базы за ${baselineStart} — ${baselineEnd}: ${format(median)} ")
            append("(межквартильный диапазон ${format(q1)}–${format(q3)}). ")
            append("В базе ${metric.baselineDays} наблюдаемых дней, в текущем окне — ${metric.recentDays}.")
        }
        return InsightEntity(
            id = "personal-baseline:$key:$recentEnd:${metric.signal.name}",
            title = title,
            description = description,
            periodStart = recentStart.toString(),
            periodEnd = recentEnd.toString(),
            sampleSize = metric.baselineDays + metric.recentDays,
            coefficient = null,
            pValue = null,
            confidence = "DESCRIPTIVE",
            status = "NEW",
            detectedAtEpochMs = detectedAtEpochMs,
            limitations = "Описательное сравнение с личной историей по квартильным границам. Не является клинической нормой, p-value или доказательством причинности; результат чувствителен к пропускам и малым выборкам."
        )
    }

    private fun format(value: Double): String =
        String.format(java.util.Locale.ROOT, "%.2f", value)
}
