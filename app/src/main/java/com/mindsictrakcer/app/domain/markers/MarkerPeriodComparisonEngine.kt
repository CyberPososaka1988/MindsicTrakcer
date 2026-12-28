package com.mindsictrakcer.app.domain.markers

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MarkerEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate
import java.time.LocalDateTime

data class MarkerMetricComparison(
    val label: String,
    val beforeAverage: Double?,
    val afterAverage: Double?,
    val difference: Double?,
    val beforeObservedDays: Int,
    val afterObservedDays: Int
)

data class MarkerMusicComparison(
    val beforeEvents: Int,
    val beforeEventDays: Int,
    val afterEvents: Int,
    val afterEventDays: Int
)

data class MarkerTimelineOverlay(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val dailyValues: Map<LocalDate, Double>,
    val markerDates: List<LocalDate>
)

data class MarkerPeriodComparison(
    val markerDate: LocalDate,
    val windowDays: Int,
    val beforeStart: LocalDate,
    val beforeEnd: LocalDate,
    val afterStart: LocalDate,
    val afterEnd: LocalDate,
    val mood: MarkerMetricComparison,
    val energy: MarkerMetricComparison,
    val stress: MarkerMetricComparison,
    val music: MarkerMusicComparison
)

/**
 * Descriptive, calendar-day comparison around a user marker.
 *
 * The marker's own calendar day is excluded because local marker times and imported
 * observations do not provide a reliable cross-source within-day ordering. Daily
 * mood means are equally weighted. Music counts include only explicitly dated
 * imported events; missing dates are never interpreted as zero activity.
 */
object MarkerPeriodComparisonEngine {
    const val MIN_WINDOW_DAYS = 1
    const val MAX_WINDOW_DAYS = 90

    fun analyze(
        marker: MarkerEntity,
        windowDays: Int,
        moodEntries: List<MoodEntryEntity>,
        musicEvents: List<ListeningEventEntity>
    ): MarkerPeriodComparison {
        require(windowDays in MIN_WINDOW_DAYS..MAX_WINDOW_DAYS) {
            "Длина окна должна быть от $MIN_WINDOW_DAYS до $MAX_WINDOW_DAYS дней."
        }
        val markerDate = LocalDateTime.parse(marker.occurredAtLocal).toLocalDate()
        val beforeStart = markerDate.minusDays(windowDays.toLong())
        val beforeEnd = markerDate.minusDays(1)
        val afterStart = markerDate.plusDays(1)
        val afterEnd = markerDate.plusDays(windowDays.toLong())

        fun moodMetric(
            label: String,
            selector: (MoodEntryEntity) -> Double?
        ): MarkerMetricComparison {
            val dailyMeans = moodEntries.mapNotNull { entry ->
                val day = parseDate(entry.occurredAtLocal) ?: return@mapNotNull null
                val value = selector(entry)?.takeIf(Double::isFinite) ?: return@mapNotNull null
                day to value
            }.groupBy({ it.first }, { it.second })
                .mapValues { (_, values) -> values.average() }

            val before = dailyMeans.filterKeys { it in beforeStart..beforeEnd }.values
            val after = dailyMeans.filterKeys { it in afterStart..afterEnd }.values
            val beforeAverage = before.averageOrNull()
            val afterAverage = after.averageOrNull()
            return MarkerMetricComparison(
                label = label,
                beforeAverage = beforeAverage,
                afterAverage = afterAverage,
                difference = if (beforeAverage != null && afterAverage != null) afterAverage - beforeAverage else null,
                beforeObservedDays = before.size,
                afterObservedDays = after.size
            )
        }

        val beforeMusic = musicEvents.mapNotNull { event ->
            parseDate(event.occurredDate)?.takeIf { it in beforeStart..beforeEnd }
        }
        val afterMusic = musicEvents.mapNotNull { event ->
            parseDate(event.occurredDate)?.takeIf { it in afterStart..afterEnd }
        }

        return MarkerPeriodComparison(
            markerDate = markerDate,
            windowDays = windowDays,
            beforeStart = beforeStart,
            beforeEnd = beforeEnd,
            afterStart = afterStart,
            afterEnd = afterEnd,
            mood = moodMetric("Настроение", MoodEntryEntity::mood),
            energy = moodMetric("Энергия", MoodEntryEntity::energy),
            stress = moodMetric("Стресс", MoodEntryEntity::stress),
            music = MarkerMusicComparison(
                beforeEvents = beforeMusic.size,
                beforeEventDays = beforeMusic.distinct().size,
                afterEvents = afterMusic.size,
                afterEventDays = afterMusic.distinct().size
            )
        )
    }

    /** Builds a daily metric series with user markers positioned on the same calendar axis. */
    fun buildTimelineOverlay(
        moodEntries: List<MoodEntryEntity>,
        markers: List<MarkerEntity>,
        selector: (MoodEntryEntity) -> Double?
    ): MarkerTimelineOverlay? {
        val dailyValues = moodEntries.mapNotNull { entry ->
            val date = parseDate(entry.occurredAtLocal) ?: return@mapNotNull null
            val value = selector(entry)?.takeIf(Double::isFinite) ?: return@mapNotNull null
            date to value
        }.groupBy({ it.first }, { it.second })
            .mapValues { (_, values) -> values.average() }
        val startDate = dailyValues.keys.minOrNull() ?: return null
        val endDate = dailyValues.keys.maxOrNull() ?: return null
        val markerDates = markers.mapNotNull { marker ->
            runCatching { LocalDateTime.parse(marker.occurredAtLocal).toLocalDate() }.getOrNull()
        }.filter { it in startDate..endDate }.distinct().sorted()
        return MarkerTimelineOverlay(startDate, endDate, dailyValues, markerDates)
    }

    private fun parseDate(value: String?): LocalDate? =
        value?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }

    private fun Collection<Double>.averageOrNull(): Double? =
        takeIf { it.isNotEmpty() }?.average()
}
