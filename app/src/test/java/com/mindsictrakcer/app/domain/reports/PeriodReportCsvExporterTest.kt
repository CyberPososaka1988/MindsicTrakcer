package com.mindsictrakcer.app.domain.reports

import com.mindsictrakcer.app.data.db.ListeningEventEntity
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodReportCsvExporterTest {
    @Test
    fun exportsDailyRowsAndQuotesArtistAndTrackFields() {
        val event = ListeningEventEntity(
            id = "1",
            trackId = null,
            trackTitle = "Track, \"Live\"",
            artist = "Artist, A",
            album = null,
            genre = null,
            occurredAtEpochMs = null,
            occurredDate = "2026-12-01",
            trackDurationMs = null,
            playedDurationMs = null,
            source = "YANDEX_MUSIC",
            receivedAtEpochMs = 0L,
            deduplicationKey = "event-1",
            eventTimePrecision = "DAY_ONLY"
        )
        val report = PeriodReportEngine.build(
            LocalDate.parse("2026-12-01"),
            LocalDate.parse("2026-12-02"),
            listOf(event),
            emptyList()
        )

        val csv = PeriodReportCsvExporter.toCsv(report)

        assertTrue(csv.contains("summary,2026-12-01,2026-12-02,1,1,1"))
        assertTrue(csv.contains("day,2026-12-01,,1"))
        assertTrue(csv.contains("top_artist,,\"Artist, A\",1"))
        val expectedTrackRow = listOf("top_track", "", "\"Track, \"\"Live\"\"\"", "1").joinToString(",")
        assertTrue(csv.contains(expectedTrackRow))
        assertTrue(csv.contains("day,2026-12-02,,0"))
    }
}
