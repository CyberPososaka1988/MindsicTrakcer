package com.mindsictrakcer.app.domain.analytics

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.LocalDate

data class ArtistMoodMetric(
    val association: AssociationResult,
    val averageWhenRecorded: Double?,
    val averageWhenNotRecorded: Double?,
    val daysWhenRecorded: Int,
    val daysWhenNotRecorded: Int
)

data class ArtistMoodInsight(
    val artist: String,
    val eventCount: Int,
    val activeDays: Int,
    val matchedMoodDays: Int,
    val mood: ArtistMoodMetric,
    val energy: ArtistMoodMetric,
    val stress: ArtistMoodMetric
)

/** Exploratory day-level association. Missing artist records do not prove non-listening. */
object ArtistMoodAnalysisEngine {
    private data class DailyMood(val mood: Double?, val energy: Double?, val stress: Double?)

    fun analyze(events: List<ListeningEventEntity>, moodEntries: List<MoodEntryEntity>, limit: Int = 15): List<ArtistMoodInsight> {
        if (limit <= 0) return emptyList()
        val moodByDay = moodEntries.mapNotNull { entry ->
            val day = entry.occurredAtLocal.take(10).takeIf { runCatching { LocalDate.parse(it) }.isSuccess } ?: return@mapNotNull null
            day to entry
        }.groupBy({ it.first }, { it.second }).mapValues { (_, rows) ->
            DailyMood(
                mood = rows.mapNotNull { it.mood?.takeIf { it.isFinite() } }.averageOrNull(),
                energy = rows.mapNotNull { it.energy?.takeIf(Double::isFinite) }.averageOrNull(),
                stress = rows.mapNotNull { it.stress?.takeIf(Double::isFinite) }.averageOrNull()
            )
        }
        if (moodByDay.isEmpty()) return emptyList()
        // The card-level n is the union of days with at least one finite metric.
        // Each metric keeps its own sample size in its AssociationResult.
        val matchedMoodDays = moodByDay.values.count { it.mood != null || it.energy != null || it.stress != null }
        if (matchedMoodDays == 0) return emptyList()

        val counts = mutableMapOf<String, MutableMap<String, Int>>()
        events.forEach { event ->
            val day = event.occurredDate?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess } ?: return@forEach
            event.artist.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { artist ->
                val byDay = counts.getOrPut(artist) { mutableMapOf() }
                byDay[day] = (byDay[day] ?: 0) + 1
            }
        }
        return counts.map { (artist, byDay) ->
            val moodPoints = moodByDay.mapNotNull { (day, value) -> value.mood?.let { (if ((byDay[day] ?: 0) > 0) 1.0 else 0.0) to it } }
            val energyPoints = moodByDay.mapNotNull { (day, value) -> value.energy?.let { (if ((byDay[day] ?: 0) > 0) 1.0 else 0.0) to it } }
            val stressPoints = moodByDay.mapNotNull { (day, value) -> value.stress?.let { (if ((byDay[day] ?: 0) > 0) 1.0 else 0.0) to it } }
            ArtistMoodInsight(artist, byDay.values.sum(), byDay.size, matchedMoodDays, metric(moodPoints), metric(energyPoints), metric(stressPoints))
        }.sortedWith(compareByDescending<ArtistMoodInsight> { it.activeDays }.thenByDescending { it.eventCount }.thenBy { it.artist.lowercase() }).take(limit)
    }

    private fun metric(points: List<Pair<Double, Double>>) = ArtistMoodMetric(
        association = StatisticalAnalysis.assess(points),
        averageWhenRecorded = points.filter { it.first == 1.0 }.map { it.second }.averageOrNull(),
        averageWhenNotRecorded = points.filter { it.first == 0.0 }.map { it.second }.averageOrNull(),
        daysWhenRecorded = points.count { it.first == 1.0 },
        daysWhenNotRecorded = points.count { it.first == 0.0 }
    )

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()
}
