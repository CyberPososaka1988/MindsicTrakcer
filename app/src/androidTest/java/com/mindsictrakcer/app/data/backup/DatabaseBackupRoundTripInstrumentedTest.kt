package com.mindsictrakcer.app.data.backup

import android.content.Context
import android.net.Uri
import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.settings.SettingsRepository
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DatabaseBackupRoundTripInstrumentedTest {
    @Test
    fun exportRestorePreservesRowsAndSettingsAndRecoversInterruptedSwap() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testContext = InstrumentationRegistry.getInstrumentation().context
        val backupUri = Uri.parse("content://" + BackupTestProvider.AUTHORITY + "/backup.zip")
        val backupFile = BackupTestProvider.file(testContext)
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")

        try {
            settings.setSyncInterval("12:00:00")
            val database = MindsicDatabase.get(context)
            database.listeningEventDao().insertIgnore(listOf(event("event-a", 1L)))

            DatabaseBackupManager.export(context, database, backupUri)
            assertTrue("Export did not create the provider backup file: ${backupFile.absolutePath}", backupFile.isFile)
            assertTrue("Export created an empty backup archive.", backupFile.length() > 0L)

            database.listeningEventDao().insertIgnore(listOf(event("event-b", 2L)))
            settings.setSyncInterval("06:00:00")

            val sentinel = byteArrayOf(7, 8, 9)
            previousFile.writeBytes(sentinel)
            var refusedRestore: Exception? = null
            try {
                DatabaseBackupManager.restore(context, backupUri)
            } catch (error: Exception) {
                refusedRestore = error
            }
            assertTrue("Restore with an existing rollback file must be refused; actual=${refusedRestore?.javaClass?.name}: ${refusedRestore?.message}", refusedRestore is BackupException)
            assertArrayEquals("Refused restore modified the existing rollback file.", sentinel, previousFile.readBytes())
            assertEquals(
                "Refused restore changed the live database rows.",
                listOf("event-a", "event-b"),
                database.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )

            previousFile.delete()
            val result = DatabaseBackupManager.restore(context, backupUri)
            assertTrue("Restore did not report success: $result", result.restored)

            val restoredDatabase = MindsicDatabase.get(context)
            assertEquals(
                "Database does not contain exactly the expected event.",
                listOf("event-a"),
                restoredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals("Restored sync interval differs from the exported setting.", "12:00:00", settings.syncInterval.first())

            MindsicDatabase.closeForRestore()
            databaseFile.copyTo(previousFile, overwrite = true)
            databaseFile.writeBytes(byteArrayOf(1, 2, 3))

            val recoveredDatabase = MindsicDatabase.get(context)
            assertEquals(
                listOf("event-a"),
                recoveredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertFalse("Startup recovery left the rollback file behind.", previousFile.exists())
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            backupFile.delete()
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
        }
    }

    private fun event(id: String, receivedAt: Long): ListeningEventEntity =
        ListeningEventEntity(
            id = id,
            trackId = id,
            trackTitle = "Track " + id,
            artist = "Test artist",
            album = "Test album",
            genre = null,
            occurredAtEpochMs = null,
            occurredDate = "2026-12-26",
            trackDurationMs = 180_000L,
            playedDurationMs = null,
            source = "yandex",
            receivedAtEpochMs = receivedAt,
            deduplicationKey = id,
            eventTimePrecision = "DAY_ONLY"
        )
}
