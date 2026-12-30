package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate

/**
 * Descriptive cross-domain associations between dated music-event counts and daily
 * mood metrics. A positive lag means the music date precedes the mood date.
 *
 * Only dates with at least one explicitly dated music event are paired. Dates without
 * imported music events are not imputed as zero because source-history completeness
 * is unknown. Results are conditional associations, not causal or inferential claims.
 */
data class CrossDomainAssociation(
    val metric: String,
    val lagDays: Int,
    val sampleSize: Int,
    val pearson: Double?,
    val spearman: Double?,
    val evidenceLevel: EvidenceLevel,
    val datedMusicDays: Int,
    val moodObservedDays: Int
)

data class CrossDomainAnalysis(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val datedMusicDays: Int,
    val datedMusicEventCount: Int,
    val associations: List<CrossDomainAssociation>
)

object CrossDomainInsightsEngine {
    const val DEFAULT_WINDOW_DAYS = 180
    const val MIN_LAG_DAYS = 0
    const val MAX_LAG_DAYS = 7
    val DEFAULT_LAGS_DAYS = listOf(0, 1, 2, 3)

    fun analyze(
        moodEntries: List<MoodEntryEntity>,
        musicEvents: List<ListeningEventEntity>,
        periodStart: LocalDate,
        periodEnd: LocalDate,
        lagDays: List<Int> = DEFAULT_LAGS_DAYS
    ): CrossDomainAnalysis {
        require(!periodEnd.isBefore(periodStart)) { "Конец периода не может быть раньше начала." }
        require(lagDays.all { it in MIN_LAG_DAYS..MAX_LAG_DAYS }) {
            "Задержка должна быть от $MIN_LAG_DAYS до $MAX_LAG_DAYS дней."
        }

        val dailyMusicCounts = musicEvents.mapNotNull { event ->
            val date = event.occurredDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return@mapNotNull null
            if (date !in periodStart..periodEnd) return@mapNotNull null
            date
        }.groupingBy { it }.eachCount().mapValues { it.value.toDouble() }

        fun dailyMetric(selector: (MoodEntryEntity) -> Double?): Map<LocalDate, Double> =
            moodEntries.mapNotNull { entry ->
                val date = runCatching { LocalDate.parse(entry.occurredAtLocal.take(10)) }.getOrNull()
                    ?: return@mapNotNull null
                if (date !in periodStart..periodEnd.plusDays(MAX_LAG_DAYS.toLong())) return@mapNotNull null
                val value = selector(entry)?.takeIf { it.isFinite() } ?: return@mapNotNull null
                date to value
            }.groupBy({ it.first }, { it.second })
                .mapValues { (_, values) -> values.average() }

        val metrics = listOf(
            "Настроение" to dailyMetric(MoodEntryEntity::mood),
            "Энергия" to dailyMetric(MoodEntryEntity::energy),
            "Стресс" to dailyMetric(MoodEntryEntity::stress)
        )
        val normalizedLags = lagDays.distinct().sorted()
        val associations = metrics.flatMap { (label, moodByDay) ->
            normalizedLags.map { lag ->
                val aligned = StatisticalAnalysis.alignDailyLag(
                    musicByDay = dailyMusicCounts,
                    moodByDay = moodByDay,
                    lagDays = lag.toLong()
                )
                val result = StatisticalAnalysis.assess(aligned)
                CrossDomainAssociation(
                    metric = label,
                    lagDays = lag,
                    sampleSize = result.sampleSize,
                    pearson = result.pearson,
                    spearman = result.spearman,
                    evidenceLevel = result.evidenceLevel,
                    datedMusicDays = dailyMusicCounts.size,
                    moodObservedDays = moodByDay.size
                )
            }
        }
        return CrossDomainAnalysis(
            periodStart = periodStart,
            periodEnd = periodEnd,
            datedMusicDays = dailyMusicCounts.size,
            datedMusicEventCount = musicEvents.count { event ->
                event.occurredDate?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
                    ?.let { it in periodStart..periodEnd } == true
            },
            associations = associations
        )
    }
}
