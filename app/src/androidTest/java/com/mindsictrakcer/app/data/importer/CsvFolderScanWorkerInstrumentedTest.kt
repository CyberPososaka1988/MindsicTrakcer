package com.mindsictrakcer.app.data.importer

import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.mindsictrakcer.app.data.settings.SettingsRepository
import com.mindsictrakcer.app.data.db.MindsicDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
        val environment = isolatedEnvironment()
        try {
            environment.settings.setCsvExportFolderUri(
                "content://com.mindsictrakcer.app.test.csv/tree/${UUID.randomUUID()}"
            )
            environment.settings.setCsvFolderAccessNeedsReauthorization(false)

            val result = createWorker(environment.context, environment.settings).doWork()

            assertEquals(ListenableWorker.Result.success(), result)
            assertTrue(environment.settings.csvFolderAccessNeedsReauthorization.first())
        } finally {
            environment.scope.cancel()
            environment.root.deleteRecursively()
        }
    }

    @Test
    fun missingFolderUriIsANoopWithoutRequestingReauthorization() = runBlocking {
        val environment = isolatedEnvironment()
        try {
            environment.settings.setCsvExportFolderUri(null)
            environment.settings.setCsvFolderAccessNeedsReauthorization(false)

            val result = createWorker(environment.context, environment.settings).doWork()

            assertEquals(ListenableWorker.Result.success(), result)
            assertFalse(environment.settings.csvFolderAccessNeedsReauthorization.first())
        } finally {
            environment.scope.cancel()
            environment.root.deleteRecursively()
        }
    }

    @Test
    fun scansDocumentsProviderAndImportsCsvOnlyOncePerFingerprint() = runBlocking {
        val environment = isolatedEnvironment()
        val database = Room.inMemoryDatabaseBuilder(
            environment.context,
            MindsicDatabase::class.java
        ).build()
        val treeUri = DocumentsContract.buildTreeDocumentUri(
            CsvFolderTestDocumentsProvider.AUTHORITY,
            CsvFolderTestDocumentsProvider.ROOT_ID
        )
        val providerContext = InstrumentationRegistry.getInstrumentation().context
        val grantFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        try {
            providerContext.grantUriPermission(environment.context.packageName, treeUri, grantFlags)
            environment.settings.setCsvExportFolderUri(treeUri.toString())
            environment.settings.setCsvFolderAccessNeedsReauthorization(false)

            val firstResult = createWorker(
                environment.context,
                environment.settings,
                database,
                hasPersistedReadGrant = { it == treeUri.toString() }
            ).doWork()

            assertEquals(ListenableWorker.Result.success(), firstResult)
            assertFalse(environment.settings.csvFolderAccessNeedsReauthorization.first())
            val imported = database.moodEntryDao().getAll()
            assertEquals(1, imported.size)
            assertEquals(5.0, imported.single().mood!!, 0.0)
            val batches = database.importBatchDao().observeAll().first()
            assertEquals(1, batches.size)
            assertEquals(1, batches.single().insertedRows)
            assertTrue(
                environment.settings.processedCsvFingerprint(CsvFolderTestDocumentsProvider.FILE_ID) != null
            )

            val secondResult = createWorker(
                environment.context,
                environment.settings,
                database,
                hasPersistedReadGrant = { it == treeUri.toString() }
            ).doWork()

            assertEquals(ListenableWorker.Result.success(), secondResult)
            assertEquals(1, database.moodEntryDao().getAll().size)
            assertEquals(1, database.importBatchDao().observeAll().first().size)
        } finally {
            providerContext.revokeUriPermission(treeUri, grantFlags)
            database.close()
            File(environment.context.cacheDir, CsvFolderTestDocumentsProvider.FIXTURE_FILE).delete()
            environment.scope.cancel()
            environment.root.deleteRecursively()
        }
    }

    private fun createWorker(
        context: Context,
        settings: SettingsRepository,
        database: MindsicDatabase? = null,
        hasPersistedReadGrant: ((String) -> Boolean)? = null
    ): CsvFolderScanWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker? {
                if (workerClassName != CsvFolderScanWorker::class.java.name) return null
                return CsvFolderScanWorker(appContext, workerParameters, settings, database, hasPersistedReadGrant)
            }
        }
        return TestListenableWorkerBuilder<CsvFolderScanWorker>(context)
            .setWorkerFactory(factory)
            .build()
    }

    private fun isolatedEnvironment(): TestEnvironment {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "csv-folder-worker-${UUID.randomUUID()}")
        check(root.mkdirs())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(root, "datastore/mindsic_settings.preferences_pb").apply {
                parentFile?.mkdirs()
            }
        }
        return TestEnvironment(context, SettingsRepository(context, dataStore), root, scope)
    }

    private data class TestEnvironment(
        val context: Context,
        val settings: SettingsRepository,
        val root: File,
        val scope: CoroutineScope
    )
}
