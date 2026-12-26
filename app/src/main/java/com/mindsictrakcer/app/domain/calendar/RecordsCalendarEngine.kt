package com.mindsictrakcer.app.domain.calendar

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MarkerEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate
import java.time.YearMonth

data class CalendarDaySummary(
    val date: LocalDate,
    val moodEntryCount: Int,
    val markerCount: Int,
    val musicEventCount: Int,
    val averageMood: Double?,
    val averageEnergy: Double?,
    val averageStress: Double?
) {
    val totalItems: Int get() = moodEntryCount + markerCount + musicEventCount
}

/** Aggregates only dates explicitly present in stored local records or source history. */
object RecordsCalendarEngine {
    fun buildMonth(
        month: YearMonth,
        moodEntries: List<MoodEntryEntity>,
        markers: List<MarkerEntity>,
        listeningEvents: List<ListeningEventEntity>
    ): List<CalendarDaySummary> {
        val moodByDay = moodEntries.mapNotNull { entry ->
            parseDate(entry.occurredAtLocal)?.takeIf { YearMonth.from(it) == month }?.let { it to entry }
        }.groupBy({ it.first }, { it.second })
        val markersByDay = markers.mapNotNull { marker ->
            parseDate(marker.occurredAtLocal)?.takeIf { YearMonth.from(it) == month }?.let { it to marker }
        }.groupBy({ it.first }, { it.second })
        val eventsByDay = listeningEvents.mapNotNull { event ->
            event.occurredDate?.let(::parseDate)?.takeIf { YearMonth.from(it) == month }?.let { it to event }
        }.groupBy({ it.first }, { it.second })

        return (1..month.lengthOfMonth()).map { dayOfMonth ->
            val date = month.atDay(dayOfMonth)
            val dayMoods = moodByDay[date].orEmpty()
            fun average(selector: (MoodEntryEntity) -> Double?): Double? =
                dayMoods.mapNotNull { selector(it)?.takeIf(Double::isFinite) }
                    .takeIf { it.isNotEmpty() }?.average()

            CalendarDaySummary(
                date = date,
                moodEntryCount = dayMoods.size,
                markerCount = markersByDay[date].orEmpty().size,
                musicEventCount = eventsByDay[date].orEmpty().size,
                averageMood = average { it.mood },
                averageEnergy = average { it.energy },
                averageStress = average { it.stress }
            )
        }
    }

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
}
