package com.mindsictrakcer.app.domain.reports

/** A spreadsheet-friendly UTF-8 CSV export of a period report. */
object PeriodReportCsvExporter {
    fun toCsv(report: PeriodReport): String {
        val rows = mutableListOf<List<String>>()
        rows += listOf(
            "record_type", "date", "item", "count", "unique_tracks",
            "unique_artists", "average_mood", "average_energy", "average_stress"
        )
        rows += listOf(
            "summary",
            "${report.startDate}",
            "${report.endDate}",
            report.historyEvents.toString(),
            report.uniqueTracks.toString(),
            report.uniqueArtists.toString(),
            "", "", ""
        )
        report.dailyRows.forEach { day ->
            rows += listOf(
                "day",
                day.date.toString(),
                "",
                day.historyEvents.toString(),
                "", "",
                day.averageMood.csvNumber(),
                day.averageEnergy.csvNumber(),
                day.averageStress.csvNumber()
            )
        }
        report.topArtists.forEach { (artist, count) ->
            rows += listOf("top_artist", "", artist, count.toString(), "", "", "", "", "")
        }
        report.topTracks.forEach { (track, count) ->
            rows += listOf("top_track", "", track, count.toString(), "", "", "", "", "")
        }
        return rows.joinToString(separator = "\r\n") { row ->
            row.joinToString(separator = ",") { it.escapeCsv() }
        } + "\r\n"
    }

    private fun Double?.csvNumber(): String = this?.toString().orEmpty()

    private fun String.escapeCsv(): String {
        if (none { it == ',' || it == '"' || it == '\r' || it == '\n' }) return this
        return "\"" + replace("\"", "\"\"") + "\""
    }
}
