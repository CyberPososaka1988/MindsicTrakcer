package com.mindsictrakcer.app.data.yandex

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertFalse(page.hasMore)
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
        tracks.forEach(trackArray::put)
        val group = JSONObject().put("tracks", trackArray)
        val tab = JSONObject()
            .put("date", date)
            .put("items", JSONArray().put(group))
        return JSONObject().put("historyTabs", JSONArray().put(tab))
    }

    private fun track(): JSONObject {
        val fullModel = JSONObject()
            .put("id", 42)
            .put("title", "Example track")
            .put("artists", JSONArray().put(JSONObject().put("name", "Artist")))
            .put("albums", JSONArray().put(JSONObject().put("id", 7).put("title", "Album")))
            .put("genre", "rock")
            .put("durationMs", 180_000)
        return JSONObject().put(
            "data",
            JSONObject().put("fullModel", fullModel)
        )
    }
}
