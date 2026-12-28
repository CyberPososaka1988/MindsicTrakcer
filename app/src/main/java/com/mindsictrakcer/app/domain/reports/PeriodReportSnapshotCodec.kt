package com.mindsictrakcer.app.domain.reports

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Versioned immutable snapshot codec for generated period reports.
 * The JSON stores only values already present in the report; it never includes source rows,
 * account credentials or track metadata beyond the report's aggregate top lists.
 */
object PeriodReportSnapshotCodec {
    const val SNAPSHOT_VERSION = 1
    const val ALGORITHM_VERSION = "period-report-v1"

    fun encode(report: PeriodReport): String {
        val root = JSONObject()
            .put("snapshot_version", SNAPSHOT_VERSION)
            .put("algorithm_version", ALGORITHM_VERSION)
            .put("start_date", report.startDate.toString())
            .put("end_date", report.endDate.toString())
            .put("calendar_days", report.calendarDays)
            .put("history_events", report.historyEvents)
            .put("unique_tracks", report.uniqueTracks)
            .put("unique_artists", report.uniqueArtists)
            .put("top_artists", encodeRanks(report.topArtists))
            .put("top_tracks", encodeRanks(report.topTracks))

        val dailyRows = JSONArray()
        report.dailyRows.forEach { row ->
            dailyRows.put(
                JSONObject()
                    .put("date", row.date.toString())
                    .put("history_events", row.historyEvents)
                    .putNullable("average_mood", row.averageMood)
                    .putNullable("average_energy", row.averageEnergy)
                    .putNullable("average_stress", row.averageStress)
            )
        }
        root.put("daily_rows", dailyRows)
        return root.toString()
    }

    fun decode(json: String): PeriodReport {
        val root = JSONObject(json)
        require(root.getInt("snapshot_version") == SNAPSHOT_VERSION) {
            "Unsupported saved report snapshot version."
        }
        require(root.getString("algorithm_version") == ALGORITHM_VERSION) {
            "Unsupported saved report algorithm version."
        }
        val start = LocalDate.parse(root.getString("start_date"))
        val end = LocalDate.parse(root.getString("end_date"))
        require(!end.isBefore(start)) { "Saved report contains a reversed date range." }

        val rowsJson = root.getJSONArray("daily_rows")
        val rows = (0 until rowsJson.length()).map { index ->
            val item = rowsJson.getJSONObject(index)
            DailyReportRow(
                date = LocalDate.parse(item.getString("date")),
                historyEvents = item.getInt("history_events"),
                averageMood = item.doubleOrNull("average_mood"),
                averageEnergy = item.doubleOrNull("average_energy"),
                averageStress = item.doubleOrNull("average_stress")
            )
        }
        require(rows.size.toLong() == root.getLong("calendar_days")) {
            "Saved report daily rows do not match its calendar range."
        }

        return PeriodReport(
            startDate = start,
            endDate = end,
            calendarDays = root.getLong("calendar_days"),
            historyEvents = root.getInt("history_events"),
            uniqueTracks = root.getInt("unique_tracks"),
            uniqueArtists = root.getInt("unique_artists"),
            topArtists = decodeRanks(root.getJSONArray("top_artists")),
            topTracks = decodeRanks(root.getJSONArray("top_tracks")),
            dailyRows = rows
        )
    }

    private fun encodeRanks(items: List<Pair<String, Int>>): JSONArray =
        JSONArray().also { array ->
            items.forEach { (name, count) ->
                array.put(JSONObject().put("name", name).put("count", count))
            }
        }

    private fun decodeRanks(array: JSONArray): List<Pair<String, Int>> =
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            item.getString("name") to item.getInt("count")
        }

    private fun JSONObject.putNullable(key: String, value: Double?): JSONObject =
        put(key, value ?: JSONObject.NULL)

    private fun JSONObject.doubleOrNull(key: String): Double? =
        if (isNull(key)) null else getDouble(key)
}
