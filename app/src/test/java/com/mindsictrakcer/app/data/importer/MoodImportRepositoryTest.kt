package com.mindsictrakcer.app.data.importer

import com.mindsictrakcer.app.data.db.MoodEntryDao
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

class MoodImportRepositoryTest {
    @Test
    fun correctedFingerprintCollisionRetainsPreviousObservationWithoutDeleting() = runBlocking {
        val calls = mutableListOf<String>()
        val dao = Proxy.newProxyInstance(
            MoodEntryDao::class.java.classLoader,
            arrayOf(MoodEntryDao::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "update" -> {
                    calls += "update"
                    0 // Room's OnConflictStrategy.IGNORE reports that no row was updated.
                }
                "deleteById" -> {
                    calls += "deleteById"
                    null
                }
                else -> throw AssertionError("Unexpected DAO call: ${method.name}")
            }
        } as MoodEntryDao

        val corrected = MoodEntryEntity(
            id = "existing-row",
            sourceKey = "corrected-fingerprint-already-used",
            occurredAtLocal = "2026-03-30T02:30",
            timeZoneId = "Europe/Stockholm",
            mood = 6.0,
            energy = 5.0,
            stress = 2.0,
            sourceRowNumber = 4,
            sourceBatchId = "new-batch",
            importedAtEpochMs = 1L
        )

        val outcome = updateCorrectedMoodEntry(dao, corrected)

        assertEquals(MoodCorrectionOutcome.RETAINED_PREVIOUS_ON_CONFLICT, outcome)
        assertEquals(listOf("update"), calls)
    }
}
