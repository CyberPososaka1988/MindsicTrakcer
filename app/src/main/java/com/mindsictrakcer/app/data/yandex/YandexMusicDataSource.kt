package com.mindsictrakcer.app.data.yandex

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Unofficial, read-only Yandex Music API adapter.
 *
 * The documented music-history response contains day tabs, not reliable per-play timestamps.
 * We intentionally retain the date-only precision instead of inventing a time.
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

class YandexApiException(
    val httpStatus: Int,
    message: String
) : IOException(message)

/**
 * Calls api.music.yandex.net directly. No token is written to logs or URLs.
 * This API is unofficial and can change without notice.
 */
class HttpYandexMusicDataSource(initialToken: String? = null) : YandexMusicDataSource {
    @Volatile private var accessToken: String? = initialToken?.takeIf { it.isNotBlank() }

    override suspend fun validateToken(token: String): YandexConnectionState {
        val candidate = token.trim()
        if (candidate.isEmpty()) return YandexConnectionState.NeedsAuthorization
        return try {
            val response = withContext(Dispatchers.IO) {
                requestJson("/account/status", candidate)
            }
            val account = response.optJSONObject("account")
            accessToken = candidate
            val label = account?.optString("login")?.takeIf { it.isNotBlank() && it != "null" }
                ?: account?.optString("uid")?.takeIf { it.isNotBlank() && it != "null" }
            YandexConnectionState.Ready(label)
        } catch (error: YandexApiException) {
            when (error.httpStatus) {
                401 -> YandexConnectionState.NeedsAuthorization
                403 -> YandexConnectionState.Unavailable("Яндекс отклонил доступ (403). Проверьте права токена для Яндекс Музыки.")
                else -> YandexConnectionState.Unavailable(error.message ?: "Ошибка API Яндекс Музыки.")
            }
        } catch (error: Exception) {
            YandexConnectionState.Unavailable(error.message ?: "Не удалось проверить подключение.")
        }
    }

    override suspend fun fetchHistory(): YandexHistoryPage {
        val token = accessToken ?: throw YandexApiException(401, "Сначала подключите аккаунт Яндекс Музыки.")
        return withContext(Dispatchers.IO) {
            val result = requestJson("/music-history?fullModelsCount=200", token)
            parseHistory(result)
        }
    }

    fun clearToken() {
        accessToken = null
    }

    private fun requestJson(path: String, token: String): JSONObject {
        val connection = (URL("$BASE_URL$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Authorization", "OAuth $token")
            setRequestProperty("X-Yandex-Music-Client", CLIENT_HEADER)
            setRequestProperty("User-Agent", "MindsicTrakcer/0.2 Android")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = when (status) {
                    401 -> "Токен Яндекс Музыки недействителен или отозван."
                    403 -> "У токена нет доступа к этому ресурсу."
                    404 -> "Метод истории недоступен на стороне Яндекса (404)."
                    429 -> "Яндекс временно ограничил частоту запросов. Повторите позже."
                    in 500..599 -> "Сервер Яндекс Музыки временно недоступен ($status)."
                    else -> "Ошибка API Яндекс Музыки ($status)."
                }
                throw YandexApiException(status, message)
            }
            val envelope = runCatching { JSONObject(body) }
                .getOrElse { throw IOException("Яндекс вернул некорректный JSON.") }
            val apiError = envelope.optJSONObject("error")
            if (apiError != null) {
                val text = apiError.optString("message").takeIf { it.isNotBlank() }
                    ?: "Яндекс вернул ошибку API."
                throw IOException(text)
            }
            return envelope.optJSONObject("result")
                ?: throw IOException("Ответ Яндекса не содержит result.")
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseHistory(result: JSONObject): YandexHistoryPage {
        val tabs = result.optJSONArray("historyTabs")
            ?: result.optJSONArray("history_tabs")
            ?: JSONArray()
        val output = mutableListOf<YandexTrackSummary>()
        val occurrences = mutableMapOf<String, Int>()

        for (tabIndex in 0 until tabs.length()) {
            val tab = tabs.optJSONObject(tabIndex) ?: continue
            val date = tab.optString("date").takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
            val groups = tab.optJSONArray("items") ?: JSONArray()
            for (groupIndex in 0 until groups.length()) {
                val group = groups.optJSONObject(groupIndex) ?: continue
                val tracks = group.optJSONArray("tracks") ?: continue
                for (trackIndex in 0 until tracks.length()) {
                    val item = tracks.optJSONObject(trackIndex) ?: continue
                    val data = item.optJSONObject("data")
                    val fullModel = data?.optJSONObject("fullModel")
                        ?: data?.optJSONObject("full_model")
                        ?: item.optJSONObject("fullModel")
                        ?: item.optJSONObject("full_model")
                        ?: continue
                    val title = fullModel.optString("title").takeIf { it.isNotBlank() && it != "null" } ?: continue
                    val id = fullModel.opt("id")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                    val artistArray = fullModel.optJSONArray("artists") ?: JSONArray()
                    val artists = (0 until artistArray.length()).mapNotNull { index ->
                        artistArray.optJSONObject(index)?.optString("name")
                            ?.takeIf { it.isNotBlank() && it != "null" }
                    }
                    val albums = fullModel.optJSONArray("albums") ?: JSONArray()
                    val album = albums.optJSONObject(0)
                    val albumTitle = album?.optString("title")?.takeIf { it.isNotBlank() && it != "null" }
                    val albumId = album?.opt("id")?.toString().orEmpty()
                    val genre = fullModel.optString("genre").takeIf { it.isNotBlank() && it != "null" }
                    val duration = fullModel.optLong("durationMs").takeIf { it > 0L }
                    val occurrenceBase = "${date.orEmpty()}|${id ?: title}|${albumId}|${artists.joinToString(",")}"
                    val occurrence = occurrences.getOrDefault(occurrenceBase, 0)
                    occurrences[occurrenceBase] = occurrence + 1
                    val eventId = sha256("$occurrenceBase|$occurrence")
                    output += YandexTrackSummary(
                        trackId = id,
                        title = title,
                        artists = artists,
                        albumTitle = albumTitle,
                        genre = genre,
                        trackDurationMs = duration,
                        exactPlayedAtEpochMs = null,
                        historyDate = date,
                        eventId = eventId,
                        timePrecision = if (date != null) TimePrecision.DAY_ONLY else TimePrecision.UNKNOWN
                    )
                }
            }
        }
        return YandexHistoryPage(
            tracks = output,
            sourceDescription = "Yandex Music music-history; дата без точного времени воспроизведения",
            hasMore = false
        )
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private companion object {
        const val BASE_URL = "https://api.music.yandex.net"
        const val CONNECT_TIMEOUT_MS = 12_000
        const val READ_TIMEOUT_MS = 20_000
        const val CLIENT_HEADER = "YandexMusicAndroid/24023621"
    }
}
