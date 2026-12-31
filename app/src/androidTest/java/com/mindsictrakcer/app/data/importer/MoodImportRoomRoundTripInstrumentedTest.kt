package com.mindsictrakcer.app.data.importer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindsictrakcer.app.data.db.MindsicDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoodImportRoomRoundTripInstrumentedTest {
    @Test
    fun importReimportAndCorrectionCollisionPreserveExistingObservations() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, MindsicDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val repository = MoodImportRepository(database)
            val initialPreview = preview("5;4;2")
            assertEquals(3, initialPreview.totalDataRows)
            assertEquals(2, initialPreview.acceptedRows.size)
            assertEquals(1, initialPreview.skippedRows)

            val firstImport = repository.import(initialPreview, "Europe/Helsinki")
            assertEquals(2, firstImport.inserted)
            assertEquals(0, firstImport.updated)
            assertEquals(0, firstImport.duplicates)
            assertEquals(1, firstImport.skipped)

            val originalRows = database.moodEntryDao().getAll().associateBy { it.sourceRowNumber }
            assertEquals(2, originalRows.size)
            val originalRow2 = originalRows.getValue(2)
            val originalRow3 = originalRows.getValue(3)

            val repeatedImport = repository.import(initialPreview, "UTC")
            assertEquals(0, repeatedImport.inserted)
            assertEquals(0, repeatedImport.updated)
            assertEquals(2, repeatedImport.duplicates)
            assertEquals(1, repeatedImport.skipped)

            val correctedPreview = preview("6;4;2")
            val correction = repository.import(correctedPreview, "UTC")
            assertEquals(0, correction.inserted)
            assertEquals(1, correction.updated)
            assertEquals(1, correction.duplicates)
            assertEquals(1, correction.skipped)

            val correctedRows = database.moodEntryDao().getAll().associateBy { it.sourceRowNumber }
            val correctedRow2 = correctedRows.getValue(2)
            val correctedRow3 = correctedRows.getValue(3)
            assertEquals(originalRow2.id, correctedRow2.id)
            assertEquals("Europe/Helsinki", correctedRow2.timeZoneId)
            assertEquals(6.0, correctedRow2.mood!!, 0.0)
            assertEquals(originalRow3.id, correctedRow3.id)
            assertEquals(7.0, correctedRow3.mood!!, 0.0)

            // Correcting row 2 to row 3's exact fingerprint must not overwrite or delete
            // either observation when Room's unique source-key index rejects the update.
            val collidingCorrection = repository.import(preview("7;6;1"), "UTC")
            assertEquals(0, collidingCorrection.inserted)
            assertEquals(0, collidingCorrection.updated)
            assertEquals(2, collidingCorrection.duplicates)
            assertEquals(1, collidingCorrection.skipped)

            val finalRows = database.moodEntryDao().getAll().associateBy { it.sourceRowNumber }
            assertEquals(2, finalRows.size)
            assertEquals(originalRow2.id, finalRows.getValue(2).id)
            assertEquals("Europe/Helsinki", finalRows.getValue(2).timeZoneId)
            assertEquals(6.0, finalRows.getValue(2).mood!!, 0.0)
            assertEquals(originalRow3.id, finalRows.getValue(3).id)
            assertEquals(7.0, finalRows.getValue(3).mood!!, 0.0)

            val batches = database.importBatchDao().observeAll().first()
            assertEquals(4, batches.size)
            assertTrue(
                batches.all {
                    it.sourceFileName == "mood.csv" &&
                        it.status == "completed" &&
                        it.totalRows == 3 &&
                        it.acceptedRows == 2 &&
                        it.skippedRows == 1
                }
            )
            assertTrue(batches.any { it.insertedRows == 2 && it.duplicateRows == 0 })
            assertEquals(2, batches.count { it.insertedRows == 0 && it.duplicateRows == 2 })
            assertTrue(
                batches.any {
                    it.insertedRows == 0 &&
                        it.duplicateRows == 1 &&
                        it.details?.contains("Обновлено исправленных строк: 1") == true
                }
            )
        } finally {
            database.close()
        }
    }

    private fun preview(row2Values: String): CsvImportPreview {
        val csv = listOf(
            "Дата;Время;Настроение;Энергия;Стресс",
            "26.12.2026;09:15;$row2Values",
            "26.12.2026;09:15;7;6;1",
            "26.12.2026;10:00;;;;"
        ).joinToString("\n")
        return MindTrackerCsvImporter.parse(
            csv.toByteArray(Charsets.UTF_8),
            fileName = "mood.csv"
        )
    }
}
