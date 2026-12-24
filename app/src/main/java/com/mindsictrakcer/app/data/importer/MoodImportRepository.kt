package com.mindsictrakcer.app.data.importer

import androidx.room.withTransaction
import com.mindsictrakcer.app.data.db.ImportBatchEntity
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.ZoneId
import java.util.UUID

data class ImportResult(
    val inserted: Int,
    val duplicates: Int,
    val skipped: Int,
    val batchId: String
)

class MoodImportRepository(private val database: MindsicDatabase) {
    suspend fun import(preview: CsvImportPreview, timeZoneId: String = ZoneId.systemDefault().id): ImportResult {
        val now = System.currentTimeMillis()
        val batchId = UUID.randomUUID().toString()
        val entries = preview.acceptedRows.map { row ->
            MoodEntryEntity(
                id = UUID.randomUUID().toString(),
                sourceKey = row.sourceKey,
                occurredAtLocal = row.occurredAtLocal.toString(),
                timeZoneId = timeZoneId,
                mood = row.mood,
                energy = row.energy,
                stress = row.stress,
                // The exported file does not describe the scale endpoints.
                moodScaleMin = null,
                moodScaleMax = null,
                energyScaleMin = null,
                energyScaleMax = null,
                stressScaleMin = null,
                stressScaleMax = null,
                sourceRowNumber = row.sourceRowNumber,
                sourceBatchId = batchId,
                importedAtEpochMs = now
            )
        }

        return database.withTransaction {
            val insertedIds = database.moodEntryDao().insertIgnore(entries)
            // Room returns -1 for rows ignored because of a unique-key conflict.
            val inserted = insertedIds.count { it != -1L }
            val duplicates = entries.size - inserted
            database.importBatchDao().insert(
                ImportBatchEntity(
                    id = batchId,
                    sourceFileName = preview.sourceFileName,
                    importedAtEpochMs = now,
                    totalRows = preview.totalDataRows,
                    acceptedRows = entries.size,
                    insertedRows = inserted,
                    duplicateRows = duplicates,
                    skippedRows = preview.skippedRows,
                    status = "completed",
                    details = preview.warnings.takeIf { it.isNotEmpty() }?.joinToString("\n")
                )
            )
            ImportResult(inserted, duplicates, preview.skippedRows, batchId)
        }
    }
}
