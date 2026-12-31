package com.mindsictrakcer.app.domain.music

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ln

data class MusicGenreShare(
    val name: String,
    val eventCount: Int,
    val share: Double
)

data class MusicDiversityProfile(
    val eventCount: Int,
    val activeDays: Int,
    val uniqueTracks: Int,
    val uniqueArtists: Int,
    val artistEventCount: Int,
    val artistCoverage: Double,
    val repeatEventCount: Int,
    val repeatEventShare: Double,
    val topFiveArtistShare: Double?,
    val normalizedArtistEvenness: Double?
)

data class MusicDiversityComparison(
    val currentEventCount: Int,
    val previousEventCount: Int,
    val currentActiveDays: Int,
    val previousActiveDays: Int,
    val evennessDelta: Double,
    val topFiveShareDelta: Double
)

data class MusicFingerprintAnalysis(
    val datedEventCount: Int,
    val genres: List<MusicGenreShare>,
    val unknownGenreEventCount: Int,
    val unknownGenreShare: Double,
    val diversity: MusicDiversityProfile,
    val comparison: MusicDiversityComparison?,
    val comparisonUnavailableReason: String?
)

/**
 * Descriptive profile of the source fields actually present in imported history.
 *
 * Genre shares use all dated events as the denominator, so missing genre metadata remains
 * visible instead of silently inflating the known-genre percentages. Artist evenness is
 * normalized Shannon entropy over artist credits; it is not a preference or quality score.
 */
object MusicFingerprintEngine {
    private data class Aggregate(
        val datedEvents: List<ListeningEventEntity>,
        val genres: Map<String, Pair<String, Int>>,
        val unknownGenreEvents: Int,
        val artistCounts: Map<String, Int>,
        val artistEventCount: Int,
        val uniqueTracks: Int,
        val activeDays: Int
    )

    fun analyze(
        currentEvents: List<ListeningEventEntity>,
        previousEvents: List<ListeningEventEntity> = emptyList(),
        compareWithPrevious: Boolean = false
    ): MusicFingerprintAnalysis {
        val current = aggregate(currentEvents)
        val currentDiversity = current.toDiversityProfile()
        val genreRows = current.genres.values
            .map { (name, count) ->
                MusicGenreShare(
                    name = name,
                    eventCount = count,
                    share = if (current.datedEvents.isEmpty()) 0.0
                    else count.toDouble() / current.datedEvents.size
                )
            }
            .sortedWith(compareByDescending<MusicGenreShare> { it.eventCount }.thenBy { it.name.lowercase(Locale.ROOT) })

        val previous = if (compareWithPrevious) aggregate(previousEvents) else null
        val comparison = previous?.let { buildComparison(current, it) }
        val unavailableReason = when {
            !compareWithPrevious -> null
            previous == null || previous.datedEvents.isEmpty() ->
                "В предыдущем окне нет датированных событий."
            current.datedEvents.isEmpty() ->
                "В текущем окне нет датированных событий."
            current.artistCounts.isEmpty() || previous.artistCounts.isEmpty() ->
                "Недостаточно записей с известными исполнителями в одном из окон."
            else -> null
        }

        return MusicFingerprintAnalysis(
            datedEventCount = current.datedEvents.size,
            genres = genreRows,
            unknownGenreEventCount = current.unknownGenreEvents,
            unknownGenreShare = if (current.datedEvents.isEmpty()) 0.0
                else current.unknownGenreEvents.toDouble() / current.datedEvents.size,
            diversity = currentDiversity,
            comparison = comparison,
            comparisonUnavailableReason = unavailableReason
        )
    }

    private fun aggregate(events: List<ListeningEventEntity>): Aggregate {
        val dated = events.filter { event ->
            event.occurredDate?.let { runCatching { LocalDate.parse(it) }.isSuccess } == true
        }
        val genreCounts = linkedMapOf<String, Pair<String, Int>>()
        var unknownGenres = 0
        val artistCounts = linkedMapOf<String, Int>()
        var artistEvents = 0

        dated.forEach { event ->
            val genre = event.genre?.trim().orEmpty()
            if (genre.isBlank()) {
                unknownGenres++
            } else {
                val key = genre.lowercase(Locale.ROOT)
                val existing = genreCounts[key]
                genreCounts[key] = if (existing == null) genre to 1
                else existing.first to (existing.second + 1)
            }

            val artists = event.artist.split(',')
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
            if (artists.isNotEmpty()) artistEvents++
            artists.forEach { artist ->
                artistCounts[artist] = (artistCounts[artist] ?: 0) + 1
            }
        }

        val uniqueTrackKeys = dated.map { event ->
            event.trackId?.takeIf { it.isNotBlank() }
                ?: if (event.trackTitle.isNotBlank() || event.artist.isNotBlank()) {
                    event.trackTitle.trim() + "|" + event.artist.trim()
                } else {
                    "unknown:" + event.id
                }
        }.toSet()

        val activeDays = dated.mapNotNull { event ->
            event.occurredDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        }.toSet().size

        return Aggregate(
            datedEvents = dated,
            genres = genreCounts,
            unknownGenreEvents = unknownGenres,
            artistCounts = artistCounts,
            artistEventCount = artistEvents,
            uniqueTracks = uniqueTrackKeys.size,
            activeDays = activeDays
        )
    }

    private fun Aggregate.toDiversityProfile(): MusicDiversityProfile {
        val eventCount = datedEvents.size
        val repeatEvents = (eventCount - uniqueTracks).coerceAtLeast(0)
        val artistCredits = artistCounts.values.sum()
        val topFiveShare = artistCredits.takeIf { it > 0 }?.let { total ->
            artistCounts.values.sortedDescending().take(5).sum().toDouble() / total
        }
        val evenness = when {
            artistCounts.isEmpty() -> null
            artistCounts.size == 1 -> 0.0
            else -> {
                val entropy = artistCounts.values.sumOf { count ->
                    val probability = count.toDouble() / artistCredits
                    -probability * ln(probability)
                }
                (entropy / ln(artistCounts.size.toDouble())).coerceIn(0.0, 1.0)
            }
        }
        return MusicDiversityProfile(
            eventCount = eventCount,
            activeDays = activeDays,
            uniqueTracks = uniqueTracks,
            uniqueArtists = artistCounts.size,
            artistEventCount = artistEventCount,
            artistCoverage = if (eventCount == 0) 0.0 else artistEventCount.toDouble() / eventCount,
            repeatEventCount = repeatEvents,
            repeatEventShare = if (eventCount == 0) 0.0 else repeatEvents.toDouble() / eventCount,
            topFiveArtistShare = topFiveShare,
            normalizedArtistEvenness = evenness
        )
    }

    private fun buildComparison(current: Aggregate, previous: Aggregate): MusicDiversityComparison? {
        val currentProfile = current.toDiversityProfile()
        val previousProfile = previous.toDiversityProfile()
        val currentEvenness = currentProfile.normalizedArtistEvenness ?: return null
        val previousEvenness = previousProfile.normalizedArtistEvenness ?: return null
        val currentTopFive = currentProfile.topFiveArtistShare ?: return null
        val previousTopFive = previousProfile.topFiveArtistShare ?: return null
        return MusicDiversityComparison(
            currentEventCount = current.datedEvents.size,
            previousEventCount = previous.datedEvents.size,
            currentActiveDays = current.activeDays,
            previousActiveDays = previous.activeDays,
            evennessDelta = currentEvenness - previousEvenness,
            topFiveShareDelta = currentTopFive - previousTopFive
        )
    }
}
