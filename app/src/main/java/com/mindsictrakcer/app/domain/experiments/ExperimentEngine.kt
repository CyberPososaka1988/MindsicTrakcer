package com.mindsictrakcer.app.domain.experiments

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import com.mindsictrakcer.app.domain.analytics.EvidenceLevel
import com.mindsictrakcer.app.domain.analytics.StatisticalAnalysis
import java.time.LocalDate

enum class ExperimentPredictor {
    LISTENING_EVENTS,
    UNIQUE_TRACKS,
    UNIQUE_ARTISTS,
    UNIQUE_ALBUMS,
    UNIQUE_GENRES
}

enum class ExperimentOutcome {
    MOOD,
    ENERGY,
    STRESS
}

enum class ExperimentResultStatus {
    INSUFFICIENT_DATA,
    NO_VARIABILITY,
    CRITERION_MET,
    CRITERION_NOT_MET
}

data class ExperimentDefinition(
    val title: String,
    val hypothesis: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val predictor: ExperimentPredictor,
    val outcome: ExperimentOutcome,
    /** Positive lag: music precedes the outcome by complete calendar days. */
    val lagDays: Int,
    val minimumSampleDays: Int = 8,
    val minimumAbsoluteSpearman: Double = 0.30
)

data class ExperimentResult(
    val status: ExperimentResultStatus,
    val sampleSize: Int,
    val pearson: Double?,
    val spearman: Double?,
    val evidenceLevel: EvidenceLevel,
    val explanation: String
)

data class ExperimentSnapshot(
    val definition: ExperimentDefinition,
    val result: ExperimentResult?
)

object ExperimentEngine {
    const val MIN_SAMPLE_DAYS = 8
    const val MAX_SAMPLE_DAYS = 365
    const val MAX_LAG_DAYS = 30
    const val MIN_HYPOTHESIS_LENGTH = 8
    const val MAX_HYPOTHESIS_LENGTH = 500

    fun validate(definition: ExperimentDefinition): String? {
        if (definition.title.isBlank()) return "У эксперимента должно быть название."
        if (definition.title.trim().length > 64) return "Название не должно превышать 64 символа."
        if (definition.hypothesis.trim().length !in MIN_HYPOTHESIS_LENGTH..MAX_HYPOTHESIS_LENGTH) {
            return "Гипотеза должна содержать от $MIN_HYPOTHESIS_LENGTH до $MAX_HYPOTHESIS_LENGTH символов."
        }
        if (definition.endDate.isBefore(definition.startDate)) return "Конец периода не может быть раньше начала."
        if (definition.lagDays !in -MAX_LAG_DAYS..MAX_LAG_DAYS) return "Лаг должен быть в диапазоне от -$MAX_LAG_DAYS до $MAX_LAG_DAYS дней."
        if (definition.minimumSampleDays !in MIN_SAMPLE_DAYS..MAX_SAMPLE_DAYS) {
            return "Минимальная выборка должна быть от $MIN_SAMPLE_DAYS до $MAX_SAMPLE_DAYS дней."
        }
        if (!definition.minimumAbsoluteSpearman.isFinite() || definition.minimumAbsoluteSpearman !in 0.0..1.0) {
            return "Порог абсолютного Spearman должен быть в диапазоне от 0 до 1."
        }
        return null
    }

    fun run(
        definition: ExperimentDefinition,
        events: List<ListeningEventEntity>,
        moods: List<MoodEntryEntity>
    ): ExperimentResult {
        validate(definition)?.let { throw IllegalArgumentException(it) }

        val musicByDay = events.mapNotNull { event ->
            val day = parseDate(event.occurredDate) ?: return@mapNotNull null
            day to event
        }.groupBy({ it.first }, { it.second })

        val musicSeries = linkedMapOf<LocalDate, Double>()
        musicByDay.forEach { (day, rows) ->
            if (day.isBefore(definition.startDate.minusDays(definition.lagDays.toLong())) ||
                day.isAfter(definition.endDate.minusDays(definition.lagDays.toLong()))
            ) return@forEach
            val value = when (definition.predictor) {
                ExperimentPredictor.LISTENING_EVENTS -> rows.size.toDouble()
                ExperimentPredictor.UNIQUE_TRACKS -> rows.map {
                    it.trackId?.takeIf(String::isNotBlank) ?: "${it.trackTitle}|${it.artist}"
                }.distinct().size.toDouble()
                ExperimentPredictor.UNIQUE_ARTISTS -> {
                    val coverage = rows.count { row -> row.artist.split(',').any { it.isNotBlank() } }.toDouble() / rows.size
                    if (coverage < 0.60) null
                    else rows.flatMap { it.artist.split(',').map(String::trim).filter(String::isNotBlank) }.distinct().size.toDouble()
                }
                ExperimentPredictor.UNIQUE_ALBUMS -> {
                    val albums = rows.mapNotNull { row ->
                        val title = row.album?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                        "$title|${row.artist.trim()}"
                    }
                    if (albums.size.toDouble() / rows.size < 0.60) null
                    else albums.distinctBy { it.lowercase() }.size.toDouble()
                }
                ExperimentPredictor.UNIQUE_GENRES -> {
                    val genres = rows.mapNotNull { it.genre?.trim()?.takeIf(String::isNotBlank) }
                    if (genres.size.toDouble() / rows.size < 0.60) null
                    else genres.distinctBy { it.lowercase() }.size.toDouble()
                }
            }
            if (value != null) musicSeries[day] = value
        }

        val moodRows = moods.mapNotNull { entry ->
            val day = parseDate(entry.occurredAtLocal) ?: return@mapNotNull null
            if (day.isBefore(definition.startDate) || day.isAfter(definition.endDate)) return@mapNotNull null
            val value = when (definition.outcome) {
                ExperimentOutcome.MOOD -> entry.mood
                ExperimentOutcome.ENERGY -> entry.energy
                ExperimentOutcome.STRESS -> entry.stress
            }?.takeIf(Double::isFinite) ?: return@mapNotNull null
            day to value
        }.groupBy({ it.first }, { it.second })
            .mapValues { (_, values) -> values.average() }

        val points = StatisticalAnalysis.alignDailyLag(
            musicByDay = musicSeries,
            moodByDay = moodRows,
            lagDays = definition.lagDays.toLong()
        )
        val statistics = StatisticalAnalysis.assess(points)
        val status = when {
            points.size < definition.minimumSampleDays -> ExperimentResultStatus.INSUFFICIENT_DATA
            statistics.spearman == null -> ExperimentResultStatus.NO_VARIABILITY
            kotlin.math.abs(statistics.spearman) >= definition.minimumAbsoluteSpearman ->
                ExperimentResultStatus.CRITERION_MET
            else -> ExperimentResultStatus.CRITERION_NOT_MET
        }
        val explanation = when (status) {
            ExperimentResultStatus.INSUFFICIENT_DATA ->
                "Недостаточно сопоставленных календарных дней: получено ${points.size}, требуется ${definition.minimumSampleDays}. Результат не классифицируется."
            ExperimentResultStatus.NO_VARIABILITY ->
                "В одном из рядов нет вариации; коэффициент Spearman не определён. Результат не классифицируется."
            ExperimentResultStatus.CRITERION_MET ->
                "Критерий выполнен: абсолютный Spearman достиг заданного порога. Это описательная ассоциация, не доказательство причинности или статистической значимости."
            ExperimentResultStatus.CRITERION_NOT_MET ->
                "Заданный порог абсолютного Spearman не достигнут. Это не доказывает отсутствие связи."
        }
        val enoughForUserCriterion = points.size >= definition.minimumSampleDays
        return ExperimentResult(
            status = status,
            sampleSize = points.size,
            pearson = statistics.pearson.takeIf { enoughForUserCriterion },
            spearman = statistics.spearman.takeIf { enoughForUserCriterion },
            evidenceLevel = statistics.evidenceLevel,
            explanation = explanation
        )
    }

    private fun parseDate(value: String?): LocalDate? =
        value?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
}
