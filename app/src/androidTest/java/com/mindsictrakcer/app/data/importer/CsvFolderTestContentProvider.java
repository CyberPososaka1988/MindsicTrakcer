package com.mindsictrakcer.app.data.importer;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsProvider;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Real platform DocumentsProvider used by the SAF instrumentation flow. */
public final class CsvFolderTestContentProvider extends DocumentsProvider {
    public static final String AUTHORITY = "com.mindsictrakcer.app.test.csv";
    public static final String ROOT_ID = "csv-root";
    public static final String FILE_ID = "csv-document";
    public static final String FIXTURE_FILE = "csv-folder-worker-fixture.csv";
    public static final String ROOT_TITLE = "Mindsic CSV Test Provider";

    private static final String CSV_CONTENT =
            "Дата;Время;Настроение;Энергия;Стресс\n26.12.2026;09:15;5;4;2\n";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor queryRoots(String[] projection) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(DocumentsContract.Root.COLUMN_ROOT_ID, ROOT_ID);
        values.put(DocumentsContract.Root.COLUMN_FLAGS,
                DocumentsContract.Root.FLAG_SUPPORTS_IS_CHILD);
        values.put(DocumentsContract.Root.COLUMN_TITLE, ROOT_TITLE);
        values.put(DocumentsContract.Root.COLUMN_DOCUMENT_ID, ROOT_ID);
        values.put(DocumentsContract.Root.COLUMN_MIME_TYPES, "*/*");
        values.put(DocumentsContract.Root.COLUMN_AVAILABLE_BYTES, 1024L);
        return cursor(projection != null ? projection : rootColumns(), values);
    }

    @Override
    public Cursor queryDocument(String documentId, String[] projection) throws FileNotFoundException {
        if (!ROOT_ID.equals(documentId) && !FILE_ID.equals(documentId)) {
            throw new FileNotFoundException("Unknown test document: " + documentId);
        }
        return cursor(projection, documentValues(documentId));
    }

    @Override
    public Cursor queryChildDocuments(String parentDocumentId, String[] projection, String sortOrder)
            throws FileNotFoundException {
        if (!ROOT_ID.equals(parentDocumentId)) {
            throw new FileNotFoundException("Unknown test directory: " + parentDocumentId);
        }
        MatrixCursor result = new MatrixCursor(projection != null ? projection : documentColumns());
        addRow(result, documentValues(FILE_ID));
        return result;
    }

    @Override
    public boolean isChildDocument(String parentDocumentId, String documentId) {
        return ROOT_ID.equals(parentDocumentId) && FILE_ID.equals(documentId);
    }

    @Override
    public ParcelFileDescriptor openDocument(
            String documentId, String mode, CancellationSignal signal
    ) throws FileNotFoundException {
        if (!FILE_ID.equals(documentId) || !"r".equals(mode)) {
            throw new FileNotFoundException("Unsupported test document request: " + documentId);
        }
        File file = new File(getContext().getCacheDir(), FIXTURE_FILE);
        try (FileOutputStream output = new FileOutputStream(file, false)) {
            output.write(CSV_CONTENT.getBytes(StandardCharsets.UTF_8));
        } catch (IOException error) {
            FileNotFoundException failure = new FileNotFoundException(error.getMessage());
            failure.initCause(error);
            throw failure;
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    private Map<String, Object> documentValues(String documentId) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(DocumentsContract.Document.COLUMN_DOCUMENT_ID, documentId);
        values.put(DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ROOT_ID.equals(documentId) ? "Mind Tracker exports" : "mood.csv");
        values.put(DocumentsContract.Document.COLUMN_MIME_TYPE,
                ROOT_ID.equals(documentId)
                        ? DocumentsContract.Document.MIME_TYPE_DIR
                        : "text/csv");
        values.put(DocumentsContract.Document.COLUMN_FLAGS,
                ROOT_ID.equals(documentId)
                        ? DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE
                        : 0);
        values.put(DocumentsContract.Document.COLUMN_SIZE,
                CSV_CONTENT.getBytes(StandardCharsets.UTF_8).length);
        values.put(DocumentsContract.Document.COLUMN_LAST_MODIFIED, 1L);
        return values;
    }

    private Cursor cursor(String[] projection, Map<String, Object> values) {
        MatrixCursor result = new MatrixCursor(projection != null ? projection : documentColumns());
        addRow(result, values);
        return result;
    }

    private void addRow(MatrixCursor cursor, Map<String, Object> values) {
        String[] columns = cursor.getColumnNames();
        Object[] row = new Object[columns.length];
        for (int index = 0; index < columns.length; index++) {
            row[index] = values.get(columns[index]);
        }
        cursor.addRow(row);
    }

    private String[] rootColumns() {
        return new String[] {
                DocumentsContract.Root.COLUMN_ROOT_ID,
                DocumentsContract.Root.COLUMN_FLAGS,
                DocumentsContract.Root.COLUMN_TITLE,
                DocumentsContract.Root.COLUMN_DOCUMENT_ID,
                DocumentsContract.Root.COLUMN_MIME_TYPES,
                DocumentsContract.Root.COLUMN_AVAILABLE_BYTES
        };
    }

    private String[] documentColumns() {
        return new String[] {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_FLAGS,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
        };
    }
}
