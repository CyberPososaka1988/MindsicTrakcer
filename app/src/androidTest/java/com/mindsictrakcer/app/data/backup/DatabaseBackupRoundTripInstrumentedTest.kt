package com.mindsictrakcer.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.mindsictrakcer.app.data.db.ListeningEventEntity
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.settings.SettingsRepository
import com.mindsictrakcer.app.data.settings.DashboardWidget
import com.mindsictrakcer.app.data.settings.DashboardWidgetConfig
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class DatabaseBackupRoundTripInstrumentedTest {
    @Test
    fun validateRestorePreviewsArchiveWithoutReplacingCurrentDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupUri = Uri.parse("content://" + BackupTestProvider.AUTHORITY + "/validate-preview.zip")
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")

        try {
            val backupWidgets = listOf(DashboardWidget.SOURCES, DashboardWidget.LAST_IMPORT)
            val liveWidgets = listOf(DashboardWidget.SUMMARY)
            settings.setSyncInterval("12:00:00")
            settings.setDashboardWidgets(backupWidgets)
            val database = MindsicDatabase.get(context)
            database.listeningEventDao().insertIgnore(listOf(event("backup-row", 1L)))
            DatabaseBackupManager.export(context, database, backupUri)

            database.listeningEventDao().insertIgnore(listOf(event("live-row", 2L)))
            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(liveWidgets)

            val preview = DatabaseBackupManager.validateRestore(context, backupUri)

            assertEquals("Preview returned the wrong SQLite version.", database.openHelper.readableDatabase.version, preview.databaseVersion)
            assertTrue("Preview did not report the archive database size.", preview.databaseSizeBytes > 0L)
            assertEquals(
                "Validation replaced or removed rows in the active database.",
                listOf("backup-row", "live-row"),
                database.listeningEventDao().getForPeriod("2026-12-26", "2026-12-26").map { it.id }.sorted()
            )
            assertEquals("Validation changed the active sync interval.", "06:00:00", settings.syncInterval.first())
            assertEquals("Validation changed the active dashboard settings.", liveWidgets, settings.dashboardWidgets.first())
            assertFalse("Validation created a rollback database.", previousFile.exists())
            assertFalse("Validation staged a replacement in the active database directory.", restoreTempFile.exists())
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json").delete()
            File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp").delete()
            context.contentResolver.delete(backupUri, null, null)
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }

    @Test
    fun exportRestorePreservesRowsAndSettingsAndRecoversInterruptedSwap() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupUri = Uri.parse("content://" + BackupTestProvider.AUTHORITY + "/backup.zip")
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")

        try {
            val exportedDashboardWidgets = listOf(DashboardWidget.SOURCES, DashboardWidget.LAST_IMPORT)
            settings.setSyncInterval("12:00:00")
            settings.setDashboardWidgets(exportedDashboardWidgets)
            val database = MindsicDatabase.get(context)
            database.listeningEventDao().insertIgnore(listOf(event("event-a", 1L)))

            DatabaseBackupManager.export(context, database, backupUri)
            val exportedArchive = context.contentResolver.openInputStream(backupUri)?.use { it.readBytes() }
            assertTrue("Export did not make the backup archive readable through its destination URI.", exportedArchive != null)
            assertTrue("Export created an empty backup archive.", exportedArchive?.isNotEmpty() == true)

            database.listeningEventDao().insertIgnore(listOf(event("event-b", 2L)))
            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))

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
            assertEquals("Refused restore changed dashboard settings.", listOf(DashboardWidget.SUMMARY), settings.dashboardWidgets.first())
            assertEquals(
                "Refused restore changed the live database rows.",
                listOf("event-a", "event-b"),
                database.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )

            val originalArchive = requireNotNull(exportedArchive)
            val corruptedArchive = ByteArrayOutputStream()
            ZipInputStream(ByteArrayInputStream(originalArchive)).use { sourceZip ->
                ZipOutputStream(corruptedArchive).use { targetZip ->
                    while (true) {
                        val entry = sourceZip.nextEntry ?: break
                        val entryBytes = sourceZip.readBytes()
                        targetZip.putNextEntry(ZipEntry(entry.name))
                        if (entry.name == "mindsic.db") {
                            val corruptedBytes = entryBytes.copyOf()
                            corruptedBytes[0] = (corruptedBytes[0].toInt() xor 0x01).toByte()
                            targetZip.write(corruptedBytes)
                        } else {
                            targetZip.write(entryBytes)
                        }
                        targetZip.closeEntry()
                        sourceZip.closeEntry()
                    }
                }
            }
            context.contentResolver.openOutputStream(backupUri, "w")?.use {
                it.write(corruptedArchive.toByteArray())
            } ?: error("Unable to replace the test archive with its corrupted copy.")

            var refusedCorruptedRestore: Exception? = null
            try {
                DatabaseBackupManager.restore(context, backupUri)
            } catch (error: Exception) {
                refusedCorruptedRestore = error
            }
            assertTrue(
                "Restore accepted a database payload whose SHA-256 differs from the manifest.",
                refusedCorruptedRestore is BackupException
            )
            assertArrayEquals("Rejected restore modified the existing rollback file.", sentinel, previousFile.readBytes())
            assertEquals("Rejected restore changed dashboard settings.", listOf(DashboardWidget.SUMMARY), settings.dashboardWidgets.first())
            assertEquals(
                "Rejected restore changed the live database rows.",
                listOf("event-a", "event-b"),
                database.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )

            previousFile.delete()
            context.contentResolver.openOutputStream(backupUri, "w")?.use {
                it.write(originalArchive)
            } ?: error("Unable to restore the original test archive.")
            // A prior interrupted restore may leave a partial replacement and SQLite sidecars.
            restoreTempFile.writeBytes(byteArrayOf(1, 2, 3))
            listOf("-wal", "-shm", "-journal").forEach { suffix ->
                File(restoreTempFile.path + suffix).writeBytes(byteArrayOf(4, 5, 6))
            }
            val result = DatabaseBackupManager.restore(context, backupUri)
            assertTrue("Restore did not report success: $result", result.restored)
            assertFalse("Restore left an abandoned replacement temp file behind.", restoreTempFile.exists())
            listOf("-wal", "-shm", "-journal").forEach { suffix ->
                assertFalse("Restore left an abandoned replacement sidecar behind: $suffix", File(restoreTempFile.path + suffix).exists())
            }

            val restoredDatabase = MindsicDatabase.get(context)
            assertEquals(
                "Database does not contain exactly the expected event.",
                listOf("event-a"),
                restoredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals("Restored sync interval differs from the exported setting.", "12:00:00", settings.syncInterval.first())
            assertEquals("Restored dashboard widgets differ from the exported configuration.", exportedDashboardWidgets, settings.dashboardWidgets.first())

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

            // Simulate a crash after the replacement file was installed: SQLite can
            // read it, but Room rejects its schema. Startup must then restore .previous.
            MindsicDatabase.closeForRestore()
            databaseFile.copyTo(previousFile, overwrite = true)
            assertTrue("Could not remove the replacement database before creating the incompatible fixture.", databaseFile.delete())
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            SQLiteDatabase.openOrCreateDatabase(databaseFile.absolutePath, null).use { incompatible ->
                incompatible.version = 2
                incompatible.execSQL("CREATE TABLE incompatible_placeholder (id INTEGER PRIMARY KEY)")
            }

            val schemaRecoveredDatabase = MindsicDatabase.get(context)
            assertEquals(
                "Room schema rejection did not restore the previous database.",
                listOf("event-a"),
                schemaRecoveredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertFalse("Schema-rejection recovery left the rollback file behind.", previousFile.exists())

            // Simulate process death after Room validated the replacement but before the
            // backup-owned DataStore preferences were committed.
            MindsicDatabase.closeForRestore()
            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))
            databaseFile.copyTo(previousFile, overwrite = true)
            DatabaseBackupManager.stageRestoreRecovery(
                context,
                syncInterval = "12:00:00",
                dashboardWidgets = exportedDashboardWidgets,
                databaseExistedBeforeRestore = true
            )

            val settingsRecoveredDatabase = MindsicDatabase.get(context)
            assertEquals(
                "Pending restore recovery changed database rows.",
                listOf("event-a"),
                settingsRecoveredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals(
                "Startup did not replay the interrupted backup settings transaction.",
                "12:00:00",
                settings.syncInterval.first()
            )
            assertEquals(
                "Startup did not restore the interrupted dashboard configuration.",
                exportedDashboardWidgets,
                settings.dashboardWidgets.first()
            )
            assertFalse("Settings recovery left the rollback database behind.", previousFile.exists())
            assertFalse(
                "Settings recovery left its durable marker behind.",
                File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json").exists()
            )
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json").delete()
            File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp").delete()
            context.contentResolver.delete(backupUri, null, null)
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }

    @Test
    fun recoveryDiscardsPreSwapMarkerAndCompletesFreshInstallMarker() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")
        val markerFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json")
        val markerTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp")

        try {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            markerFile.delete()
            markerTempFile.delete()

            val database = MindsicDatabase.get(context)
            database.listeningEventDao().insertIgnore(listOf(event("event-pre-swap", 1L)))
            MindsicDatabase.closeForRestore()

            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))
            DatabaseBackupManager.stageRestoreRecovery(
                context,
                syncInterval = "12:00:00",
                dashboardWidgets = listOf(DashboardWidget.SOURCES),
                databaseExistedBeforeRestore = true
            )

            val preSwapRecoveredDatabase = MindsicDatabase.get(context)
            assertEquals(
                "A marker written before the database swap must not apply backup settings.",
                "06:00:00",
                settings.syncInterval.first()
            )
            assertEquals(
                "A pre-swap interruption must preserve the current dashboard configuration.",
                listOf(DashboardWidget.SUMMARY),
                settings.dashboardWidgets.first()
            )
            assertFalse("A marker from an operation that never swapped the database must be discarded.", markerFile.exists())
            assertEquals(
                listOf("event-pre-swap"),
                preSwapRecoveredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )

            MindsicDatabase.closeForRestore()
            DatabaseBackupManager.stageRestoreRecovery(
                context,
                syncInterval = "12:00:00",
                dashboardWidgets = listOf(DashboardWidget.SOURCES),
                databaseExistedBeforeRestore = false
            )

            val freshInstallRecoveredDatabase = MindsicDatabase.get(context)
            assertEquals(
                "A fresh-install restore marker must be replayed after the replacement DB is installed.",
                "12:00:00",
                settings.syncInterval.first()
            )
            assertEquals(
                listOf(DashboardWidget.SOURCES),
                settings.dashboardWidgets.first()
            )
            assertEquals(
                listOf("event-pre-swap"),
                freshInstallRecoveredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertFalse("Fresh-install recovery left its marker behind.", markerFile.exists())
            assertFalse("Fresh-install recovery left a rollback file behind.", previousFile.exists())

            // A process death while the marker is still being written must not apply
            // backup preferences to the pre-restore database.
            MindsicDatabase.closeForRestore()
            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))
            markerTempFile.writeText("{")
            restoreTempFile.writeBytes(byteArrayOf(1, 2, 3))
            listOf("-wal", "-shm", "-journal").forEach { suffix ->
                File(restoreTempFile.path + suffix).writeBytes(byteArrayOf(4, 5, 6))
            }
            val partialMarkerDatabase = MindsicDatabase.get(context)
            assertFalse("An incomplete temporary marker must be discarded on startup.", markerTempFile.exists())
            assertFalse("An abandoned replacement temp file must be discarded on startup.", restoreTempFile.exists())
            listOf("-wal", "-shm", "-journal").forEach { suffix ->
                assertFalse("Startup left an abandoned replacement sidecar behind: $suffix", File(restoreTempFile.path + suffix).exists())
            }
            assertEquals("A partial marker must not apply backup settings.", "06:00:00", settings.syncInterval.first())
            assertEquals(listOf(DashboardWidget.SUMMARY), settings.dashboardWidgets.first())
            assertEquals(
                listOf("event-pre-swap"),
                partialMarkerDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )

            // A malformed durable marker must cause a safe rollback to .previous.
            MindsicDatabase.closeForRestore()
            databaseFile.copyTo(previousFile, overwrite = true)
            markerFile.writeText(
                """{"version":1,"syncInterval":"invalid","databaseExistedBeforeRestore":true,"dashboardWidgets":null}"""
            )
            val invalidMarkerRecoveredDatabase = MindsicDatabase.get(context)
            assertEquals("Invalid marker recovery must not apply untrusted settings.", "06:00:00", settings.syncInterval.first())
            assertEquals(listOf(DashboardWidget.SUMMARY), settings.dashboardWidgets.first())
            assertEquals(
                listOf("event-pre-swap"),
                invalidMarkerRecoveredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertFalse("Invalid marker recovery did not remove the rollback file.", previousFile.exists())
            assertFalse("Invalid marker recovery did not remove the invalid marker.", markerFile.exists())
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            markerFile.delete()
            markerTempFile.delete()
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }

    @Test
    fun recoveryRollsBackWhenProcessStopsBetweenDatabaseRenames() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")
        val markerFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json")
        val markerTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp")

        try {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            markerFile.delete()
            markerTempFile.delete()

            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))
            val originalDatabase = MindsicDatabase.get(context)
            originalDatabase.listeningEventDao().insertIgnore(listOf(event("event-before-swap", 1L)))
            MindsicDatabase.closeForRestore()

            // Model process death after current -> .previous, but before
            // restore.tmp -> current. The replacement temp file is deliberately
            // incomplete; recovery must prefer the intact previous database.
            assertTrue("Could not preserve the original database as the rollback file.",
                databaseFile.copyTo(previousFile, overwrite = true).exists())
            assertTrue("Could not remove the live database after preserving rollback.",
                databaseFile.delete())
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            restoreTempFile.writeBytes(byteArrayOf(1, 2, 3))
            DatabaseBackupManager.stageRestoreRecovery(
                context,
                syncInterval = "12:00:00",
                dashboardWidgets = listOf(DashboardWidget.SOURCES),
                databaseExistedBeforeRestore = true
            )

            val recovered = MindsicDatabase.get(context)
            assertEquals(
                "Recovery between the two renames did not preserve the original rows.",
                listOf("event-before-swap"),
                recovered.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals("A pre-install crash must not apply backup preferences.",
                "06:00:00", settings.syncInterval.first())
            assertEquals("A pre-install crash must preserve the current dashboard configuration.",
                listOf(DashboardWidget.SUMMARY), settings.dashboardWidgets.first())
            assertFalse("Recovery left the rollback database behind.", previousFile.exists())
            assertFalse("Recovery left the incomplete replacement temp file behind.", restoreTempFile.exists())
            assertFalse("Recovery left the pre-swap settings marker behind.", markerFile.exists())
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            markerFile.delete()
            markerTempFile.delete()
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }

    @Test
    fun recoveryRestartsWhenRollbackCopyWasInterrupted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")
        val markerFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json")
        val markerTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp")

        try {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            markerFile.delete()
            markerTempFile.delete()

            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))
            val originalDatabase = MindsicDatabase.get(context)
            originalDatabase.listeningEventDao().insertIgnore(listOf(event("event-before-rollback-copy", 1L)))
            MindsicDatabase.closeForRestore()

            assertTrue(
                "Could not preserve the original database as the rollback file.",
                databaseFile.copyTo(previousFile, overwrite = true).exists()
            )
            // Model process death while the rollback file is being copied back:
            // the active path exists but contains only an incomplete database.
            databaseFile.writeBytes(byteArrayOf(1, 2, 3))
            DatabaseBackupManager.stageRestoreRecovery(
                context,
                syncInterval = "12:00:00",
                dashboardWidgets = listOf(DashboardWidget.SOURCES),
                databaseExistedBeforeRestore = true
            )

            val recovered = MindsicDatabase.get(context)
            assertEquals(
                "Recovery did not retry from the intact rollback file after an interrupted copy.",
                listOf("event-before-rollback-copy"),
                recovered.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals(
                "A failed replacement must not apply backup preferences.",
                "06:00:00",
                settings.syncInterval.first()
            )
            assertEquals(
                listOf(DashboardWidget.SUMMARY),
                settings.dashboardWidgets.first()
            )
            assertFalse("Recovery left the rollback database behind.", previousFile.exists())
            assertFalse("Recovery left the settings marker behind.", markerFile.exists())
            assertFalse("Recovery left the replacement temp file behind.", restoreTempFile.exists())
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            markerFile.delete()
            markerTempFile.delete()
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }

    @Test
    fun restoreOnFreshInstallRestoresRowsAndSettings() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupUri = Uri.parse("content://" + BackupTestProvider.AUTHORITY + "/fresh-install-backup.zip")
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")
        val markerFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json")
        val markerTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp")
        val expectedWidgets = listOf(DashboardWidget.SOURCES, DashboardWidget.LAST_IMPORT)

        try {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            markerFile.delete()
            markerTempFile.delete()

            settings.setSyncInterval("12:00:00")
            settings.setDashboardWidgets(expectedWidgets)
            val sourceDatabase = MindsicDatabase.get(context)
            sourceDatabase.listeningEventDao().insertIgnore(listOf(event("fresh-install-event", 1L)))
            DatabaseBackupManager.export(context, sourceDatabase, backupUri)
            MindsicDatabase.closeForRestore()

            assertTrue("Fresh-install fixture still has a live database file.", databaseFile.delete())
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            settings.setSyncInterval("06:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))

            val result = DatabaseBackupManager.restore(context, backupUri)
            assertTrue("Restore on a fresh installation did not succeed: $result", result.restored)
            val restoredDatabase = MindsicDatabase.get(context)
            assertEquals(
                listOf("fresh-install-event"),
                restoredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals("Fresh-install restore did not apply the archived sync interval.", "12:00:00", settings.syncInterval.first())
            assertEquals("Fresh-install restore did not apply the archived dashboard configuration.", expectedWidgets, settings.dashboardWidgets.first())
            assertFalse("Fresh-install restore left a rollback database behind.", previousFile.exists())
            assertFalse("Fresh-install restore left its replacement temp file behind.", restoreTempFile.exists())
            assertFalse("Fresh-install restore left its settings marker behind.", markerFile.exists())
            assertFalse("Fresh-install restore left a temporary settings marker behind.", markerTempFile.exists())
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            markerFile.delete()
            markerTempFile.delete()
            context.contentResolver.delete(backupUri, null, null)
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }

    @Test
    fun recoveryRepeatsSettingsCommitAfterInterruption() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")
        val markerFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json")
        val markerTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp")
        val expectedWidgets = listOf(DashboardWidget.SOURCES, DashboardWidget.LAST_IMPORT)

        try {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            markerFile.delete()
            markerTempFile.delete()

            val originalDatabase = MindsicDatabase.get(context)
            originalDatabase.listeningEventDao().insertIgnore(listOf(event("settings-commit-event", 1L)))
            MindsicDatabase.closeForRestore()

            // Model process death after the DataStore edit succeeded but before
            // .previous and the durable marker were cleaned up.
            databaseFile.copyTo(previousFile, overwrite = true)
            settings.setSyncInterval("12:00:00")
            settings.setDashboardWidgets(expectedWidgets)
            DatabaseBackupManager.stageRestoreRecovery(
                context,
                syncInterval = "12:00:00",
                dashboardWidgets = expectedWidgets,
                databaseExistedBeforeRestore = true
            )

            val recoveredDatabase = MindsicDatabase.get(context)
            assertEquals(
                listOf("settings-commit-event"),
                recoveredDatabase.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals("Recovery did not preserve the already-committed sync interval.", "12:00:00", settings.syncInterval.first())
            assertEquals("Recovery did not preserve the already-committed dashboard configuration.", expectedWidgets, settings.dashboardWidgets.first())
            assertFalse("Idempotent recovery left the rollback database behind.", previousFile.exists())
            assertFalse("Idempotent recovery left the durable settings marker behind.", markerFile.exists())
        } finally {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            File(databaseFile.path + "-wal").delete()
            File(databaseFile.path + "-shm").delete()
            previousFile.delete()
            restoreTempFile.delete()
            File(restoreTempFile.path + "-wal").delete()
            File(restoreTempFile.path + "-shm").delete()
            markerFile.delete()
            markerTempFile.delete()
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }



    @Test
    fun backupRestoresIntoAnIndependentApplicationDataSandbox() = runBlocking {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val sandboxRoot = File(baseContext.cacheDir, "restore-sandboxes-" + UUID.randomUUID())
        val sourceContext = IsolatedBackupContext(baseContext, File(sandboxRoot, "source"))
        val targetContext = IsolatedBackupContext(baseContext, File(sandboxRoot, "target"))
        val backupUri = Uri.parse("content://" + BackupTestProvider.AUTHORITY + "/independent-sandbox.zip")
        val sourceSettings = SettingsRepository(sourceContext)
        val targetSettings = SettingsRepository(targetContext)
        val sourceDatabaseFile = sourceContext.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val targetDatabaseFile = targetContext.getDatabasePath(MindsicDatabase.DATABASE_NAME)

        try {
            sourceSettings.setSyncInterval("12:00:00")
            sourceSettings.setDashboardWidgets(listOf(DashboardWidget.SOURCES))
            val sourceDatabase = MindsicDatabase.get(sourceContext)
            sourceDatabase.listeningEventDao().insertIgnore(listOf(event("portable-event", 1L)))
            DatabaseBackupManager.export(sourceContext, sourceDatabase, backupUri)
            assertTrue("Source installation did not retain its database file.", sourceDatabaseFile.isFile)

            MindsicDatabase.closeForRestore()
            targetSettings.setSyncInterval("06:00:00")
            targetSettings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))
            val targetDatabase = MindsicDatabase.get(targetContext)
            targetDatabase.listeningEventDao().insertIgnore(listOf(event("target-only-event", 2L)))
            assertTrue(
                "The source and target contexts must use independent database paths.",
                sourceDatabaseFile.absolutePath != targetDatabaseFile.absolutePath
            )

            DatabaseBackupManager.restore(targetContext, backupUri)
            val restoredTarget = MindsicDatabase.get(targetContext)
            assertEquals(
                listOf("portable-event"),
                restoredTarget.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
            assertEquals("12:00:00", targetSettings.syncInterval.first())
            assertEquals(listOf(DashboardWidget.SOURCES), targetSettings.dashboardWidgets.first())
            assertTrue("Restoring the target sandbox modified the source database file.", sourceDatabaseFile.isFile)
            assertFalse(
                "The target sandbox retained a rollback database after successful restore.",
                File(targetDatabaseFile.parentFile, MindsicDatabase.DATABASE_NAME + ".previous").exists()
            )

            MindsicDatabase.closeForRestore()
            val sourceReopened = MindsicDatabase.get(sourceContext)
            assertEquals(
                listOf("portable-event"),
                sourceReopened.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
            )
        } finally {
            MindsicDatabase.closeForRestore()
            sourceContext.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            targetContext.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            sandboxRoot.deleteRecursively()
            baseContext.contentResolver.delete(backupUri, null, null)
        }
    }

    @Test
    fun restoreRecoversFromInjectedProcessDeathAtEveryDurableSwapBoundary() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupUri = Uri.parse("content://" + BackupTestProvider.AUTHORITY + "/fault-injection-backup.zip")
        val settings = SettingsRepository(context)
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val databaseDirectory = databaseFile.parentFile ?: error("Database directory is unavailable.")
        val previousFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".previous")
        val restoreTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore.tmp")
        val markerFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.json")
        val markerTempFile = File(databaseDirectory, MindsicDatabase.DATABASE_NAME + ".restore-settings.tmp")
        val stages = listOf(
            RestoreStage.AFTER_RECOVERY_MARKER_STAGED,
            RestoreStage.AFTER_CURRENT_MOVED_TO_PREVIOUS,
            RestoreStage.AFTER_REPLACEMENT_INSTALLED,
            RestoreStage.AFTER_ROOM_VALIDATED,
            RestoreStage.AFTER_SETTINGS_APPLIED
        )

        fun clearDatabaseState() {
            MindsicDatabase.closeForRestore()
            context.deleteDatabase(MindsicDatabase.DATABASE_NAME)
            if (databaseFile.exists()) databaseFile.delete()
            listOf(
                File(databaseFile.path + "-wal"),
                File(databaseFile.path + "-shm"),
                File(databaseFile.path + "-journal"),
                previousFile,
                restoreTempFile,
                File(restoreTempFile.path + "-wal"),
                File(restoreTempFile.path + "-shm"),
                File(restoreTempFile.path + "-journal"),
                markerFile,
                markerTempFile
            ).forEach { file ->
                if (file.exists()) file.delete()
            }
        }

        try {
            clearDatabaseState()
            settings.setSyncInterval("12:00:00")
            settings.setDashboardWidgets(listOf(DashboardWidget.SOURCES))
            val backupDatabase = MindsicDatabase.get(context)
            backupDatabase.listeningEventDao().insertIgnore(listOf(event("backup-event", 1L)))
            DatabaseBackupManager.export(context, backupDatabase, backupUri)
            clearDatabaseState()

            stages.forEachIndexed { index, stage ->
                clearDatabaseState()
                settings.setSyncInterval("06:00:00")
                settings.setDashboardWidgets(listOf(DashboardWidget.SUMMARY))
                val liveDatabase = MindsicDatabase.get(context)
                liveDatabase.listeningEventDao().insertIgnore(listOf(event("live-event-$index", 2L)))

                var crashInjected = false
                try {
                    DatabaseBackupManager.restoreWithObserver(context, backupUri) { reached ->
                        if (reached == stage) {
                            crashInjected = true
                            throw SimulatedProcessDeath()
                        }
                    }
                } catch (_: SimulatedProcessDeath) {
                    // Error deliberately bypasses restore's ordinary Exception rollback path.
                }
                assertTrue("Restore did not reach interruption boundary $stage.", crashInjected)

                // A new Room singleton models a fresh process opening the on-disk recovery state.
                MindsicDatabase.closeForRestore()
                val recovered = MindsicDatabase.get(context)
                val restoredIds = recovered.listeningEventDao()
                    .getForPeriod("2026-12-26", "2026-12-26")
                    .map { it.id }
                val replacementWasInstalled = stage in listOf(
                    RestoreStage.AFTER_REPLACEMENT_INSTALLED,
                    RestoreStage.AFTER_ROOM_VALIDATED,
                    RestoreStage.AFTER_SETTINGS_APPLIED
                )
                assertEquals(
                    "Recovery selected the wrong database after $stage.",
                    listOf(if (replacementWasInstalled) "backup-event" else "live-event-$index"),
                    restoredIds
                )
                assertEquals(
                    "Recovery applied the wrong sync interval after $stage.",
                    if (replacementWasInstalled) "12:00:00" else "06:00:00",
                    settings.syncInterval.first()
                )
                assertEquals(
                    "Recovery applied the wrong dashboard configuration after $stage.",
                    if (replacementWasInstalled) listOf(DashboardWidget.SOURCES) else listOf(DashboardWidget.SUMMARY),
                    settings.dashboardWidgets.first()
                )
                assertFalse("Recovery left the rollback database after $stage.", previousFile.exists())
                assertFalse("Recovery left the replacement temp file after $stage.", restoreTempFile.exists())
                assertFalse("Recovery left the durable marker after $stage.", markerFile.exists())
                assertFalse("Recovery left the temporary marker after $stage.", markerTempFile.exists())
            }
        } finally {
            clearDatabaseState()
            context.contentResolver.delete(backupUri, null, null)
            settings.setSyncInterval(SettingsRepository.DEFAULT_SYNC_INTERVAL)
            settings.setDashboardWidgets(DashboardWidgetConfig.DEFAULTS)
        }
    }

    private class SimulatedProcessDeath : Error()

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


private class IsolatedBackupContext(
    base: Context,
    private val sandboxRoot: File
) : ContextWrapper(base) {
    override fun getApplicationContext(): Context = this

    override fun getDatabasePath(name: String): File {
        val directory = ensureDirectory("databases")
        return File(directory, name)
    }

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?
    ): SQLiteDatabase = SQLiteDatabase.openDatabase(
        getDatabasePath(name).absolutePath,
        factory,
        SQLiteDatabase.CREATE_IF_NECESSARY
    )

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?,
        errorHandler: DatabaseErrorHandler?
    ): SQLiteDatabase = SQLiteDatabase.openDatabase(
        getDatabasePath(name).absolutePath,
        factory,
        SQLiteDatabase.CREATE_IF_NECESSARY,
        errorHandler
    )

    override fun deleteDatabase(name: String): Boolean {
        val database = getDatabasePath(name)
        return listOf(
            database,
            File(database.path + "-wal"),
            File(database.path + "-shm"),
            File(database.path + "-journal")
        ).all { file -> !file.exists() || file.delete() }
    }

    override fun getFilesDir(): File = ensureDirectory("files")

    override fun getCacheDir(): File = ensureDirectory("cache")

    override fun getNoBackupFilesDir(): File = ensureDirectory("no-backup")

    override fun getDir(name: String, mode: Int): File = ensureDirectory(name)

    private fun ensureDirectory(name: String): File {
        val directory = File(sandboxRoot, name)
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Could not create isolated app directory: $directory")
        }
        return directory
    }
}
