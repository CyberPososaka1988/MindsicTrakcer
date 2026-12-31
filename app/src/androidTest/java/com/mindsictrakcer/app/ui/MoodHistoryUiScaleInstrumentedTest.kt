package com.mindsictrakcer.app.ui

import android.content.Context
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mindsictrakcer.app.MainActivity
import com.mindsictrakcer.app.data.db.MindsicDatabase
import com.mindsictrakcer.app.data.db.MoodEntryEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Diagnostic UI scale smoke test. It measures startup and journal navigation with a synthetic
 * 10,000-row history, verifies that the selected-day UI exposes the full row count, and exercises
 * the lazy list. It deliberately has no emulator-dependent timing or memory threshold.
 *
 * Rows use a unique ID prefix and are deleted in finally so existing application data is retained.
 */
@RunWith(AndroidJUnit4::class)
class MoodHistoryUiScaleInstrumentedTest {

    private val instrumentation
        get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun launchesAndOpensJournalWithTenThousandMoodEntries() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val database = MindsicDatabase.get(context)
            val fixturePrefix = "ui-scale-${SystemClock.elapsedRealtimeNanos()}"
            val rowCount = 10_000
            val today = LocalDate.now()
            val existingTodayRows = database.moodEntryDao().getAll()
                .count { it.occurredAtLocal.take(10) == today.toString() }
            val expectedTodayRows = existingTodayRows + rowCount
            val entries = (0 until rowCount).map { index ->
                MoodEntryEntity(
                    id = "$fixturePrefix-$index",
                    sourceKey = "$fixturePrefix-source-$index",
                    occurredAtLocal = "${today}T12:00",
                    timeZoneId = "UTC",
                    mood = 5.0,
                    energy = 5.0,
                    stress = 5.0,
                    sourceRowNumber = index,
                    sourceBatchId = fixturePrefix,
                    importedAtEpochMs = index.toLong()
                )
            }

            try {
                val inserted = database.moodEntryDao().insertIgnore(entries)
                assertEquals("The UI fixture must insert all unique rows.", rowCount, inserted.size)
                assertTrue("No UI fixture row may be ignored as a conflict.", inserted.all { it != -1L })

                val launchStarted = SystemClock.elapsedRealtimeNanos()
                ActivityScenario.launch(MainActivity::class.java).use {
                    assertTextVisible("Главная")
                    waitForIdle()
                    val homeReadyMillis = elapsedMillis(launchStarted)

                    val journalStarted = SystemClock.elapsedRealtimeNanos()
                    clickText("Журнал")
                    assertTextVisible("Журнал")
                    waitForIdle()
                    val journalReadyMillis = elapsedMillis(journalStarted)

                    clickText("Календарь")
                    clickText("Сегодня")
                    assertTextVisible(expectedTodayRows.toString())
                    assertTextVisible("Mind Tracker")
                    waitForIdle()

                    val root = instrumentation.uiAutomation.rootInActiveWindow
                    assertNotNull("Нет активного окна журнала после загрузки 10 000 записей.", root)
                    val visibleMoodRows = countTextNodes(root!!, "Mind Tracker")
                    assertTrue(
                        "The selected-day LazyColumn must compose at least one mood row.",
                        visibleMoodRows > 0
                    )
                    val scrolled = scrollForward(root)
                    assertTrue("The selected-day mood list must be scrollable.", scrolled)
                    waitForIdle()

                    var appPssKb = -1L
                    it.onActivity { appPssKb = Debug.getPss() }
                    Log.i(
                        TAG,
                        "rows=$rowCount expected_today_rows=$expectedTodayRows " +
                            "visible_mood_rows=$visibleMoodRows scrolled=$scrolled " +
                            "home_ready_ms=$homeReadyMillis journal_ready_ms=$journalReadyMillis " +
                            "app_pss_kb=$appPssKb"
                    )
                }
            } finally {
                database.openHelper.writableDatabase.execSQL(
                    "DELETE FROM mood_entries WHERE source_batch_id = ?",
                    arrayOf(fixturePrefix)
                )
                val remainingFixtureRows = database.moodEntryDao().getAll()
                    .count { it.sourceBatchId == fixturePrefix }
                assertEquals("The temporary UI fixture must be fully removed.", 0, remainingFixtureRows)
            }
        }
    }

    private fun clickText(text: String) {
        val node = awaitText(text)
        assertNotNull("Не найден доступный элемент: $text", node)
        val root = instrumentation.uiAutomation.rootInActiveWindow
        assertNotNull("Нет активного окна приложения при нажатии: $text", root)
        assertTrue("Не удалось нажать элемент с текстом: $text", clickMatchingNode(root!!, text))
        waitForIdle()
    }

    private fun assertTextVisible(text: String) {
        assertNotNull("Не отображается текст: $text", awaitText(text))
    }

    private fun awaitText(text: String, timeoutMs: Long = 30_000): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        do {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root != null) {
                root.refresh()
                findTextNode(root, text)?.let { return it }
            }
            SystemClock.sleep(100)
        } while (SystemClock.uptimeMillis() < deadline)
        return null
    }

    private fun clickMatchingNode(node: AccessibilityNodeInfo, expected: String): Boolean {
        val matches = node.text?.toString()?.contains(expected, ignoreCase = true) == true ||
            node.contentDescription?.toString()?.contains(expected, ignoreCase = true) == true
        if (matches) {
            var target: AccessibilityNodeInfo? = node
            while (target != null) {
                if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                target = target.parent
            }
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (clickMatchingNode(child, expected)) return true
        }
        return false
    }

    private fun findTextNode(node: AccessibilityNodeInfo, expected: String): AccessibilityNodeInfo? {
        if (node.text?.toString()?.contains(expected, ignoreCase = true) == true ||
            node.contentDescription?.toString()?.contains(expected, ignoreCase = true) == true
        ) return node
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            findTextNode(child, expected)?.let { return it }
        }
        return null
    }

    private fun countTextNodes(node: AccessibilityNodeInfo, expected: String): Int {
        val matches = node.text?.toString()?.contains(expected, ignoreCase = true) == true ||
            node.contentDescription?.toString()?.contains(expected, ignoreCase = true) == true
        var count = if (matches) 1 else 0
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            count += countTextNodes(child, expected)
        }
        return count
    }

    private fun scrollForward(node: AccessibilityNodeInfo): Boolean {
        if (node.isScrollable && node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
            return true
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (scrollForward(child)) return true
        }
        return false
    }

    private fun waitForIdle() {
        instrumentation.uiAutomation.waitForIdle(1_000, 30_000)
    }

    private fun elapsedMillis(startedAtNanos: Long): Long =
        TimeUnit.NANOSECONDS.toMillis(SystemClock.elapsedRealtimeNanos() - startedAtNanos)

    private companion object {
        const val TAG = "MoodHistoryUiScale"
    }
}
