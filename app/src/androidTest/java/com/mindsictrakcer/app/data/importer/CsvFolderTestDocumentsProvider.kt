package com.mindsictrakcer.app.data.importer

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import java.io.File

/** Deterministic provider fixture for the worker's real SAF query and document-open path. */
class CsvFolderTestDocumentsProvider : DocumentsProvider() {
    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor =
        cursor(projection, mapOf(
            DocumentsContract.Root.COLUMN_ROOT_ID to ROOT_ID,
            DocumentsContract.Root.COLUMN_DOCUMENT_ID to ROOT_ID,
            DocumentsContract.Root.COLUMN_TITLE to "CSV test folder",
            DocumentsContract.Root.COLUMN_FLAGS to 0,
            DocumentsContract.Root.COLUMN_MIME_TYPES to "text/csv"
        ), ROOT_COLUMNS)

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        require(documentId == FILE_ID || documentId == ROOT_ID)
        return cursor(projection, documentValues(documentId), DOCUMENT_COLUMNS)
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        require(parentDocumentId == ROOT_ID)
        return MatrixCursor(projection?.map { it }?.toTypedArray() ?: DOCUMENT_COLUMNS).apply {
            val values = documentValues(FILE_ID)
            val row = newRow()
            (0 until columnCount).forEach { index -> row.add(values[getColumnName(index)]) }
        }
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        require(documentId == FILE_ID)
        require(mode == "r")
        val file = File(requireNotNull(context).cacheDir, FIXTURE_FILE)
        file.writeText(CSV_CONTENT)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun documentValues(documentId: String): Map<String, Any?> =
        if (documentId == ROOT_ID) mapOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID to ROOT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME to "CSV test folder",
            DocumentsContract.Document.COLUMN_MIME_TYPE to DocumentsContract.Document.MIME_TYPE_DIR,
            DocumentsContract.Document.COLUMN_FLAGS to 0,
            DocumentsContract.Document.COLUMN_SIZE to 0L,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED to 0L
        ) else mapOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID to FILE_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME to "mood.csv",
            DocumentsContract.Document.COLUMN_MIME_TYPE to "text/csv",
            DocumentsContract.Document.COLUMN_FLAGS to 0,
            DocumentsContract.Document.COLUMN_SIZE to CSV_CONTENT.toByteArray(Charsets.UTF_8).size.toLong(),
            DocumentsContract.Document.COLUMN_LAST_MODIFIED to 1L
        )

    private fun cursor(
        projection: Array<out String>?,
        values: Map<String, Any?>,
        fallback: Array<String>
    ): Cursor {
        val columns = projection?.map { it }?.toTypedArray() ?: fallback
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
        private val ROOT_COLUMNS = arrayOf(
            DocumentsContract.Root.COLUMN_ROOT_ID,
            DocumentsContract.Root.COLUMN_DOCUMENT_ID,
            DocumentsContract.Root.COLUMN_TITLE,
            DocumentsContract.Root.COLUMN_FLAGS,
            DocumentsContract.Root.COLUMN_MIME_TYPES
        )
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
