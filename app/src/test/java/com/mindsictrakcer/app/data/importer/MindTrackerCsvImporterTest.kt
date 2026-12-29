package com.mindsictrakcer.app.data.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MindTrackerCsvImporterTest {
    @Test
    fun parsesProvidedRussianHeaderAndKeepsMissingMetricsNull() {
        val csv = """
            Дата,Время,Энергия,Сон,Отношение к людям,Стресс,Концентрация,Либидо,Настроение,Эмоции,События,Заметка
            18.01.2026,18:40,7,,,,,,6,,,
            18.01.2026,21:15,6,,,,,,5,,,
            18.01.2026,23:48,6,,,5,,,5,,,
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "report.csv")

        assertEquals(3, preview.totalDataRows)
        assertEquals(3, preview.acceptedRows.size)
        assertEquals(7.0, preview.acceptedRows[0].energy!!, 0.0)
        assertEquals(6.0, preview.acceptedRows[0].mood!!, 0.0)
        assertEquals(null, preview.acceptedRows[0].stress)
        assertEquals(5.0, preview.acceptedRows[2].stress!!, 0.0)
    }

    @Test
    fun supportsMultilineQuotedNotesWithoutImportingThem() {
        val quotedNote = "\"первая строка, с запятой\nвторая строка с \"\"кавычками\"\"\""
        val csv = ("Дата,Время,Энергия,Стресс,Настроение,Заметка\n" +
            "01.02.2026,09:10,4,2,5," + quotedNote).toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "multiline.csv")

        assertEquals(1, preview.acceptedRows.size)
        assertEquals(4.0, preview.acceptedRows.single().energy!!, 0.0)
        assertEquals(2.0, preview.acceptedRows.single().stress!!, 0.0)
        assertEquals(5.0, preview.acceptedRows.single().mood!!, 0.0)
    }

    @Test
    fun equalTimestampWithDifferentValuesProducesDifferentFingerprint() {
        val csv = """Дата,Время,Энергия,Стресс,Настроение
            19.02.2026,15:55,4,4,4
            19.02.2026,15:55,5,4,4
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "same-time.csv")

        assertEquals(2, preview.acceptedRows.size)
        assertNotEquals(preview.acceptedRows[0].sourceKey, preview.acceptedRows[1].sourceKey)
    }

    @Test
    fun skipsRowsWithoutAllThreeTargetMetricsAndReportsObservedRanges() {
        val csv = """Дата,Время,Энергия,Стресс,Настроение
            01.02.2026,09:00,,,,
            01.02.2026,10:00,7,,6
            01.02.2026,11:00,1,1,1
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "ranges.csv")

        assertEquals(3, preview.totalDataRows)
        assertEquals(2, preview.acceptedRows.size)
        assertEquals(1, preview.skippedRows)
        assertEquals(1.0, preview.energyRange!!.min, 0.0)
        assertEquals(7.0, preview.energyRange!!.max, 0.0)
        assertTrue(preview.warnings.isEmpty())
    }

    @Test
    fun supportsSemicolonDelimitedCsvAndDecimalComma() {
        val csv = "Дата;Время;Энергия;Стресс;Настроение\n01.02.2026;09:10;5,5;2,5;4,5"
            .toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "semicolon.csv")

        assertEquals(';', preview.delimiter)
        assertEquals(5.5, preview.acceptedRows.single().energy!!, 0.0)
        assertEquals(2.5, preview.acceptedRows.single().stress!!, 0.0)
        assertEquals(4.5, preview.acceptedRows.single().mood!!, 0.0)
    }

    @Test
    fun supportsUtf16LeCsvWithBom() {
        val text = "Дата,Время,Энергия,Стресс,Настроение\n01.02.2026,09:10,5,2,4"
        val body = text.toByteArray(Charsets.UTF_16LE)
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + body

        val preview = MindTrackerCsvImporter.parse(bytes, "utf16.csv")

        assertEquals(1, preview.acceptedRows.size)
        assertEquals(5.0, preview.acceptedRows.single().energy!!, 0.0)
    }

    @Test
    fun exactRepeatedRowsHaveSameFingerprint() {
        val csv = "Дата,Время,Энергия,Стресс,Настроение\n" +
            "01.02.2026,09:10,5,2,4\n" +
            "01.02.2026,09:10,5.0,2.0,4.0"

        val preview = MindTrackerCsvImporter.parse(csv.toByteArray(Charsets.UTF_8), "duplicates.csv")

        assertEquals(preview.acceptedRows[0].sourceKey, preview.acceptedRows[1].sourceKey)
    }

    @Test
    fun unrecognizedHeadersReturnPreviewForManualMappingInsteadOfFailingImport() {
        val csv = "Logged At,Feeling,Activation,Tension\n2026-02-01T09:10,6,7,3"
            .toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "custom.csv")

        assertEquals(1, preview.totalDataRows)
        assertTrue(preview.acceptedRows.isEmpty())
        assertTrue(preview.mappingError?.contains("дату и время") == true)
        assertEquals(listOf("Logged At", "Feeling", "Activation", "Tension"), preview.headers)
    }

    @Test
    fun mapsArbitraryColumnsAfterUserSelection() {
        val csv = "Logged At,Feeling,Activation,Tension\n2026-02-01T09:10,6,7,3"
            .toByteArray(Charsets.UTF_8)
        val mapping = CsvColumnMapping(
            dateTimeIndex = 0,
            moodIndex = 1,
            energyIndex = 2,
            stressIndex = 3
        )

        val preview = MindTrackerCsvImporter.parse(csv, "custom.csv", mapping)

        assertEquals(null, preview.mappingError)
        assertEquals(1, preview.acceptedRows.size)
        val row = preview.acceptedRows.single()
        assertEquals("2026-02-01T09:10", row.occurredAtLocal.toString())
        assertEquals(6.0, row.mood!!, 0.0)
        assertEquals(7.0, row.energy!!, 0.0)
        assertEquals(3.0, row.stress!!, 0.0)
    }

    @Test
    fun duplicateAutomaticHeadersRequireManualDisambiguation() {
        val csv = "Date,Time,Mood,Energy,Energy,Stress\n01.02.2026,09:10,4,5,6,2"
            .toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "ambiguous.csv")

        assertTrue(preview.mappingError?.contains("энергия") == true)
        assertTrue(preview.acceptedRows.isEmpty())
        assertEquals(null, preview.columnMapping.energyIndex)
        assertEquals(2, preview.columnMapping.moodIndex)
        assertEquals(5, preview.columnMapping.stressIndex)

        val selected = preview.columnMapping.copy(energyIndex = 4)
        val mapped = MindTrackerCsvImporter.parse(csv, "ambiguous.csv", selected)
        assertEquals(null, mapped.mappingError)
        assertEquals(6.0, mapped.acceptedRows.single().energy!!, 0.0)
    }

    @Test
    fun rejectsReusingOneColumnForMultipleFields() {
        val csv = "When,Score,Other\n2026-02-01T09:10,6,3"
            .toByteArray(Charsets.UTF_8)
        val mapping = CsvColumnMapping(dateTimeIndex = 0, moodIndex = 1, energyIndex = 1)

        val preview = MindTrackerCsvImporter.parse(csv, "invalid-map.csv", mapping)

        assertTrue(preview.mappingError?.contains("нескольким полям") == true)
        assertTrue(preview.acceptedRows.isEmpty())
    }

    @Test
    fun offsetlessCsvKeepsWallClockTimeAcrossDstGapAndOverlap() {
        val csv = """
            Дата,Время,Энергия,Стресс,Настроение
            30.03.2025,02:30,5,2,4
            26.10.2025,02:30,6,3,5
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val preview = MindTrackerCsvImporter.parse(csv, "dst-local-time.csv")

        // CSV has no UTC offset. The imported wall-clock value must not be silently
        // shifted or resolved to an arbitrary instant in the device's current zone.
        assertEquals("2025-03-30T02:30", preview.acceptedRows[0].occurredAtLocal.toString())
        assertEquals("2025-10-26T02:30", preview.acceptedRows[1].occurredAtLocal.toString())
    }


    @Test
    fun supportsUtf8WithAndWithoutBom() {
        val text = "Дата,Время,Энергия,Стресс,Настроение\n01.02.2026,09:10,5,2,4"
        val plain = MindTrackerCsvImporter.parse(text.toByteArray(Charsets.UTF_8), "utf8.csv")
        val withBom = MindTrackerCsvImporter.parse(
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(Charsets.UTF_8),
            "utf8-bom.csv"
        )

        assertEquals(1, plain.acceptedRows.size)
        assertEquals(1, withBom.acceptedRows.size)
        assertEquals(plain.acceptedRows.single().sourceKey, withBom.acceptedRows.single().sourceKey)
        assertEquals("Дата", withBom.headers.first())
    }

    @Test
    fun supportsUtf16BeCsvWithBom() {
        val text = "Дата,Время,Энергия,Стресс,Настроение\n01.02.2026,09:10,5,2,4"
        val bytes = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)

        val preview = MindTrackerCsvImporter.parse(bytes, "utf16be.csv")

        assertEquals(1, preview.acceptedRows.size)
        assertEquals(5.0, preview.acceptedRows.single().energy!!, 0.0)
        assertEquals("Дата", preview.headers.first())
    }

    @Test
    fun fallsBackToWindows1251ForCyrillicCsv() {
        val text = "Дата,Время,Энергия,Стресс,Настроение,Заметка\n01.02.2026,09:10,5,2,4,самочувствие"
        val bytes = text.toByteArray(java.nio.charset.Charset.forName("windows-1251"))

        val preview = MindTrackerCsvImporter.parse(bytes, "windows-1251.csv")

        assertEquals(1, preview.acceptedRows.size)
        assertEquals("Заметка", preview.headers.last())
        assertEquals(4.0, preview.acceptedRows.single().mood!!, 0.0)
    }

    @Test
    fun supportsTabDelimiterAndQuotedTabInsideNonTargetField() {
        val csv = "Дата\tВремя\tЭнергия\tСтресс\tНастроение\tЗаметка\n" +
            "01.02.2026\t09:10\t5\t2\t4\t\"текст\tс табуляцией\""

        val preview = MindTrackerCsvImporter.parse(csv.toByteArray(Charsets.UTF_8), "tab.csv")

        assertEquals('\t', preview.delimiter)
        assertEquals(1, preview.acceptedRows.size)
        assertEquals(4.0, preview.acceptedRows.single().mood!!, 0.0)
    }

    @Test
    fun preservesQuotedDelimiterAndEscapedQuotesWithoutImportingNote() {
        val note = "\"" + "текст, с запятой и " + "\"\"" + "кавычками" + "\"\"\""
        val csv = "Дата,Время,Энергия,Стресс,Настроение,Заметка\n" +
            "01.02.2026,09:10,5,2,4," + note

        val preview = MindTrackerCsvImporter.parse(csv.toByteArray(Charsets.UTF_8), "quoted.csv")

        assertEquals(1, preview.acceptedRows.size)
        assertEquals(5.0, preview.acceptedRows.single().energy!!, 0.0)
        assertEquals(6, preview.headers.size)
    }

 
    @Test
    fun rejectsQuotesInsideUnquotedFieldsInsteadOfSilentlyImportingMalformedRows() {
        val csv = "Дата,Время,Энергия,Стресс,Настроение\\n01.02.2026,09:10,5\\\"ошибка,2,4"

        org.junit.Assert.assertThrows(CsvImportException::class.java) {
            MindTrackerCsvImporter.parse(csv.toByteArray(Charsets.UTF_8), "malformed-quote.csv")
        }
    }

    @Test
    fun rejectsCharactersAfterAClosingQuote() {
        val csv = "Дата,Время,Энергия,Стресс,Настроение,Заметка\\n01.02.2026,09:10,5,2,4,\\\"заметка\\\"лишнее"

        org.junit.Assert.assertThrows(CsvImportException::class.java) {
            MindTrackerCsvImporter.parse(csv.toByteArray(Charsets.UTF_8), "trailing-data.csv")
        }
    }

    @Test
    fun rejectsUnclosedQuotedFields() {
        val csv = "Дата,Время,Энергия,Стресс,Настроение,Заметка\\n01.02.2026,09:10,5,2,4,\\\"незакрыто"

        org.junit.Assert.assertThrows(CsvImportException::class.java) {
            MindTrackerCsvImporter.parse(csv.toByteArray(Charsets.UTF_8), "unclosed-quote.csv")
        }
    }

}
