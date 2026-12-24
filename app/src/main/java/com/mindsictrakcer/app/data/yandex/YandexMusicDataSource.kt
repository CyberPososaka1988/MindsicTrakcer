package com.mindsictrakcer.app.data.yandex

/**
 * Contract for the optional Yandex Music source.
 * The app deliberately does not fabricate track events from day-level history tabs.
 */
data class YandexTrackSummary(
    val trackId: String?,
    val title: String,
    val artists: List<String>,
    val albumTitle: String?,
    val genre: String?,
    val trackDurationMs: Long?,
    val exactPlayedAtEpochMs: Long?,
    val historyDate: String?,
    val eventId: String?,
    val timePrecision: TimePrecision
)

enum class TimePrecision { EXACT_EVENT_TIME, DAY_ONLY, UNKNOWN }

data class YandexHistoryPage(
    val tracks: List<YandexTrackSummary>,
    val sourceDescription: String,
    val hasMore: Boolean
)

sealed interface YandexConnectionState {
    data object NotConfigured : YandexConnectionState
    data object NeedsAuthorization : YandexConnectionState
    data class Ready(val accountLabel: String?) : YandexConnectionState
    data class Unavailable(val reason: String) : YandexConnectionState
}

interface YandexMusicDataSource {
    suspend fun validateToken(token: String): YandexConnectionState
    suspend fun fetchHistory(): YandexHistoryPage
}

/** No fake implementation: used until an account-level API contract has been verified. */
class UnverifiedYandexMusicDataSource : YandexMusicDataSource {
    override suspend fun validateToken(token: String): YandexConnectionState =
        YandexConnectionState.Unavailable(
            "История доступна через неофициальный, недокументированный API. Проверка авторизации и полноты истории для аккаунта ещё не выполнена."
        )

    override suspend fun fetchHistory(): YandexHistoryPage = throw UnsupportedOperationException(
        "Источник Яндекс Музыки не активирован до проверки реальных ответов аккаунта."
    )
}
