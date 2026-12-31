package com.mindsictrakcer.app.data.yandex

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class YandexMusicArchiveImporterTest {
    @Test
    fun importsOnlyEventsBeforeEarliestPersistedApiDateAndPreservesExactTime() {
        val bytes = JSONArray()
            .put(ownTrack("107883756", "Legendary", "2026-02-16T09:08:41.890Z"))
            .put(ownTrack("107883757", "Overlap", "2026-02-17T10:00:00.000Z"))
            .put(JSONObject().put("type", "album").put("id", "42"))
            .put(JSONObject().put("type", "own-track").put("id", "broken").put("title", "No timestamp"))
            .toString().toByteArray(Charsets.UTF_8)

        val preview = YandexMusicArchiveImporter.parse(bytes, apiOldestDate = "2026-02-18")

        assertTrue(preview.canImport)
        assertEquals(4, preview.totalRows)
        assertEquals(2, preview.recognizedRows)
        assertEquals(1, preview.malformedRows)
        assertEquals(1, preview.unsupportedRows)
        assertEquals(1, preview.excludedOverlapRows)
        assertEquals("2026-02-17", preview.safeImportBeforeDate)
        assertEquals(1, preview.importableTracks.size)
        val event = preview.importableTracks.single()
        assertEquals("107883756", event.trackId)
        assertEquals("Legendary", event.title)
        assertEquals(emptyList<String>(), event.artists)
        assertEquals("2026-02-16", event.historyDate)
        assertEquals(Instant.parse("2026-02-16T09:08:41.890Z").toEpochMilli(), event.exactPlayedAtEpochMs)
        assertEquals(TimePrecision.EXACT_EVENT_TIME, event.timePrecision)
        assertNotNull(event.eventId)
        assertTrue(event.eventId!!.startsWith("yandex-archive:"))
        assertNull(event.albumTitle)
        assertTrue(preview.page.sourceDescription.contains("полнота персонального архива не подтверждена"))
    }

    @Test
    fun exactRepeatedArchiveRowsAreCollapsedDeterministically() {
        val row = ownTrack("107883756", "Legendary", "2026-02-16T09:08:41.890Z")
        val bytes = JSONArray().put(row).put(JSONObject(row.toString())).toString().toByteArray(Charsets.UTF_8)

        val first = YandexMusicArchiveImporter.parse(bytes, apiOldestDate = "2026-02-18")
        val second = YandexMusicArchiveImporter.parse(bytes, apiOldestDate = "2026-02-18")

        assertEquals(1, first.importableTracks.size)
        assertEquals(1, first.duplicateRows)
        assertEquals(first.importableTracks.single().eventId, second.importableTracks.single().eventId)
    }

    @Test
    fun importIsBlockedWhenNoPersistedApiDateDefinesANonOverlappingRange() {
        val bytes = JSONArray()
            .put(ownTrack("107883756", "Legendary", "2026-02-17T09:08:41.890Z"))
            .toString()
            .toByteArray(Charsets.UTF_8)

        val preview = YandexMusicArchiveImporter.parse(bytes, apiOldestDate = null)

        assertFalse(preview.canImport)
        assertTrue(preview.importableTracks.isEmpty())
        assertEquals(1, preview.blockedWithoutApiBoundaryRows)
        assertTrue(preview.page.sourceDescription.contains("импорт заблокирован"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonArrayJsonRoot() {
        YandexMusicArchiveImporter.parse(
            """{"id":"107883756","type":"own-track"}""".toByteArray(Charsets.UTF_8),
            apiOldestDate = "2026-02-18"
        )
    }

    @Test
    fun revalidationBlocksRowsThatBecameOverlappingAfterPreview() {
        val preview = YandexMusicArchiveImporter.parse(
            JSONArray()
                .put(ownTrack("107883756", "Earlier", "2026-02-16T09:08:41.890Z"))
                .put(ownTrack("107883757", "Newly overlapping", "2026-02-17T10:00:00.000Z"))
                .toString().toByteArray(Charsets.UTF_8),
            apiOldestDate = "2026-02-19"
        )
        assertEquals(2, preview.importableTracks.size)

        // The API sync advanced its oldest locally stored date while the preview was open.
        val checked = YandexMusicArchiveImporter.revalidateForCurrentApiBoundary(
            preview.page,
            apiOldestDate = "2026-02-18"
        )

        assertEquals(listOf("107883756"), checked.tracks.map { it.trackId })
        assertTrue(checked.sourceDescription.contains("дополнительно исключено строк: 1"))
    }

    @Test
    fun revalidationBlocksAllRowsWhenCurrentApiBoundaryIsMissingOrInvalid() {
        val preview = YandexMusicArchiveImporter.parse(
            JSONArray().put(ownTrack("107883756", "Earlier", "2026-02-16T09:08:41.890Z"))
                .toString().toByteArray(Charsets.UTF_8),
            apiOldestDate = "2026-02-18"
        )

        val missing = YandexMusicArchiveImporter.revalidateForCurrentApiBoundary(preview.page, null)
        val invalid = YandexMusicArchiveImporter.revalidateForCurrentApiBoundary(preview.page, "not-a-date")

        assertTrue(missing.tracks.isEmpty())
        assertTrue(invalid.tracks.isEmpty())
        assertTrue(missing.sourceDescription.contains("граница API отсутствует или некорректна"))
    }

    private fun ownTrack(id: String, title: String, timestamp: String) = JSONObject()
        .put("id", id)
        .put("link", "/track/$id")
        .put("type", "own-track")
        .put("title", title)
        .put("timestamp", timestamp)
}
