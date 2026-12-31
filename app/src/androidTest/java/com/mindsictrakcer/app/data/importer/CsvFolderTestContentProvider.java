package com.mindsictrakcer.app.data.importer;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Java-only DocumentsContract fixture. Android instantiates this provider from the isolated
 * instrumentation APK, so it must not depend on Kotlin runtime classes.
 */
public final class CsvFolderTestContentProvider extends ContentProvider {
    public static final String AUTHORITY = "com.mindsictrakcer.app.test.csv";
    public static final String ROOT_ID = "csv-root";
    public static final String FILE_ID = "csv-document";
    public static final String FIXTURE_FILE = "csv-folder-worker-fixture.csv";

    private static final String CSV_CONTENT =
            "Дата;Время;Настроение;Энергия;Стресс\n26.12.2026;09:15;5;4;2\n";
    private static final String[] DOCUMENT_COLUMNS = new String[] {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_FLAGS,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
    };

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(
            Uri uri,
            String[] projection,
            String selection,
            String[] selectionArgs,
            String sortOrder
    ) {
        String documentId = "children".equals(uri.getLastPathSegment())
                ? FILE_ID
                : DocumentsContract.getDocumentId(uri);
        Map<String, Object> values = documentValues(documentId);
        String[] columns = projection != null ? projection : DOCUMENT_COLUMNS;
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] row = new Object[columns.length];
        for (int index = 0; index < columns.length; index++) {
            row[index] = values.get(columns[index]);
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!FILE_ID.equals(DocumentsContract.getDocumentId(uri)) || !"r".equals(mode)) {
            throw new FileNotFoundException("Unsupported test document request: " + uri);
        }
        if (getContext() == null) {
            throw new FileNotFoundException("Provider context is unavailable");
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

    @Override
    public String getType(Uri uri) {
        return "text/csv";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    private Map<String, Object> documentValues(String documentId) {
        Map<String, Object> values = new HashMap<>();
        values.put(DocumentsContract.Document.COLUMN_DOCUMENT_ID, documentId);
        values.put(DocumentsContract.Document.COLUMN_DISPLAY_NAME, "mood.csv");
        values.put(DocumentsContract.Document.COLUMN_MIME_TYPE, "text/csv");
        values.put(DocumentsContract.Document.COLUMN_FLAGS, 0);
        values.put(
                DocumentsContract.Document.COLUMN_SIZE,
                CSV_CONTENT.getBytes(StandardCharsets.UTF_8).length
        );
        values.put(DocumentsContract.Document.COLUMN_LAST_MODIFIED, 1L);
        return values;
    }
}
