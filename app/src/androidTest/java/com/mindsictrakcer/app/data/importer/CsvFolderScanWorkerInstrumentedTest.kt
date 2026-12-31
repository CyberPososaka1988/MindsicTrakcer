package com.mindsictrakcer.app.data.importer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until
import androidx.room.Room
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.mindsictrakcer.app.MainActivity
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import java.util.regex.Pattern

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
    fun systemPickerGrantAllowsRealDocumentsProviderImportAndFingerprintDeduplication() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val providerContext = instrumentation.context
        val defaultSettings = SettingsRepository(context)
        val previousFolderUri = defaultSettings.csvExportFolderUri.first()
        val previousReauthorization = defaultSettings.csvFolderAccessNeedsReauthorization.first()
        val environment = isolatedEnvironment()
        val database = Room.inMemoryDatabaseBuilder(context, MindsicDatabase::class.java).build()
        val device = UiDevice.getInstance(instrumentation)
        var selectedTreeUri: Uri? = null
        var scenario: ActivityScenario<MainActivity>? = null

        try {
            scenario = ActivityScenario.launch(MainActivity::class.java)
            clickWhenVisible(device, By.desc("Настройки"))
            clickWhenVisible(device, By.textStartsWith("Mind Tracker"))
            val registeredProvider = context.packageManager.resolveContentProvider(
                CsvFolderTestContentProvider.AUTHORITY,
                PackageManager.GET_META_DATA
            )
            assertNotNull("The test DocumentsProvider must be installed and exported", registeredProvider)
            clickWhenVisible(device, By.text(Pattern.compile("(?i)(выбрать|изменить) папку экспортов")))

            val providerSelector = By.text(CsvFolderTestContentProvider.ROOT_TITLE)
            if (!device.wait(Until.hasObject(providerSelector), 2_000)) {
                clickWhenVisible(device, By.desc("Show roots"))
            }
            assertTrue(
                "The test DocumentsProvider must appear in Android's system picker",
                device.wait(Until.hasObject(providerSelector), 10_000)
            )
            clickWhenVisible(device, providerSelector)

            val useFolderSelector = findFirstVisibleSelector(
                device,
                listOf(
                    By.text(Pattern.compile("(?i)use this folder")),
                    By.text(Pattern.compile("(?i)select")),
                    By.res("com.android.documentsui", "action_menu_select")
                )
            )
            assertNotNull("The system picker must expose its folder-selection action", useFolderSelector)
            clickWhenVisible(device, useFolderSelector!!)

            val allowSelector = By.text(Pattern.compile("(?i)allow"))
            if (device.wait(Until.hasObject(allowSelector), 10_000)) {
                clickWhenVisible(device, allowSelector)
            }

            val permissionDeadline = SystemClock.uptimeMillis() + 15_000
            while (SystemClock.uptimeMillis() < permissionDeadline && selectedTreeUri == null) {
                selectedTreeUri = context.contentResolver.persistedUriPermissions
                    .firstOrNull {
                        it.isReadPermission &&
                            it.uri.authority == CsvFolderTestContentProvider.AUTHORITY &&
                            DocumentsContract.isTreeUri(it.uri)
                    }
                    ?.uri
                if (selectedTreeUri == null) SystemClock.sleep(250)
            }
            assertNotNull("The app must receive a persisted read grant from the system picker", selectedTreeUri)
            val treeUri = selectedTreeUri!!
            assertEquals(CsvFolderTestContentProvider.AUTHORITY, treeUri.authority)

            // The picker callback persists the grant synchronously, then writes DataStore
            // from the app's coroutine scope. Wait for that second half of the callback.
            val settingsDeadline = SystemClock.uptimeMillis() + 15_000
            var savedFolderUri = defaultSettings.csvExportFolderUri.first()
            while (savedFolderUri != treeUri.toString() &&
                SystemClock.uptimeMillis() < settingsDeadline
            ) {
                SystemClock.sleep(250)
                savedFolderUri = defaultSettings.csvExportFolderUri.first()
            }
            assertEquals(treeUri.toString(), savedFolderUri)
            assertFalse(defaultSettings.csvFolderAccessNeedsReauthorization.first())

            environment.settings.setCsvExportFolderUri(treeUri.toString())
            environment.settings.setCsvFolderAccessNeedsReauthorization(false)

            val firstResult = createWorker(environment.context, environment.settings, database).doWork()

            assertEquals(ListenableWorker.Result.success(), firstResult)
            assertFalse(environment.settings.csvFolderAccessNeedsReauthorization.first())
            val imported = database.moodEntryDao().getAll()
            assertEquals(1, imported.size)
            assertEquals(5.0, imported.single().mood!!, 0.0)
            val batches = database.importBatchDao().observeAll().first()
            assertEquals(1, batches.size)
            assertEquals(1, batches.single().insertedRows)
            assertTrue(
                environment.settings.processedCsvFingerprint(CsvFolderTestContentProvider.FILE_ID) != null
            )

            val secondResult = createWorker(environment.context, environment.settings, database).doWork()

            assertEquals(ListenableWorker.Result.success(), secondResult)
            assertEquals(1, database.moodEntryDao().getAll().size)
            assertEquals(1, database.importBatchDao().observeAll().first().size)

            if (previousFolderUri != treeUri.toString()) {
                clickWhenVisible(device, By.text("Отключить автоматическое обнаружение"))
                val clearDeadline = SystemClock.uptimeMillis() + 15_000
                var cleared = false
                while (SystemClock.uptimeMillis() < clearDeadline && !cleared) {
                    val storedUri = defaultSettings.csvExportFolderUri.first()
                    val permissionStillPresent = context.contentResolver.persistedUriPermissions
                        .any { it.uri == treeUri && it.isReadPermission }
                    cleared = storedUri == null && !permissionStillPresent
                    if (!cleared) SystemClock.sleep(250)
                }
                assertTrue(
                    "Clearing the SAF folder must remove the saved URI and persisted read grant",
                    cleared
                )
            }
        } finally {
            database.close()
            selectedTreeUri?.takeIf { it.toString() != previousFolderUri }?.let { uri ->
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            defaultSettings.setCsvExportFolderUri(previousFolderUri)
            if (previousFolderUri != null) {
                defaultSettings.setCsvFolderAccessNeedsReauthorization(previousReauthorization)
            }
            scenario?.close()
            File(providerContext.cacheDir, CsvFolderTestContentProvider.FIXTURE_FILE).delete()
            environment.scope.cancel()
            environment.root.deleteRecursively()
        }
    }

    private fun clickWhenVisible(device: UiDevice, selector: BySelector) {
        repeat(4) {
            val target = device.wait(Until.findObject(selector), 15_000)
                ?: error("UI element not found: $selector")
            try {
                target.click()
                device.waitForIdle()
                return
            } catch (_: StaleObjectException) {
                device.waitForIdle()
            }
        }
        error("UI element kept becoming stale: $selector")
    }

    private fun findFirstVisibleSelector(
        device: UiDevice,
        selectors: List<BySelector>
    ): BySelector? {
        return selectors.firstOrNull { selector ->
            device.wait(Until.hasObject(selector), 2_000)
        }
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

    private fun createWorker(
        context: Context,
        settings: SettingsRepository,
        database: MindsicDatabase? = null
    ): CsvFolderScanWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker? {
                if (workerClassName != CsvFolderScanWorker::class.java.name) return null
                return CsvFolderScanWorker(appContext, workerParameters, settings, database)
            }
        }
        return TestListenableWorkerBuilder<CsvFolderScanWorker>(context)
            .setWorkerFactory(factory)
            .build()
    }

    private data class TestEnvironment(
        val context: Context,
        val settings: SettingsRepository,
        val root: File,
        val scope: CoroutineScope
    )
}
