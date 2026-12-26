package com.mindsictrakcer.app.domain.reports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.json.JSONObject
import java.time.LocalDate

class PeriodReportSnapshotCodecTest {
    @Test
    fun roundTripsFrozenReportIncludingMissingDailyValuesAndQuotedLabels() {
        val report = PeriodReport(
            startDate = LocalDate.parse("2026-03-01"),
            endDate = LocalDate.parse("2026-03-02"),
            calendarDays = 2,
            historyEvents = 3,
            uniqueTracks = 2,
            uniqueArtists = 2,
            topArtists = listOf("Artist, A" to 2, "Исполнитель \"Б\" " to 1),
            topTracks = listOf("Track, \"Live\"" to 2),
            dailyRows = listOf(
                DailyReportRow(LocalDate.parse("2026-03-01"), 3, 5.5, 6.0, null),
                DailyReportRow(LocalDate.parse("2026-03-02"), 0, null, null, null)
            )
        )

        val json = PeriodReportSnapshotCodec.encode(report)
        val restored = PeriodReportSnapshotCodec.decode(json)

        assertEquals(report, restored)
        assertNull(restored.dailyRows.last().averageMood)
        assertEquals("period-report-v1", JSONObject(json).getString("algorithm_version"))
    }

    @Test
    fun rejectsUnsupportedSnapshotVersion() {
        val json = PeriodReportSnapshotCodec.encode(
            PeriodReport(
                startDate = LocalDate.parse("2026-03-01"),
                endDate = LocalDate.parse("2026-03-01"),
                calendarDays = 1,
                historyEvents = 0,
                uniqueTracks = 0,
                uniqueArtists = 0,
                topArtists = emptyList(),
                topTracks = emptyList(),
                dailyRows = listOf(DailyReportRow(LocalDate.parse("2026-03-01"), 0, null, null, null))
            )
        )
        val incompatible = JSONObject(json).put("snapshot_version", 99).toString()

        assertThrows(IllegalArgumentException::class.java) {
            PeriodReportSnapshotCodec.decode(incompatible)
        }
    }

    @Test
    fun rejectsSnapshotWhoseDailyRowsDoNotCoverTheSavedPeriod() {
        val report = PeriodReport(
            startDate = LocalDate.parse("2026-03-01"),
            endDate = LocalDate.parse("2026-03-02"),
            calendarDays = 2,
            historyEvents = 0,
            uniqueTracks = 0,
            uniqueArtists = 0,
            topArtists = emptyList(),
            topTracks = emptyList(),
            dailyRows = listOf(DailyReportRow(LocalDate.parse("2026-03-01"), 0, null, null, null))
        )
        val json = PeriodReportSnapshotCodec.encode(report)

        assertThrows(IllegalArgumentException::class.java) {
            PeriodReportSnapshotCodec.decode(json)
        }
    }
}
