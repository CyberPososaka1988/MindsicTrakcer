package com.mindsictrakcer.app.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CsvFolderAccessSettingsInstrumentedTest {
    @Test
    fun reauthorizationClearsWarningWithoutResettingProcessedFileFingerprints() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsRepository(context)
        val folderUri = "content://test.documents/tree/export-folder"

        try {
            settings.setCsvExportFolderUri(folderUri)
            settings.markCsvFileProcessed("document-1", "sha256-fingerprint")
            settings.setCsvFolderAccessNeedsReauthorization(true)

            assertTrue(settings.csvFolderAccessNeedsReauthorization.first())
            assertEquals("sha256-fingerprint", settings.processedCsvFingerprint("document-1"))

            // Re-selecting the same folder renews the persisted grant but must retain
            // the processed-file fingerprint to prevent an unchanged CSV being imported again.
            settings.setCsvExportFolderUri(folderUri)

            assertFalse(settings.csvFolderAccessNeedsReauthorization.first())
            assertEquals("sha256-fingerprint", settings.processedCsvFingerprint("document-1"))

            settings.setCsvFolderAccessNeedsReauthorization(true)
            settings.setCsvExportFolderUri(null)

            assertNull(settings.csvExportFolderUri.first())
            assertFalse(settings.csvFolderAccessNeedsReauthorization.first())
            assertEquals("sha256-fingerprint", settings.processedCsvFingerprint("document-1"))
        } finally {
            settings.setCsvExportFolderUri(null)
        }
    }
}
