package com.mindsictrakcer.app.domain.music

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ln
import kotlin.math.sqrt

enum class MusicEraReadiness {
    NO_DATED_HISTORY,
    INSUFFICIENT_HISTORY,
    PROFILE_AVAILABLE,
    PROFILE_CHANGES_DETECTED
}

enum class MusicEraTransitionStatus {
    CONFIRMED,
    PROVISIONAL
}

data class MonthlyMusicProfile(
    val month: YearMonth,
    val eventCount: Int,
    val activeDays: Int,
    val uniqueTracks: Int,
    val uniqueArtists: Int,
    val knownArtistEvents: Int,
    val artistCoverage: Double?,
    val dominantArtist: String?,
    val dominantArtistShare: Double?,
    val artistEntropyBits: Double?,
    val topArtists: List<Pair<String, Int>>,
    val eligibleForComparison: Boolean,
    internal val artistCounts: Map<String, Int>
)

data class MusicEraTransition(
    val previousMonth: YearMonth,
    val currentMonth: YearMonth,
    val profileDistance: Double,
    val status: MusicEraTransitionStatus,
    val previousWindowEvents: Int,
    val currentWindowEvents: Int,
    val explanation: String
)

data class MusicEraSegment(
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val monthCount: Int,
    val eventCount: Int,
    val activeDays: Int,
    val uniqueTracks: Int,
    val uniqueArtists: Int,
    val artistCoverage: Double?,
    val dominantArtist: String?,
    val dominantArtistShare: Double?,
    val artistEntropyBits: Double?,
    val topArtists: List<Pair<String, Int>>,
    val sufficientEvidence: Boolean,
    val label: String
)

data class MusicEraAnalysis(
    val readiness: MusicEraReadiness,
    val monthlyProfiles: List<MonthlyMusicProfile>,
    val eras: List<MusicEraSegment>,
    val transitions: List<MusicEraTransition>,
    val limitations: List<String>
)

/**
 * Finds persistent changes in the distribution of artists across adjacent calendar months.
 *
 * The source history is day-based and unofficial. The engine counts stored history events;
 * it never estimates played duration, genre, within-day order or completed plays.
 *
 * A boundary is confirmed only when two eligible months before and after the boundary
 * show a profile shift and the two months after the boundary are themselves similar.
 */
object MusicEraEngine {
    const val MIN_EVENTS_PER_MONTH = 12
    const val MIN_ACTIVE_DAYS_PER_MONTH = 4
    const val MIN_ARTIST_COVERAGE = 0.60
    const val MIN_EVENTS_PER_WINDOW = 24
    const val MIN_ACTIVE_DAYS_PER_WINDOW = 8
    const val CHANGE_DISTANCE_THRESHOLD = 0.35
    const val STABILITY_DISTANCE_THRESHOLD = 0.25
    const val MIN_MONTHS_PER_ERA = 2
    private const val LOG_2 = 0.6931471805599453

    fun analyze(events: List<ListeningEventEntity>): MusicEraAnalysis {
        val dated = events.mapNotNull { event ->
            val date = event.occurredDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return@mapNotNull null
            date to event
        }
        if (dated.isEmpty()) {
            return MusicEraAnalysis(
                readiness = MusicEraReadiness.NO_DATED_HISTORY,
                monthlyProfiles = emptyList(),
                eras = emptyList(),
                transitions = emptyList(),
                limitations = baseLimitations()
            )
        }

        val firstMonth = YearMonth.from(dated.minOf { it.first })
        val lastMonth = YearMonth.from(dated.maxOf { it.first })
        val monthCount = ((lastMonth.year - firstMonth.year) * 12) +
            lastMonth.monthValue - firstMonth.monthValue + 1
        val eventsByMonth = dated.groupBy({ YearMonth.from(it.first) }, { it.second })
        val months = (0 until monthCount).map { firstMonth.plusMonths(it.toLong()) }
        val profiles = months.map { month ->
            profileMonth(month, eventsByMonth[month].orEmpty())
        }

        val transitions = detectTransitions(profiles)
        val confirmedStarts = transitions
            .filter { it.status == MusicEraTransitionStatus.CONFIRMED }
            .map { it.currentMonth }
            .toSet()
        val segments = buildSegments(profiles, eventsByMonth, confirmedStarts)
        val hasEligibleMonth = profiles.any { it.eligibleForComparison }
        val readiness = when {
            confirmedStarts.isNotEmpty() -> MusicEraReadiness.PROFILE_CHANGES_DETECTED
            segments.any { it.sufficientEvidence } || hasEligibleMonth -> MusicEraReadiness.PROFILE_AVAILABLE
            else -> MusicEraReadiness.INSUFFICIENT_HISTORY
        }

        return MusicEraAnalysis(
            readiness = readiness,
            monthlyProfiles = profiles,
            eras = segments,
            transitions = transitions,
            limitations = baseLimitations()
        )
    }

    private fun profileMonth(month: YearMonth, events: List<ListeningEventEntity>): MonthlyMusicProfile {
        val window = aggregate(events)
        val coverage = window.artistCoverage
        val top = window.artistCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() })
            .take(5)
            .map { it.key to it.value }
        val dominant = top.firstOrNull()
        val eligible = window.eventCount >= MIN_EVENTS_PER_MONTH &&
            window.activeDays >= MIN_ACTIVE_DAYS_PER_MONTH &&
            coverage != null && coverage >= MIN_ARTIST_COVERAGE &&
            window.artistCounts.isNotEmpty()
        return MonthlyMusicProfile(
            month = month,
            eventCount = window.eventCount,
            activeDays = window.activeDays,
            uniqueTracks = window.uniqueTracks,
            uniqueArtists = window.artistCounts.size,
            knownArtistEvents = window.knownArtistEvents,
            artistCoverage = coverage,
            dominantArtist = dominant?.first,
            dominantArtistShare = window.artistShare(dominant?.first),
            artistEntropyBits = window.entropyBits(),
            topArtists = top,
            eligibleForComparison = eligible,
            artistCounts = window.artistCounts
        )
    }

    private fun detectTransitions(profiles: List<MonthlyMusicProfile>): List<MusicEraTransition> {
        if (profiles.size < 4) return emptyList()
        val result = mutableListOf<MusicEraTransition>()
        // Two months are compared on each side so one noisy month cannot create an era.
        for (index in 2 until profiles.lastIndex) {
            val left = profiles.subList(index - 2, index)
            val right = profiles.subList(index, index + 2)
            if (left.any { !it.eligibleForComparison } || right.any { !it.eligibleForComparison }) continue

            val distance = jensenShannonDistance(left.toArtistCounts(), right.toArtistCounts()) ?: continue
            if (distance < CHANGE_DISTANCE_THRESHOLD) continue

            val current = profiles[index]
            val next = profiles[index + 1]
            val internalStability = jensenShannonDistance(current.artistCounts, next.artistCounts)
            val confirmed = internalStability != null && internalStability <= STABILITY_DISTANCE_THRESHOLD
            result += MusicEraTransition(
                previousMonth = profiles[index - 1].month,
                currentMonth = current.month,
                profileDistance = distance,
                status = if (confirmed) MusicEraTransitionStatus.CONFIRMED else MusicEraTransitionStatus.PROVISIONAL,
                previousWindowEvents = left.sumOf { it.eventCount },
                currentWindowEvents = right.sumOf { it.eventCount },
                explanation = if (confirmed) {
                    "Сдвиг профиля устойчив: распределение исполнителей изменилось между двумя двухмесячными окнами и сохранилось в следующем месяце."
                } else {
                    "Обнаружено различие соседних окон, но новый профиль пока не подтверждён следующим месяцем."
                }
            )
        }
        return result
    }

    private fun buildSegments(
        profiles: List<MonthlyMusicProfile>,
        eventsByMonth: Map<YearMonth, List<ListeningEventEntity>>,
        confirmedStarts: Set<YearMonth>
    ): List<MusicEraSegment> {
        val result = mutableListOf<MusicEraSegment>()
        var current = mutableListOf<MonthlyMusicProfile>()

        fun flush() {
            if (current.isEmpty()) return
            val start = current.first().month
            val end = current.last().month
            val events = current.flatMap { eventsByMonth[it.month].orEmpty() }
            val summary = aggregate(events)
            val ranked = summary.artistCounts.entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() })
                .take(5)
                .map { it.key to it.value }
            val dominant = ranked.firstOrNull()
            val sufficient = current.size >= MIN_MONTHS_PER_ERA &&
                summary.eventCount >= MIN_EVENTS_PER_WINDOW &&
                summary.activeDays >= MIN_ACTIVE_DAYS_PER_WINDOW &&
                (summary.artistCoverage ?: 0.0) >= MIN_ARTIST_COVERAGE
            val dominantShare = summary.artistShare(dominant?.first)
            val label = when {
                !sufficient -> "Недостаточно данных для устойчивой эпохи"
                dominant != null && dominantShare != null && dominantShare >= 0.35 ->
                    "Чаще всего: ${dominant.first}"
                else -> "Разнообразный музыкальный профиль"
            }
            result += MusicEraSegment(
                startMonth = start,
                endMonth = end,
                monthCount = current.size,
                eventCount = summary.eventCount,
                activeDays = summary.activeDays,
                uniqueTracks = summary.uniqueTracks,
                uniqueArtists = summary.artistCounts.size,
                artistCoverage = summary.artistCoverage,
                dominantArtist = dominant?.first,
                dominantArtistShare = dominantShare,
                artistEntropyBits = summary.entropyBits(),
                topArtists = ranked,
                sufficientEvidence = sufficient,
                label = label
            )
            current = mutableListOf()
        }

        profiles.forEach { profile ->
            if (profile.eventCount == 0) {
                flush()
            } else {
                if (profile.month in confirmedStarts) flush()
                current += profile
            }
        }
        flush()
        return result
    }

    private data class WindowAggregate(
        val eventCount: Int,
        val activeDays: Int,
        val uniqueTracks: Int,
        val knownArtistEvents: Int,
        val artistCounts: Map<String, Int>
    ) {
        val artistCoverage: Double?
            get() = eventCount.takeIf { it > 0 }?.let { knownArtistEvents.toDouble() / it }

        fun artistShare(artist: String?): Double? {
            if (artist == null) return null
            val total = artistCounts.values.sum()
            return total.takeIf { it > 0 }?.let { (artistCounts[artist] ?: 0).toDouble() / it }
        }

        fun entropyBits(): Double? {
            val total = artistCounts.values.sum()
            if (total == 0) return null
            return artistCounts.values.sumOf { count ->
                val p = count.toDouble() / total
                -p * (ln(p) / LOG_2)
            }
        }
    }

    private fun aggregate(events: List<ListeningEventEntity>): WindowAggregate {
        val artistCounts = linkedMapOf<String, Int>()
        var knownArtistEvents = 0
        events.forEach { event ->
            val artists = event.artist.split(',')
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
            if (artists.isNotEmpty()) knownArtistEvents++
            artists.forEach { artist -> artistCounts[artist] = (artistCounts[artist] ?: 0) + 1 }
        }
        val uniqueTracks = events.map { event ->
            event.trackId?.takeIf { it.isNotBlank() } ?: "${event.trackTitle}|${event.artist}"
        }.distinct().size
        val activeDays = events.mapNotNull { event ->
            event.occurredDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        }.distinct().size
        return WindowAggregate(
            eventCount = events.size,
            activeDays = activeDays,
            uniqueTracks = uniqueTracks,
            knownArtistEvents = knownArtistEvents,
            artistCounts = artistCounts
        )
    }

    private fun List<MonthlyMusicProfile>.toArtistCounts(): Map<String, Int> =
        flatMap { it.artistCounts.entries }
            .groupBy({ it.key }, { it.value })
            .mapValues { (_, counts) -> counts.sum() }

    private fun jensenShannonDistance(
        left: Map<String, Int>,
        right: Map<String, Int>
    ): Double? {
        val leftTotal = left.values.sum()
        val rightTotal = right.values.sum()
        if (leftTotal <= 0 || rightTotal <= 0) return null
        val keys = left.keys + right.keys
        var divergence = 0.0
        keys.forEach { key ->
            val p = (left[key] ?: 0).toDouble() / leftTotal
            val q = (right[key] ?: 0).toDouble() / rightTotal
            val mean = (p + q) / 2.0
            if (p > 0.0) divergence += 0.5 * p * (ln(p / mean) / LOG_2)
            if (q > 0.0) divergence += 0.5 * q * (ln(q / mean) / LOG_2)
        }
        return sqrt(divergence.coerceIn(0.0, 1.0))
    }

    private fun baseLimitations(): List<String> = listOf(
        "Считаются события музыкальной истории с известной календарной датой, а не подтверждённые завершённые прослушивания или время воспроизведения.",
        "Профиль строится по исполнителям, указанным источником. Жанры не выводятся и не предполагаются.",
        "Смена эпохи подтверждается только при достаточном числе событий и активных дней в соседних месяцах.",
        "Неполная история API и пропуски месяцев могут скрывать реальные изменения; отсутствие событий не доказывает отсутствие прослушивания."
    )
}
