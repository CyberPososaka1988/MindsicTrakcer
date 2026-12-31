package com.mindsictrakcer.app.data.importer

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.mindsictrakcer.app.data.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CsvFolderScanWorkerInstrumentedTest {

    @Test
    fun missingPersistedReadGrantMarksFolderForReauthorizationWithoutReadingFiles() = runBlocking {
        val (context, testRoot) = isolatedContext()
        try {
            val settings = SettingsRepository(context)
            settings.setCsvExportFolderUri(
                "content://com.mindsictrakcer.app.test.csv/tree/${UUID.randomUUID()}"
            )
            settings.setCsvFolderAccessNeedsReauthorization(false)

            val result = TestListenableWorkerBuilder<CsvFolderScanWorker>(context)
                .build()
                .doWork()

            assertEquals(ListenableWorker.Result.success(), result)
            assertTrue(settings.csvFolderAccessNeedsReauthorization.first())
        } finally {
            testRoot.deleteRecursively()
        }
    }

    @Test
    fun missingFolderUriIsANoopWithoutRequestingReauthorization() = runBlocking {
        val (context, testRoot) = isolatedContext()
        try {
            val settings = SettingsRepository(context)
            settings.setCsvExportFolderUri(null)
            settings.setCsvFolderAccessNeedsReauthorization(false)

            val result = TestListenableWorkerBuilder<CsvFolderScanWorker>(context)
                .build()
                .doWork()

            assertEquals(ListenableWorker.Result.success(), result)
            assertFalse(settings.csvFolderAccessNeedsReauthorization.first())
        } finally {
            testRoot.deleteRecursively()
        }
    }

    private fun isolatedContext(): Pair<Context, File> {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val root = File(base.cacheDir, "csv-folder-worker-${UUID.randomUUID()}")
        check(root.mkdirs())

        val context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this

            override fun getFilesDir(): File = File(root, "files").apply { mkdirs() }

            override fun getNoBackupFilesDir(): File =
                File(root, "no_backup").apply { mkdirs() }

            override fun getDatabasePath(name: String): File =
                File(root, "databases/$name").apply { parentFile?.mkdirs() }

            override fun getDir(name: String, mode: Int): File =
                File(root, "app_$name").apply { mkdirs() }
        }
        return context to root
    }
}
