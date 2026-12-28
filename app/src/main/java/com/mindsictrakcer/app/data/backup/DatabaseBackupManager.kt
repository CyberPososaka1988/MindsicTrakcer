package com.mindsictrakcer.app.data.backup

import android.content.Context
import android.os.Build
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.mindsictrakcer.app.data.db.MindsicDatabase
import androidx.room.withTransaction
import com.mindsictrakcer.app.data.importer.SyncInterval
import com.mindsictrakcer.app.data.settings.SettingsRepository
import com.mindsictrakcer.app.data.settings.DashboardWidgetConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.UUID

class BackupException(message: String) : Exception(message)

data class BackupRestoreResult(val backupDatabaseVersion: Int, val restored: Boolean)

data class BackupRestorePreview(
    val databaseVersion: Int,
    val databaseSizeBytes: Long
)

/** Deterministic interruption points used by instrumentation tests; production restore has no observer. */
internal enum class RestoreStage {
    AFTER_RECOVERY_MARKER_STAGED,
    AFTER_CURRENT_MOVED_TO_PREVIOUS,
    AFTER_REPLACEMENT_INSTALLED,
    AFTER_ROOM_VALIDATED,
    AFTER_SETTINGS_APPLIED
}

/** A database-level archive includes every normalized table and stays independent of app UI. */
object DatabaseBackupManager {
    private const val FORMAT_VERSION = 1
    private const val DATABASE_ENTRY = "mindsic.db"
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val MAX_DATABASE_BYTES = 512L * 1024L * 1024L
    private const val RESTORE_MARKER_VERSION = 1
    private const val RESTORE_MARKER_NAME = "${MindsicDatabase.DATABASE_NAME}.restore-settings.json"
    private const val RESTORE_MARKER_TEMP_NAME = "${MindsicDatabase.DATABASE_NAME}.restore-settings.tmp"

    suspend fun export(context: Context, database: MindsicDatabase, destination: Uri) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        if (!databaseFile.isFile) throw BackupException("Файл локальной базы не найден.")

        // Android 10+ ships SQLite with VACUUM INTO support. It creates a transactionally
        // consistent snapshot even while the live database remains open for app operations.
        // Older Android versions retain the WAL-checkpoint fallback for API 26–28.
        val snapshotFile = File(databaseFile.parentFile, "mindsic-backup-${UUID.randomUUID()}.db")
        val bytes = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val escapedPath = snapshotFile.absolutePath.replace("'", "''")
                database.openHelper.writableDatabase.execSQL("VACUUM INTO '$escapedPath'")
                readSnapshotBounded(snapshotFile, MAX_DATABASE_BYTES)
            } else {
                snapshotLegacyDatabase(database, databaseFile, snapshotFile)
            }
        } catch (error: Exception) {
            throw BackupException("Не удалось получить согласованный снимок базы: ${error.message ?: "ошибка SQLite"}.")
        } finally {
            snapshotFile.delete()
        }
        val settings = SettingsRepository(context)
        val syncInterval = settings.syncInterval.first()
        val dashboardWidgets = DashboardWidgetConfig.encode(settings.dashboardWidgets.first())
        val manifest = JSONObject()
            .put("formatVersion", FORMAT_VERSION)
            .put("databaseVersion", database.openHelper.readableDatabase.version)
            .put("createdAtEpochMs", System.currentTimeMillis())
            .put("databaseEntry", DATABASE_ENTRY)
            .put("syncInterval", syncInterval)
            .put("dashboardWidgets", dashboardWidgets)
            .put("sha256", sha256(bytes))
            .toString()

        resolver.openOutputStream(destination, "w")?.use { raw ->
            ZipOutputStream(raw).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                zip.write(manifest.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(DATABASE_ENTRY))
                zip.write(bytes)
                zip.closeEntry()
            }
        } ?: throw BackupException("Не удалось открыть файл назначения для записи.")
    }

    /**
     * API 26–28 may not support VACUUM INTO. Capture the database and its WAL while a
     * Room write transaction holds SQLite's writer lock, then merge the copied WAL into
     * the private snapshot. Copying only the live main file after a checkpoint could miss
     * commits written to WAL between checkpoint completion and file read.
     */
    private suspend fun snapshotLegacyDatabase(
        database: MindsicDatabase,
        databaseFile: File,
        snapshotFile: File
    ): ByteArray {
        val sourceWal = File(databaseFile.path + "-wal")
        val snapshotWal = File(snapshotFile.path + "-wal")
        val snapshotShm = File(snapshotFile.path + "-shm")

        try {
            database.withTransaction {
                // Keep the read cursor open during both file copies. Its WAL end mark
                // prevents a concurrent checkpoint from advancing the main-file snapshot
                // past the point represented by the copied WAL.
                database.openHelper.writableDatabase
                    .query("SELECT COUNT(*) FROM sqlite_master").use { snapshotCursor ->
                        if (!snapshotCursor.moveToFirst()) {
                            throw BackupException("Не удалось зафиксировать SQLite snapshot перед копированием.")
                        }
                        databaseFile.inputStream().buffered().use { input ->
                            snapshotFile.outputStream().buffered().use { output ->
                                input.copyTo(output)
                            }
                        }
                        if (sourceWal.isFile) {
                            sourceWal.inputStream().buffered().use { input ->
                                snapshotWal.outputStream().buffered().use { output ->
                                    input.copyTo(output)
                                }
                            }
                        }
                    }
            }

            SQLiteDatabase.openDatabase(
                snapshotFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE
            ).use { snapshot ->
                snapshot.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
                    if (!cursor.moveToFirst()) {
                        throw BackupException("Не удалось получить результат объединения WAL во временном снимке базы.")
                    }
                    val busy = cursor.getInt(0)
                    val logFrames = cursor.getInt(1)
                    val checkpointedFrames = cursor.getInt(2)
                    if (busy != 0 || (logFrames >= 0 && checkpointedFrames < logFrames)) {
                        throw BackupException("Не все WAL-записи удалось объединить во временном снимке базы.")
                    }
                }
                snapshot.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                        throw BackupException("Снимок базы после объединения WAL не прошёл проверку целостности.")
                    }
                }
            }
            // After a successful TRUNCATE checkpoint and closing the last snapshot
            // connection, only an empty WAL header may remain. Do not silently drop frames.
            if (snapshotWal.isFile && snapshotWal.length() > 32L) {
                throw BackupException("Во временном снимке остались WAL-записи после checkpoint.")
            }

            return readSnapshotBounded(snapshotFile, MAX_DATABASE_BYTES)
        } finally {
            snapshotWal.delete()
            snapshotShm.delete()
        }
    }

    internal fun readSnapshotBounded(file: File, maxBytes: Long): ByteArray {
        require(maxBytes > 0) { "Maximum snapshot size must be positive." }
        if (!file.isFile) throw BackupException("Файл снимка базы не найден.")
        val expectedSize = file.length()
        if (expectedSize <= 0L || expectedSize > maxBytes) {
            throw BackupException("Размер снимка базы превышает допустимый предел или файл пуст.")
        }

        val bytes = file.readBytes()
        if (bytes.size.toLong() != expectedSize || bytes.size.toLong() > maxBytes) {
            throw BackupException("Размер снимка базы изменился во время чтения или превысил допустимый предел.")
        }
        return bytes
    }

    /**
     * Validates an archive without touching the active database or restore-recovery files.
     * The UI must obtain this preview before asking for explicit restore confirmation.
     * restore() validates the URI again after confirmation before it starts the database swap.
     */
    suspend fun validateRestore(context: Context, source: Uri): BackupRestorePreview =
        withContext(Dispatchers.IO) {
            val manifestBytes = ByteArrayOutputStream()
            val dbBytes = ByteArrayOutputStream()
            var foundManifest = false
            var foundDb = false

            context.contentResolver.openInputStream(source)?.use { raw ->
                ZipInputStream(raw).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        when (entry.name) {
                            MANIFEST_ENTRY -> {
                                if (foundManifest) throw BackupException("В архиве повторяется манифест.")
                                copyBounded(zip, manifestBytes, 64 * 1024)
                                foundManifest = true
                            }
                            DATABASE_ENTRY -> {
                                if (foundDb) throw BackupException("В архиве повторяется файл базы.")
                                copyBounded(zip, dbBytes, MAX_DATABASE_BYTES)
                                foundDb = true
                            }
                            else -> throw BackupException("В архиве обнаружен неизвестный элемент: ${entry.name}.")
                        }
                        zip.closeEntry()
                    }
                }
            } ?: throw BackupException("Не удалось открыть резервную копию.")

            if (!foundManifest || !foundDb) {
                throw BackupException("В архиве отсутствуют обязательные файлы.")
            }
            val manifest = runCatching {
                JSONObject(manifestBytes.toByteArray().toString(Charsets.UTF_8))
            }.getOrElse {
                throw BackupException("Повреждён манифест резервной копии.")
            }
            val formatVersion = manifest.optInt("formatVersion", -1)
            if (formatVersion != FORMAT_VERSION) {
                throw BackupException("Неподдерживаемая версия резервной копии: $formatVersion.")
            }
            val bytes = dbBytes.toByteArray()
            if (bytes.isEmpty() || bytes.size.toLong() > MAX_DATABASE_BYTES) {
                throw BackupException("Недопустимый размер файла базы.")
            }
            if (!constantTimeEquals(manifest.optString("sha256"), sha256(bytes))) {
                throw BackupException("Контрольная сумма базы не совпадает. Восстановление отменено.")
            }

            val databaseFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
            val databaseDirectory = databaseFile.parentFile
                ?: throw BackupException("Не удалось определить каталог базы данных.")
            val previousFile = File(databaseDirectory, "${MindsicDatabase.DATABASE_NAME}.previous")
            if (previousFile.exists()) {
                throw BackupException(
                    "Обнаружен rollback-файл незавершённого восстановления. Сначала завершите проверку предыдущей базы."
                )
            }

            val validationFile = File(context.cacheDir, "mindsic-restore-validation-${UUID.randomUUID()}.db")
            val databaseVersion = try {
                validationFile.writeBytes(bytes)
                validateSqlite(validationFile)
            } finally {
                validationFile.delete()
                restoreTemporarySidecars(validationFile).forEach { it.delete() }
            }
            if (databaseVersion !in 1..2) {
                throw BackupException("Неподдерживаемая версия базы в резервной копии: DB $databaseVersion. Поддерживаются DB 1–2.")
            }
            if (manifest.optInt("databaseVersion", -1) != databaseVersion) {
                throw BackupException("Версия базы не совпадает с манифестом резервной копии.")
            }

            val manifestSyncInterval = manifest.optString("syncInterval")
                .takeIf { it.isNotBlank() && it != "null" }
            val restoredSyncInterval = manifestSyncInterval
                ?: SettingsRepository(context).syncInterval.first()
            try {
                SyncInterval.parse(restoredSyncInterval)
            } catch (_: Exception) {
                throw BackupException("В резервной копии сохранён некорректный интервал синхронизации.")
            }
            manifest.optString("dashboardWidgets")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { value ->
                    try {
                        DashboardWidgetConfig.decode(value)
                    } catch (_: Exception) {
                        throw BackupException("В резервной копии сохранена некорректная конфигурация панели.")
                    }
                }

            BackupRestorePreview(databaseVersion, bytes.size.toLong())
        }

    suspend fun restore(context: Context, source: Uri): BackupRestoreResult =
        restoreInternal(context, source, observer = null)

    /** Test-only entry point that can model abrupt process death at durable restore boundaries. */
    internal suspend fun restoreWithObserver(
        context: Context,
        source: Uri,
        observer: (RestoreStage) -> Unit
    ): BackupRestoreResult = restoreInternal(context, source, observer)

    private suspend fun restoreInternal(
        context: Context,
        source: Uri,
        observer: ((RestoreStage) -> Unit)?
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        val manifestBytes = ByteArrayOutputStream()
        val dbBytes = ByteArrayOutputStream()
        var foundManifest = false
        var foundDb = false

        context.contentResolver.openInputStream(source)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    when (entry.name) {
                        MANIFEST_ENTRY -> {
                            if (foundManifest) throw BackupException("В архиве повторяется манифест.")
                            copyBounded(zip, manifestBytes, 64 * 1024)
                            foundManifest = true
                        }
                        DATABASE_ENTRY -> {
                            if (foundDb) throw BackupException("В архиве повторяется файл базы.")
                            copyBounded(zip, dbBytes, MAX_DATABASE_BYTES)
                            foundDb = true
                        }
                        else -> throw BackupException("В архиве обнаружен неизвестный элемент: ${entry.name}.")
                    }
                    zip.closeEntry()
                }
            }
        } ?: throw BackupException("Не удалось открыть резервную копию.")

        if (!foundManifest || !foundDb) throw BackupException("В архиве отсутствуют обязательные файлы.")
        val manifest = runCatching { JSONObject(manifestBytes.toByteArray().toString(Charsets.UTF_8)) }
            .getOrElse { throw BackupException("Повреждён манифест резервной копии.") }
        val formatVersion = manifest.optInt("formatVersion", -1)
        if (formatVersion != FORMAT_VERSION) throw BackupException("Неподдерживаемая версия резервной копии: $formatVersion.")
        val expectedHash = manifest.optString("sha256")
        val bytes = dbBytes.toByteArray()
        if (bytes.isEmpty() || bytes.size.toLong() > MAX_DATABASE_BYTES) throw BackupException("Недопустимый размер файла базы.")
        if (!constantTimeEquals(expectedHash, sha256(bytes))) throw BackupException("Контрольная сумма базы не совпадает. Восстановление отменено.")

        val dbDir = context.getDatabasePath(MindsicDatabase.DATABASE_NAME).parentFile
            ?: throw BackupException("Не удалось определить каталог базы данных.")
        if (!dbDir.exists() && !dbDir.mkdirs()) throw BackupException("Не удалось создать каталог базы данных.")
        val tempFile = File(dbDir, "${MindsicDatabase.DATABASE_NAME}.restore.tmp")
        val currentFile = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val previousFile = File(dbDir, "${MindsicDatabase.DATABASE_NAME}.previous")
        if (previousFile.exists()) {
            throw BackupException(
                "Обнаружен rollback-файл незавершённого восстановления. Сначала завершите проверку предыдущей базы; файл отката не будет перезаписан."
            )
        }
        if (!discardRestoreTemporaryFiles(context)) {
            throw BackupException("Не удалось очистить временные файлы предыдущего восстановления.")
        }
        tempFile.writeBytes(bytes)
        val databaseVersion = try {
            validateSqlite(tempFile)
        } catch (error: Exception) {
            discardRestoreTemporaryFiles(context)
            throw error
        }
        if (!discardRestoreTemporarySidecars(context)) {
            discardRestoreTemporaryFiles(context)
            throw BackupException("Не удалось очистить временные SQLite sidecar-файлы проверенной базы восстановления.")
        }
        if (databaseVersion !in 1..2) {
            discardRestoreTemporaryFiles(context)
            throw BackupException("Неподдерживаемая версия базы в резервной копии: DB $databaseVersion. Поддерживаются DB 1–2.")
        }
        val manifestDatabaseVersion = manifest.optInt("databaseVersion", -1)
        // Older format-v1 backups may predate the syncInterval manifest field.
        // Preserve the current preference when absent; a fresh installation still
        // resolves to SettingsRepository.DEFAULT_SYNC_INTERVAL.
        val manifestSyncInterval = manifest.optString("syncInterval")
            .takeIf { it.isNotBlank() && it != "null" }
        val restoredSyncInterval = manifestSyncInterval
            ?: SettingsRepository(context).syncInterval.first()
        try {
            SyncInterval.parse(restoredSyncInterval)
        } catch (_: Exception) {
            discardRestoreTemporaryFiles(context)
            throw BackupException("В резервной копии сохранён некорректный интервал синхронизации.")
        }
        val manifestDashboardWidgets = manifest.optString("dashboardWidgets")
            .takeIf { it.isNotBlank() && it != "null" }
        val restoredDashboardWidgets = manifestDashboardWidgets?.let {
            DashboardWidgetConfig.decode(it)
        }
        if (manifestDatabaseVersion != databaseVersion) {
            discardRestoreTemporaryFiles(context)
            throw BackupException("Версия базы не совпадает с манифестом резервной копии.")
        }

        val hadDatabaseBeforeRestore = currentFile.isFile
        stageRestoreRecovery(
            context,
            restoredSyncInterval,
            restoredDashboardWidgets,
            databaseExistedBeforeRestore = hadDatabaseBeforeRestore
        )
        observer?.invoke(RestoreStage.AFTER_RECOVERY_MARKER_STAGED)
        MindsicDatabase.closeForRestore()
        File(currentFile.path + "-wal").delete()
        File(currentFile.path + "-shm").delete()
        if (currentFile.exists() && !currentFile.renameTo(previousFile)) {
            discardRestoreTemporaryFiles(context)
            restoreMarkerFile(context).delete()
            throw BackupException("Не удалось безопасно сохранить текущую базу перед восстановлением.")
        }
        if (previousFile.isFile) observer?.invoke(RestoreStage.AFTER_CURRENT_MOVED_TO_PREVIOUS)

        if (!tempFile.renameTo(currentFile)) {
            val rolledBack = !hadDatabaseBeforeRestore || previousFile.renameTo(currentFile)
            if (rolledBack) restoreMarkerFile(context).delete()
            throw BackupException("Не удалось установить восстановленную базу.")
        }
        observer?.invoke(RestoreStage.AFTER_REPLACEMENT_INSTALLED)

        try {
            val restoredDb = MindsicDatabase.getForRestore(context)
            restoredDb.openHelper.readableDatabase.query("PRAGMA integrity_check").use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                    throw BackupException("Восстановленная база не прошла проверку целостности.")
                }
            }
            observer?.invoke(RestoreStage.AFTER_ROOM_VALIDATED)
            completeRestoreRecovery(context, applySettings = true) {
                observer?.invoke(RestoreStage.AFTER_SETTINGS_APPLIED)
            }
        } catch (error: Exception) {
            MindsicDatabase.closeForRestore()
            currentFile.delete()
            File(currentFile.path + "-wal").delete()
            File(currentFile.path + "-shm").delete()
            if (!previousFile.renameTo(currentFile)) {
                throw BackupException("Не удалось вернуть предыдущую базу после неудачного восстановления.")
            }
            MindsicDatabase.get(context)
            throw BackupException("Восстановление отменено: ${error.message ?: "ошибка открытия базы"}.")
        }
        previousFile.delete()
        BackupRestoreResult(databaseVersion, restored = true)
    }

    /** Removes an abandoned replacement database and every SQLite sidecar belonging to it. */
    internal fun discardRestoreTemporaryFiles(context: Context): Boolean {
        val database = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val directory = database.parentFile ?: return false
        val temporary = File(directory, "${MindsicDatabase.DATABASE_NAME}.restore.tmp")
        return (listOf(temporary) + restoreTemporarySidecars(temporary))
            .map { file -> !file.exists() || file.delete() }
            .all { it }
    }

    private fun discardRestoreTemporarySidecars(context: Context): Boolean {
        val database = context.getDatabasePath(MindsicDatabase.DATABASE_NAME)
        val directory = database.parentFile ?: return false
        val temporary = File(directory, "${MindsicDatabase.DATABASE_NAME}.restore.tmp")
        return restoreTemporarySidecars(temporary)
            .map { file -> !file.exists() || file.delete() }
            .all { it }
    }

    private fun restoreTemporarySidecars(database: File): List<File> = listOf(
        File(database.path + "-wal"),
        File(database.path + "-shm"),
        File(database.path + "-journal")
    )

    internal fun hasValidRestoreMarker(context: Context): Boolean {
        val markerFile = restoreMarkerFile(context)
        if (!markerFile.isFile) return true
        val marker = readRestoreMarker(context) ?: return false
        if (marker.optInt("version", -1) != RESTORE_MARKER_VERSION) return false
        return runCatching {
            SyncInterval.parse(marker.getString("syncInterval"))
            val dashboard = marker.optString("dashboardWidgets")
            if (dashboard.isNotBlank() && dashboard != "null") {
                DashboardWidgetConfig.decode(dashboard)
            }
            true
        }.getOrDefault(false)
    }

    internal fun hasFreshInstallRestorePending(context: Context): Boolean {
        val marker = readRestoreMarker(context) ?: return false
        return hasValidRestoreMarker(context) &&
            !marker.optBoolean("databaseExistedBeforeRestore", true) &&
            context.getDatabasePath(MindsicDatabase.DATABASE_NAME).isFile
    }

    internal fun discardUnstartedRestoreMarker(context: Context): Boolean {
        val markerFile = restoreMarkerFile(context)
        val directory = markerFile.parentFile
        directory?.let { File(it, RESTORE_MARKER_TEMP_NAME).delete() }
        if (!markerFile.isFile) return false
        val marker = readRestoreMarker(context)
        val previous = File(
            context.getDatabasePath(MindsicDatabase.DATABASE_NAME).parentFile,
            "${MindsicDatabase.DATABASE_NAME}.previous"
        )
        val currentExists = context.getDatabasePath(MindsicDatabase.DATABASE_NAME).isFile
        if (previous.isFile) return false
        val freshInstallWasCommitted = marker != null && hasValidRestoreMarker(context) &&
            !marker.optBoolean("databaseExistedBeforeRestore", true) &&
            currentExists
        if (!freshInstallWasCommitted) markerFile.delete()
        return freshInstallWasCommitted
    }

    /**
     * Persists backup-owned preferences before the database swap. The marker makes the
     * database + DataStore restore recoverable if Android kills the process after Room
     * validates the replacement but before the preferences transaction is committed.
     */
    internal fun stageRestoreRecovery(
        context: Context,
        syncInterval: String,
        dashboardWidgets: List<com.mindsictrakcer.app.data.settings.DashboardWidget>?,
        databaseExistedBeforeRestore: Boolean
    ) {
        SyncInterval.parse(syncInterval)
        val directory = context.getDatabasePath(MindsicDatabase.DATABASE_NAME).parentFile
            ?: throw BackupException("Не удалось определить каталог базы данных.")
        if (!directory.exists() && !directory.mkdirs()) {
            throw BackupException("Не удалось создать каталог базы данных для маркера восстановления.")
        }
        val marker = restoreMarkerFile(context)
        if (marker.exists()) {
            throw BackupException("Обнаружен незавершённый маркер восстановления. Сначала завершите восстановление предыдущей операции.")
        }
        val temporary = File(directory, RESTORE_MARKER_TEMP_NAME)
        val payload = JSONObject()
            .put("version", RESTORE_MARKER_VERSION)
            .put("syncInterval", syncInterval)
            .put("databaseExistedBeforeRestore", databaseExistedBeforeRestore)
            .put(
                "dashboardWidgets",
                dashboardWidgets?.let(DashboardWidgetConfig::encode) ?: JSONObject.NULL
            )
            .toString()
        try {
            FileOutputStream(temporary).use { output ->
                output.write(payload.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            if (!temporary.renameTo(marker)) {
                throw BackupException("Не удалось сохранить маркер восстановления настроек.")
            }
        } catch (error: Exception) {
            temporary.delete()
            if (error is BackupException) throw error
            throw BackupException("Не удалось записать маркер восстановления: ${error.message ?: "ошибка файла"}.")
        }
    }

    /**
     * Called after Room has opened and validated the replacement. Applying the marker is
     * idempotent; if the process dies before cleanup, startup repeats the same DataStore edit.
     * The rollback database is deleted only after the settings transaction succeeds.
     */
    internal suspend fun completeRestoreRecovery(context: Context, applySettings: Boolean) =
        completeRestoreRecovery(context, applySettings, afterSettingsApplied = null)

    private suspend fun completeRestoreRecovery(
        context: Context,
        applySettings: Boolean,
        afterSettingsApplied: (() -> Unit)?
    ) {
        val markerFile = restoreMarkerFile(context)
        if (applySettings && markerFile.isFile) {
            val marker = readRestoreMarker(context)
                ?: throw BackupException("Маркер восстановления настроек повреждён; rollback-файл сохранён.")
            if (marker.optInt("version", -1) != RESTORE_MARKER_VERSION) {
                throw BackupException("Неподдерживаемая версия маркера восстановления настроек.")
            }
            val syncInterval = marker.optString("syncInterval")
            val dashboardValue = marker.optString("dashboardWidgets")
                .takeIf { it.isNotBlank() && it != "null" }
            val dashboardWidgets = dashboardValue?.let(DashboardWidgetConfig::decode)
            SettingsRepository(context).restoreBackupSettings(syncInterval, dashboardWidgets)
            afterSettingsApplied?.invoke()
        }

        val directory = context.getDatabasePath(MindsicDatabase.DATABASE_NAME).parentFile
        val previous = directory?.let { File(it, "${MindsicDatabase.DATABASE_NAME}.previous") }
        previous?.delete()
        val temporaryFilesRemoved = discardRestoreTemporaryFiles(context)
        directory?.let { File(it, RESTORE_MARKER_TEMP_NAME).delete() }
        // Keep the durable marker until both rollback and replacement temporary files are gone.
        if ((previous == null || !previous.exists()) && temporaryFilesRemoved) markerFile.delete()
    }

    private fun restoreMarkerFile(context: Context): File {
        val directory = context.getDatabasePath(MindsicDatabase.DATABASE_NAME).parentFile
            ?: throw BackupException("Не удалось определить каталог маркера восстановления.")
        return File(directory, RESTORE_MARKER_NAME)
    }

    private fun readRestoreMarker(context: Context): JSONObject? = runCatching {
        val marker = restoreMarkerFile(context)
        if (!marker.isFile) null else JSONObject(marker.readText(Charsets.UTF_8))
    }.getOrNull()

    private fun validateSqlite(file: File): Int {
        val database = try {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        } catch (_: Exception) {
            throw BackupException("Файл в архиве не является читаемой SQLite-базой.")
        }
        database.use { db ->
            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") throw BackupException("База внутри архива повреждена.")
            }
            return db.version
        }
    }

    private fun copyBounded(input: ZipInputStream, output: ByteArrayOutputStream, maxBytes: Long) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw BackupException("Размер элемента резервной копии превышает допустимый предел.")
            output.write(buffer, 0, read)
        }
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) result = result or (a[i].code xor b[i].code)
        return result == 0
    }
}
