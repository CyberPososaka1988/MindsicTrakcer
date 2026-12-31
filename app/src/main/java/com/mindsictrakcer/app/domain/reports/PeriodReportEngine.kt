package com.mindsictrakcer.app.domain.reports

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DailyReportRow(
    val date: LocalDate,
    val historyEvents: Int,
    val averageMood: Double?,
    val averageEnergy: Double?,
    val averageStress: Double?
)

data class PeriodReport(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val calendarDays: Long,
    val historyEvents: Int,
    val uniqueTracks: Int,
    val uniqueArtists: Int,
    val topArtists: List<Pair<String, Int>>,
    val topTracks: List<Pair<String, Int>>,
    val dailyRows: List<DailyReportRow>
)

/** Builds a reproducible report from persisted source rows. Counts are history events, not completed plays. */
object PeriodReportEngine {
    fun build(
        startDate: LocalDate,
        endDate: LocalDate,
        events: List<ListeningEventEntity>,
        moods: List<MoodEntryEntity>
    ): PeriodReport {
        require(!endDate.isBefore(startDate)) { "End date must not precede start date." }
        val periodEvents = events.filter { event ->
            event.occurredDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?.let { !it.isBefore(startDate) && !it.isAfter(endDate) } == true
        }
        val periodMoods = moods.mapNotNull { entry ->
            val day = runCatching { LocalDate.parse(entry.occurredAtLocal.take(10)) }.getOrNull()
            if (day != null && !day.isBefore(startDate) && !day.isAfter(endDate)) day to entry else null
        }
        val artistCounts = periodEvents.flatMap { event ->
            event.artist.split(',').map(String::trim).filter(String::isNotBlank).distinct()
        }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() })
            .take(5).map { it.key to it.value }
        val trackCounts = periodEvents.groupingBy { event ->
            if (event.trackId != null) "id:" + event.trackId else "title:" + event.trackTitle + "|" + event.artist
        }.eachCount()
        val displayTracks = periodEvents.groupBy { event ->
            if (event.trackId != null) "id:" + event.trackId else "title:" + event.trackTitle + "|" + event.artist
        }.mapValues { (_, rows) -> rows.first().trackTitle }
        val topTracks = trackCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { displayTracks[it.key].orEmpty().lowercase() })
            .take(5).map { displayTracks[it.key].orEmpty() to it.value }
        val moodByDay = periodMoods.groupBy({ it.first }, { it.second })
        val eventByDay = periodEvents.mapNotNull { event ->
            event.occurredDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { it to event }
        }.groupBy({ it.first }, { it.second })
        val rows = generateSequence(startDate) { current ->
            if (current.isBefore(endDate)) current.plusDays(1) else null
        }.map { day ->
            val dayMoods = moodByDay[day].orEmpty()
            fun average(selector: (MoodEntryEntity) -> Double?): Double? =
                dayMoods.mapNotNull(selector).takeIf { it.isNotEmpty() }?.average()
            DailyReportRow(
                date = day,
                historyEvents = eventByDay[day].orEmpty().size,
                averageMood = average { it.mood },
                averageEnergy = average { it.energy },
                averageStress = average { it.stress }
            )
        }.toList()
        return PeriodReport(
            startDate = startDate,
            endDate = endDate,
            calendarDays = ChronoUnit.DAYS.between(startDate, endDate) + 1L,
            historyEvents = periodEvents.size,
            uniqueTracks = trackCounts.size,
            uniqueArtists = periodEvents.flatMap { it.artist.split(',').map(String::trim) }
                .filter(String::isNotBlank).distinct().size,
            topArtists = artistCounts,
            topTracks = topTracks,
            dailyRows = rows
        )
    }
}
