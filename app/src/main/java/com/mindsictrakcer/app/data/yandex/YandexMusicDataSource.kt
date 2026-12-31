package com.mindsictrakcer.app.data.yandex

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Unofficial, read-only Yandex Music API adapter.
 *
 * History is grouped by day and does not provide a guaranteed timestamp per play.
 * We retain day-only precision and never infer an exact playback time.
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
    /**
     * null means the upstream API did not provide a pagination/completeness signal.
     * It must not be interpreted as "the history is complete".
     */
    val hasMore: Boolean?,
    val unresolvedTrackCount: Int = 0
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
 * The API is unofficial and may change without notice.
 */
class HttpYandexMusicDataSource(
    initialToken: String? = null,
    private val baseUrl: String = BASE_URL
) : YandexMusicDataSource {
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
            val history = requestJson("/music-history?fullModelsCount=200", token)
            val missingModels = missingTrackModelRequests(history)
            val resolvedModels = fetchResolvedTrackModels(missingModels, token)
            parseHistory(history, resolvedModels)
        }
    }

    fun clearToken() {
        accessToken = null
    }

    private fun fetchResolvedTrackModels(
        requests: List<JSONObject>,
        token: String
    ): Map<String, JSONObject> {
        if (requests.isEmpty()) return emptyMap()
        val resolved = linkedMapOf<String, JSONObject>()
        for (batch in requests.chunked(ITEM_LOOKUP_BATCH_SIZE)) {
            val body = JSONObject().put("items", JSONArray().apply {
                batch.forEach { put(it) }
            })
            val response = requestJson("/music-history/items", token, method = "POST", body = body)
            resolved.putAll(parseResolvedTrackModels(response))
        }
        return resolved
    }

    private fun requestJson(
        path: String,
        token: String,
        method: String = "GET",
        body: JSONObject? = null
    ): JSONObject {
        val connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = body != null
            setRequestProperty("Authorization", "OAuth $token")
            setRequestProperty("X-Yandex-Music-Client", CLIENT_HEADER)
            setRequestProperty("User-Agent", "MindsicTrakcer/0.2 Android")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { output ->
                    output.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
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
            val envelope = runCatching { JSONObject(responseBody) }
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

    internal fun missingTrackModelRequests(history: JSONObject): List<JSONObject> {
        val tabs = history.optJSONArray("historyTabs")
            ?: history.optJSONArray("history_tabs")
            ?: JSONArray()
        val uniqueRequests = linkedMapOf<String, JSONObject>()
        for (tabIndex in 0 until tabs.length()) {
            val tab = tabs.optJSONObject(tabIndex) ?: continue
            val groups = tab.optJSONArray("items") ?: JSONArray()
            for (groupIndex in 0 until groups.length()) {
                val group = groups.optJSONObject(groupIndex) ?: continue
                val tracks = group.optJSONArray("tracks") ?: continue
                for (trackIndex in 0 until tracks.length()) {
                    val item = tracks.optJSONObject(trackIndex) ?: continue
                    if (item.optString("type") != "track") continue
                    val data = item.optJSONObject("data") ?: continue
                    val fullModel = data.optJSONObject("fullModel")
                        ?: data.optJSONObject("full_model")
                        ?: item.optJSONObject("fullModel")
                        ?: item.optJSONObject("full_model")
                    val inlineTitle = fullModel?.optString("title")
                    if (inlineTitle.isUsableText()) continue
                    val key = trackModelKey(data) ?: continue
                    val itemId = data.optJSONObject("itemId") ?: data.optJSONObject("item_id") ?: continue
                    val trackId = itemId.usableString("trackId") ?: continue
                    val albumId = itemId.usableString("albumId") ?: continue
                    uniqueRequests.putIfAbsent(
                        key,
                        JSONObject()
                            .put("type", "track")
                            .put(
                                "data",
                                JSONObject().put(
                                    "itemId",
                                    JSONObject().put("trackId", trackId).put("albumId", albumId)
                                )
                            )
                    )
                }
            }
        }
        return uniqueRequests.values.toList()
    }

    internal fun parseResolvedTrackModels(result: JSONObject): Map<String, JSONObject> {
        val items = result.optJSONArray("items") ?: JSONArray()
        val models = linkedMapOf<String, JSONObject>()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("type") != "track") continue
            val data = item.optJSONObject("data") ?: continue
            val model = data.optJSONObject("fullModel") ?: data.optJSONObject("full_model") ?: continue
            if (!model.optString("title").isUsableText()) continue
            val key = trackModelKey(data) ?: trackModelKeyFromModel(model) ?: continue
            models[key] = model
        }
        return models
    }

    internal fun parseHistory(
        result: JSONObject,
        resolvedModels: Map<String, JSONObject> = emptyMap()
    ): YandexHistoryPage {
        val tabs = result.optJSONArray("historyTabs")
            ?: result.optJSONArray("history_tabs")
            ?: JSONArray()
        val output = mutableListOf<YandexTrackSummary>()
        val occurrences = mutableMapOf<String, Int>()
        var unresolvedTrackCount = 0
        var sourceTrackItemCount = 0
        var ignoredNonTrackItemCount = 0
        val validHistoryDates = sortedSetOf<LocalDate>()

        for (tabIndex in 0 until tabs.length()) {
            val tab = tabs.optJSONObject(tabIndex) ?: continue
            val rawDate = tab.optString("date")
            val parsedDate = runCatching { LocalDate.parse(rawDate) }.getOrNull()
            parsedDate?.let(validHistoryDates::add)
            val date = parsedDate?.toString()
            val groups = tab.optJSONArray("items") ?: JSONArray()
            for (groupIndex in 0 until groups.length()) {
                val group = groups.optJSONObject(groupIndex) ?: continue
                val tracks = group.optJSONArray("tracks") ?: continue
                for (trackIndex in 0 until tracks.length()) {
                    val item = tracks.optJSONObject(trackIndex) ?: continue
                    if (item.optString("type") != "track") {
                        ignoredNonTrackItemCount++
                        continue
                    }
                    sourceTrackItemCount++
                    val data = item.optJSONObject("data")
                    val itemId = data?.optJSONObject("itemId") ?: data?.optJSONObject("item_id")
                    val itemTrackId = itemId?.usableString("trackId")
                    val itemAlbumId = itemId?.usableString("albumId")
                    val inlineModel = data?.optJSONObject("fullModel")
                        ?: data?.optJSONObject("full_model")
                        ?: item.optJSONObject("fullModel")
                        ?: item.optJSONObject("full_model")
                    val fullModel = inlineModel?.takeIf { it.optString("title").isUsableText() }
                        ?: data?.let(::trackModelKey)?.let(resolvedModels::get)
                    if (fullModel == null) {
                        unresolvedTrackCount++
                        continue
                    }
                    val title = fullModel.optString("title").takeIf { it.isUsableText() }
                    if (title == null) {
                        unresolvedTrackCount++
                        continue
                    }
                    val id = fullModel.usableString("id") ?: itemTrackId
                    val artistArray = fullModel.optJSONArray("artists") ?: JSONArray()
                    val artists = (0 until artistArray.length()).mapNotNull { index ->
                        artistArray.optJSONObject(index)?.optString("name")
                            ?.takeIf { it.isUsableText() }
                    }
                    val albums = fullModel.optJSONArray("albums") ?: JSONArray()
                    val album = albums.optJSONObject(0)
                    val albumTitle = album?.optString("title")?.takeIf { it.isUsableText() }
                    val albumId = album?.usableString("id") ?: itemAlbumId.orEmpty()
                    val genre = fullModel.optString("genre").takeIf { it.isUsableText() }
                    val duration = fullModel.optLong("durationMs").takeIf { it > 0L }
                    val occurrenceBase = date.orEmpty() + "|" + (id ?: title) + "|" + albumId + "|" + artists.joinToString(",")
                    val occurrence = occurrences.getOrDefault(occurrenceBase, 0)
                    occurrences[occurrenceBase] = occurrence + 1
                    val eventId = sha256(occurrenceBase + "|" + occurrence)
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
        val description = buildString {
            append("Yandex Music music-history; даты без точного времени; полнота истории не подтверждена")
            append("; вкладок в ответе: ")
            append(tabs.length())
            append("; уникальных корректных дат: ")
            append(validHistoryDates.size)
            if (validHistoryDates.isNotEmpty()) {
                append("; диапазон дат: ")
                append(validHistoryDates.first())
                append("..")
                append(validHistoryDates.last())
            }
            append("; track items в ответе: ")
            append(sourceTrackItemCount)
            append("; разрешено в записи: ")
            append(output.size)
            if (ignoredNonTrackItemCount > 0) {
                append("; пропущено элементов других типов: ")
                append(ignoredNonTrackItemCount)
            }
            if (unresolvedTrackCount > 0) {
                append("; не удалось разрешить трековых элементов: ")
                append(unresolvedTrackCount)
            }
        }
        return YandexHistoryPage(
            tracks = output,
            sourceDescription = description,
            hasMore = null,
            unresolvedTrackCount = unresolvedTrackCount
        )
    }

    private fun trackModelKey(data: JSONObject): String? {
        val itemId = data.optJSONObject("itemId") ?: data.optJSONObject("item_id") ?: return null
        val trackId = itemId.usableString("trackId") ?: return null
        val albumId = itemId.usableString("albumId") ?: return null
        return "$trackId|$albumId"
    }

    private fun trackModelKeyFromModel(model: JSONObject): String? {
        val trackId = model.usableString("id") ?: return null
        val albumId = model.optJSONArray("albums")?.optJSONObject(0)?.usableString("id") ?: return null
        return "$trackId|$albumId"
    }

    private fun JSONObject.usableString(key: String): String? =
        opt(key)?.toString()?.takeIf { it.isNotBlank() && it != "null" }

    private fun String?.isUsableText(): Boolean = !this.isNullOrBlank() && this != "null"

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private companion object {
        const val BASE_URL = "https://api.music.yandex.net"
        const val CONNECT_TIMEOUT_MS = 12_000
        const val READ_TIMEOUT_MS = 20_000
        const val ITEM_LOOKUP_BATCH_SIZE = 100
        const val CLIENT_HEADER = "YandexMusicAndroid/24023621"
    }
}
