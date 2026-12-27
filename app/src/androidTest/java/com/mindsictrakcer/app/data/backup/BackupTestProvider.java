package com.mindsictrakcer.app.data.backup;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Test-only provider. Java keeps the provider process independent of Kotlin
 * runtime classes when Android launches the instrumentation APK's package.
 */
public final class BackupTestProvider extends ContentProvider {
    public static final String AUTHORITY = "com.mindsictrakcer.app.test.backup";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "application/zip";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context appContext = getContext();
        if (appContext == null) {
            throw new FileNotFoundException("Test provider context is unavailable.");
        }

        File backup = file(appContext);
        int flags = mode != null && mode.contains("w")
                ? ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE
                    | ParcelFileDescriptor.MODE_WRITE_ONLY
                : ParcelFileDescriptor.MODE_READ_ONLY;
        return ParcelFileDescriptor.open(backup, flags);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        Context appContext = getContext();
        if (appContext == null) {
            return 0;
        }
        File backup = file(appContext);
        return backup.isFile() && backup.delete() ? 1 : 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) {
        return 0;
    }

    public static File file(Context context) {
        return new File(context.getCacheDir(), "mindsic-backup-instrumentation.zip");
    }
}
