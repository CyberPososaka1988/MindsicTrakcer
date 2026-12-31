package com.mindsictrakcer.app.data.importer

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** Scans the selected SAF directory. Files are marked processed only after transactional import. */
class CsvFolderScanWorker @JvmOverloads constructor(
    appContext: Context,
    params: WorkerParameters,
    private val settings: SettingsRepository = SettingsRepository(appContext),
    private val database: MindsicDatabase? = null,
    private val hasPersistedReadGrant: ((String) -> Boolean)? = null
) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val rawUri = settings.csvExportFolderUri.first() ?: return@withContext Result.success()
        val treeUri = runCatching { Uri.parse(rawUri) }.getOrNull()
            ?: return@withContext Result.success()
        val hasReadGrant = hasPersistedReadGrant?.invoke(rawUri) ?: CsvFolderPermissionPolicy.hasReadGrant(
            rawUri,
            applicationContext.contentResolver.persistedUriPermissions.map { it.uri.toString() to it.isReadPermission }
        )
        if (!hasReadGrant) {
            settings.setCsvFolderAccessNeedsReauthorization(true)
            return@withContext Result.success()
        }

        try {
            val resolver = applicationContext.contentResolver
            val parentId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            val candidates = mutableListOf<Pair<String, String>>()
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeColumn = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val documentId = cursor.getString(idColumn) ?: continue
                    val name = cursor.getString(nameColumn) ?: continue
                    val mime = cursor.getString(mimeColumn)
                    if (mime != DocumentsContract.Document.MIME_TYPE_DIR && CsvFolderAutoImportPolicy.isCsv(name)) {
                        candidates += documentId to name
                    }
                }
            } ?: return@withContext Result.retry()

            val importer = MoodImportRepository(database ?: MindsicDatabase.get(applicationContext))
            for ((documentId, name) in candidates) {
                val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                val bytes = resolver.openInputStream(documentUri)?.use { it.readBytes() } ?: continue
                val fingerprint = sha256(bytes)
                if (settings.processedCsvFingerprint(documentId) == fingerprint) continue
                val preview = runCatching { MindTrackerCsvImporter.parse(bytes, name) }.getOrNull() ?: continue
                if (!CsvFolderAutoImportPolicy.canImport(preview.mappingError, preview.acceptedRows.size)) continue
                importer.import(preview)
                settings.markCsvFileProcessed(documentId, fingerprint)
            }
            settings.setCsvFolderAccessNeedsReauthorization(false)
            Result.success()
        } catch (_: SecurityException) {
            // Keep the URI and processed-file fingerprints so the user can re-authorize safely.
            settings.setCsvFolderAccessNeedsReauthorization(true)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

internal object CsvFolderPermissionPolicy {
    fun hasReadGrant(savedUri: String?, persistedPermissions: Iterable<Pair<String, Boolean>>): Boolean =
        !savedUri.isNullOrBlank() && persistedPermissions.any { (uri, isReadPermission) ->
            uri == savedUri && isReadPermission
        }
}

internal object CsvFolderAutoImportPolicy {
    fun isCsv(fileName: String): Boolean = fileName.endsWith(".csv", ignoreCase = true)
    fun canImport(mappingError: String?, acceptedRows: Int): Boolean = mappingError == null && acceptedRows > 0
}
