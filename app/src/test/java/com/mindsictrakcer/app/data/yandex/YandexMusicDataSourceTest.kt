package com.mindsictrakcer.app.data.yandex

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YandexMusicDataSourceTest {
    private val source = HttpYandexMusicDataSource()

    @Test
    fun parsesDayOnlyHistoryWithoutInventingPlaybackTime() {
        val page = source.parseHistory(history("2026-12-26", track()))

        assertEquals(1, page.tracks.size)
        val event = page.tracks.single()
        assertEquals("2026-12-26", event.historyDate)
        assertEquals(TimePrecision.DAY_ONLY, event.timePrecision)
        assertNull(event.exactPlayedAtEpochMs)
        assertEquals(180_000L, event.trackDurationMs)
        assertEquals("Artist", event.artists.single())
        assertEquals("Album", event.albumTitle)
        assertEquals("rock", event.genre)
        assertNull(page.hasMore)
        assertEquals(0, page.unresolvedTrackCount)
        assertTrue(page.sourceDescription.contains("полнота истории не подтверждена"))
    }

    @Test
    fun reportsObservedSourceCoverageWithoutClaimingHistoryCompleteness() {
        val firstTab = JSONObject()
            .put("date", "2026-12-27")
            .put("items", JSONArray().put(
                JSONObject().put("tracks", JSONArray().put(track()).put(unresolvedTrack()))
            ))
        val secondTab = JSONObject()
            .put("date", "2026-12-25")
            .put("items", JSONArray().put(
                JSONObject().put("tracks", JSONArray().put(
                    JSONObject().put("type", "album").put("data", JSONObject())
                ))
            ))
        val response = JSONObject()
            .put("historyTabs", JSONArray().put(firstTab).put(secondTab))

        val page = source.parseHistory(response)

        assertEquals(1, page.tracks.size)
        assertEquals(1, page.unresolvedTrackCount)
        assertNull(page.hasMore)
        assertTrue(page.sourceDescription.contains("вкладок в ответе: 2"))
        assertTrue(page.sourceDescription.contains("уникальных корректных дат: 2"))
        assertTrue(page.sourceDescription.contains("диапазон дат: 2026-12-25..2026-12-27"))
        assertTrue(page.sourceDescription.contains("track items в ответе: 2"))
        assertTrue(page.sourceDescription.contains("разрешено в записи: 1"))
        assertTrue(page.sourceDescription.contains("пропущено элементов других типов: 1"))
        assertTrue(page.sourceDescription.contains("полнота истории не подтверждена"))
    }

    @Test
    fun emptyHistoryResponseReportsZeroObservedCoverageAndUnknownCompleteness() {
        val page = source.parseHistory(JSONObject().put("historyTabs", JSONArray()))

        assertTrue(page.tracks.isEmpty())
        assertNull(page.hasMore)
        assertTrue(page.sourceDescription.contains("вкладок в ответе: 0"))
        assertTrue(page.sourceDescription.contains("уникальных корректных дат: 0"))
        assertTrue(page.sourceDescription.contains("track items в ответе: 0"))
        assertTrue(page.sourceDescription.contains("полнота истории не подтверждена"))
    }

    @Test
    fun coverageUsesUniqueValidDatesAndExcludesMalformedTabDates() {
        val validTabOne = JSONObject()
            .put("date", "2026-12-26")
            .put("items", JSONArray().put(
                JSONObject().put("tracks", JSONArray().put(track()))
            ))
        val validTabTwo = JSONObject()
            .put("date", "2026-12-26")
            .put("items", JSONArray().put(
                JSONObject().put("tracks", JSONArray().put(track()))
            ))
        val invalidDateTab = JSONObject()
            .put("date", "2026-02-30")
            .put("items", JSONArray().put(
                JSONObject().put("tracks", JSONArray().put(track()))
            ))
        val response = JSONObject()
            .put("historyTabs", JSONArray().put(validTabOne).put(validTabTwo).put(invalidDateTab))

        val page = source.parseHistory(response)

        assertEquals(3, page.tracks.size)
        assertEquals("2026-12-26", page.tracks[0].historyDate)
        assertEquals("2026-12-26", page.tracks[1].historyDate)
        assertNull(page.tracks[2].historyDate)
        assertEquals(TimePrecision.UNKNOWN, page.tracks[2].timePrecision)
        assertTrue(page.sourceDescription.contains("вкладок в ответе: 3"))
        assertTrue(page.sourceDescription.contains("уникальных корректных дат: 1"))
        assertTrue(page.sourceDescription.contains("диапазон дат: 2026-12-26..2026-12-26"))
        assertTrue(page.sourceDescription.contains("track items в ответе: 3"))
        assertTrue(page.sourceDescription.contains("разрешено в записи: 3"))
    }

    @Test
    fun preservesRepeatedTracksAsDistinctOccurrencesAndIsDeterministic() {
        val response = history("2026-12-26", track(), track())

        val first = source.parseHistory(response).tracks
        val second = source.parseHistory(response).tracks

        assertEquals(2, first.size)
        assertNotEquals(first[0].eventId, first[1].eventId)
        assertEquals(first.map { it.eventId }, second.map { it.eventId })
        assertEquals(first.map { it.trackId }, listOf("42", "42"))
    }

    @Test
    fun resolvesMissingFullModelsByTrackAndAlbumIdsAndPreservesOccurrences() {
        val history = history("2026-12-26", unresolvedTrack(), unresolvedTrack())

        val requests = source.missingTrackModelRequests(history)
        assertEquals(1, requests.size)
        val requestedId = requests.single()
            .getJSONObject("data")
            .getJSONObject("itemId")
        assertEquals("42", requestedId.getString("trackId"))
        assertEquals("7", requestedId.getString("albumId"))

        val resolvedResponse = JSONObject().put("items", JSONArray().put(resolvedTrack()))
        val resolvedModels = source.parseResolvedTrackModels(resolvedResponse)
        val page = source.parseHistory(history, resolvedModels)

        assertEquals(2, page.tracks.size)
        assertEquals(0, page.unresolvedTrackCount)
        assertEquals(listOf("Example track", "Example track"), page.tracks.map { it.title })
        assertEquals(listOf("42", "42"), page.tracks.map { it.trackId })
        assertEquals("Album", page.tracks.first().albumTitle)
        assertEquals("rock", page.tracks.first().genre)
        assertNotEquals(page.tracks[0].eventId, page.tracks[1].eventId)
        assertEquals(TimePrecision.DAY_ONLY, page.tracks.first().timePrecision)
        assertNull(page.tracks.first().exactPlayedAtEpochMs)
    }

    @Test
    fun eventIdentityIncludesHistoryDateForTheSameTrack() {
        val first = source.parseHistory(history("2026-12-26", track())).tracks.single()
        val second = source.parseHistory(history("2026-12-27", track())).tracks.single()

        assertNotEquals(first.eventId, second.eventId)
    }

    @Test
    fun parsesSnakeCaseHistoryEnvelopeAndTrackFields() {
        val item = JSONObject()
            .put("type", "track")
            .put(
                "data",
                JSONObject()
                    .put("item_id", itemId())
                    .put("full_model", fullModel())
            )
        val group = JSONObject().put("tracks", JSONArray().put(item))
        val tab = JSONObject()
            .put("date", "2026-12-26")
            .put("items", JSONArray().put(group))
        val response = JSONObject().put("history_tabs", JSONArray().put(tab))

        val page = source.parseHistory(response)

        assertEquals(1, page.tracks.size)
        assertEquals("Example track", page.tracks.single().title)
        assertEquals("Album", page.tracks.single().albumTitle)
        assertEquals("rock", page.tracks.single().genre)
        assertEquals("2026-12-26", page.tracks.single().historyDate)
    }

    @Test
    fun countsTrackItemsThatCannotBeResolvedInsteadOfSilentlyClaimingCompleteness() {
        val missingIdentity = JSONObject()
            .put("type", "track")
            .put("data", JSONObject())
        val history = history("2026-12-26", missingIdentity)

        val requests = source.missingTrackModelRequests(history)
        val page = source.parseHistory(history)

        assertTrue(requests.isEmpty())
        assertTrue(page.tracks.isEmpty())
        assertEquals(1, page.unresolvedTrackCount)
        assertTrue(page.sourceDescription.contains("не удалось разрешить трековых элементов: 1"))
    }

    @Test
    fun keepsUnresolvedCountWhenLookupReturnsNoModel() {
        val history = history("2026-12-26", unresolvedTrack())
        val requests = source.missingTrackModelRequests(history)
        val emptyResponse = JSONObject().put("items", JSONArray())
        val resolvedModels = source.parseResolvedTrackModels(emptyResponse)

        assertEquals(1, requests.size)
        val page = source.parseHistory(history, resolvedModels)
        assertTrue(page.tracks.isEmpty())
        assertEquals(1, page.unresolvedTrackCount)
        assertTrue(page.sourceDescription.contains("не удалось разрешить трековых элементов: 1"))
    }

    @Test
    fun doesNotImportNonTrackHistoryItemsAsTrackEvents() {
        val albumItem = JSONObject()
            .put("type", "album")
            .put("data", JSONObject().put("fullModel", fullModel()))

        val page = source.parseHistory(history("2026-12-26", albumItem))

        assertTrue(page.tracks.isEmpty())
        assertEquals(0, page.unresolvedTrackCount)
    }

    @Test
    fun impossibleIsoCalendarDateIsRejectedAsUnknownPrecision() {
        val page = source.parseHistory(history("2026-02-30", track()))

        val event = page.tracks.single()
        assertNull(event.historyDate)
        assertEquals(TimePrecision.UNKNOWN, event.timePrecision)
        assertNull(event.exactPlayedAtEpochMs)
    }

    @Test
    fun unknownOrInvalidSourceDateDoesNotBecomeAnEventTimestamp() {
        val page = source.parseHistory(history("yesterday", track(), JSONObject()))

        assertEquals(1, page.tracks.size)
        val event = page.tracks.single()
        assertNull(event.historyDate)
        assertEquals(TimePrecision.UNKNOWN, event.timePrecision)
        assertNull(event.exactPlayedAtEpochMs)
    }

    private fun history(date: String, vararg tracks: JSONObject): JSONObject {
        val trackArray = JSONArray()
        tracks.forEach { trackArray.put(it) }
        val group = JSONObject().put("tracks", trackArray)
        val tab = JSONObject()
            .put("date", date)
            .put("items", JSONArray().put(group))
        return JSONObject().put("historyTabs", JSONArray().put(tab))
    }

    private fun track(): JSONObject =
        JSONObject().put(
            "type",
            "track"
        ).put(
            "data",
            JSONObject()
                .put("itemId", itemId())
                .put("fullModel", fullModel())
        )

    private fun unresolvedTrack(): JSONObject =
        JSONObject().put(
            "type",
            "track"
        ).put(
            "data",
            JSONObject().put("itemId", itemId())
        )

    private fun resolvedTrack(): JSONObject =
        JSONObject().put(
            "type",
            "track"
        ).put(
            "data",
            JSONObject().put("fullModel", fullModel())
        )

    private fun itemId(): JSONObject =
        JSONObject().put("trackId", "42").put("albumId", "7")

    private fun fullModel(): JSONObject =
        JSONObject()
            .put("id", 42)
            .put("title", "Example track")
            .put("artists", JSONArray().put(JSONObject().put("name", "Artist")))
            .put("albums", JSONArray().put(JSONObject().put("id", 7).put("title", "Album")))
            .put("genre", "rock")
            .put("durationMs", 180_000)
}
