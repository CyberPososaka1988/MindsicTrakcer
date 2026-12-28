package com.mindsictrakcer.app.data.importer

import androidx.room.withTransaction
import com.mindsictrakcer.app.data.db.ImportBatchEntity
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.MoodEntryDao
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import java.time.ZoneId
import java.util.UUID

data class ImportResult(
    val inserted: Int,
    val updated: Int,
    val duplicates: Int,
    val skipped: Int,
    val batchId: String
)

internal enum class MoodCorrectionOutcome {
    UPDATED,
    RETAINED_PREVIOUS_ON_CONFLICT
}

/** A unique-key collision is not proof of event identity; never delete the prior observation. */
internal suspend fun updateCorrectedMoodEntry(
    dao: MoodEntryDao,
    corrected: MoodEntryEntity
): MoodCorrectionOutcome =
    if (dao.update(corrected) > 0) {
        MoodCorrectionOutcome.UPDATED
    } else {
        MoodCorrectionOutcome.RETAINED_PREVIOUS_ON_CONFLICT
    }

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
            val dao = database.moodEntryDao()
            var inserted = 0
            var updated = 0
            var duplicates = 0
            entries.forEach { incoming ->
                val previous = dao.findLatestBySourceFileAndRow(preview.sourceFileName, incoming.sourceRowNumber)
                if (previous != null && previous.occurredAtLocal == incoming.occurredAtLocal) {
                    if (previous.sourceKey == incoming.sourceKey) {
                        duplicates++
                    } else {
                        // The same source file and row still identify the same local observation.
                        // Preserve its original zone because the CSV has no UTC offset metadata.
                        val corrected = incoming.copy(id = previous.id, timeZoneId = previous.timeZoneId)
                        when (updateCorrectedMoodEntry(dao, corrected)) {
                            MoodCorrectionOutcome.UPDATED -> updated++
                            MoodCorrectionOutcome.RETAINED_PREVIOUS_ON_CONFLICT -> duplicates++
                        }
                    }
                } else {
                    // Unknown identity or changed timestamp: keep the existing row and insert
                    // separately rather than risk overwriting a different observation.
                    val result = dao.insertIgnore(listOf(incoming)).single()
                    if (result == -1L) duplicates++ else inserted++
                }
            }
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
                    details = buildList {
                        if (updated > 0) add("Обновлено исправленных строк: $updated")
                        addAll(preview.warnings)
                    }.takeIf { it.isNotEmpty() }?.joinToString("\n")
                )
            )
            ImportResult(inserted, updated, duplicates, preview.skippedRows, batchId)
        }
    }
}
