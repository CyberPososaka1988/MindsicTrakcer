package com.mindsictrakcer.app.data.importer

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import java.io.File

/**
 * Deterministic ContentProvider fixture that serves the DocumentsContract tree/document URI
 * shapes used by CsvFolderScanWorker. System picker and persisted-grant acquisition are tested
 * separately from the worker's query/read/import path.
 */
class CsvFolderTestContentProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val values = if (uri.lastPathSegment == "children") {
            documentValues(FILE_ID)
        } else {
            documentValues(DocumentsContract.getDocumentId(uri))
        }
        return cursor(projection, values)
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        require(DocumentsContract.getDocumentId(uri) == FILE_ID)
        require(mode == "r")
        val file = File(requireNotNull(context).cacheDir, FIXTURE_FILE)
        file.writeText(CSV_CONTENT)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "text/csv"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    private fun documentValues(documentId: String): Map<String, Any?> = mapOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID to documentId,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME to "mood.csv",
        DocumentsContract.Document.COLUMN_MIME_TYPE to "text/csv",
        DocumentsContract.Document.COLUMN_FLAGS to 0,
        DocumentsContract.Document.COLUMN_SIZE to CSV_CONTENT.toByteArray(Charsets.UTF_8).size.toLong(),
        DocumentsContract.Document.COLUMN_LAST_MODIFIED to 1L
    )

    private fun cursor(
        projection: Array<out String>?,
        values: Map<String, Any?>
    ): Cursor {
        val columns = projection?.map { it }?.toTypedArray() ?: DOCUMENT_COLUMNS
        return MatrixCursor(columns).apply {
            val row = newRow()
            columns.forEach { column -> row.add(values[column]) }
        }
    }

    companion object {
        const val AUTHORITY = "com.mindsictrakcer.app.test.csv"
        const val ROOT_ID = "csv-root"
        const val FILE_ID = "csv-document"
        const val FIXTURE_FILE = "csv-folder-worker-fixture.csv"
        private const val CSV_CONTENT =
            "Дата;Время;Настроение;Энергия;Стресс\n26.12.2026;09:15;5;4;2\n"
        private val DOCUMENT_COLUMNS = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_FLAGS,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
    }
}
