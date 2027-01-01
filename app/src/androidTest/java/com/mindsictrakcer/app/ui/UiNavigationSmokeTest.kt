package com.mindsictrakcer.app.ui

import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mindsictrakcer.app.MainActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class UiNavigationSmokeTest {
    private val instrumentation
        get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun launchesAndNavigatesPrimaryScreensAndAutomation() {
        ActivityScenario.launch(MainActivity::class.java).use {
            assertTextVisible("Главная")

            clickText("Журнал")
            assertTextVisible("Журнал")

            clickText("Анализ")
            assertTextVisible("Анализ")

            clickText("Отчёты")
            assertTextVisible("Отчёты")

            clickText("Назад")
            assertTextVisible("Анализ")
            clickExactText("Музыка")
            assertTextVisible("Музыка")

            clickText("Настройки")
            assertTextVisible("Настройки")

            clickText("Версия и диагностика")
            assertTextVisible("Версия")
            clickText("Проверить и отправить технический отчёт")
            assertTextVisible("Что произошло?")
            assertTextVisible("Предпросмотр отчёта")
            assertTextVisible("Скопировать")
            assertTextVisible("Сохранить TXT")
            clickText("Скопировать")
            val containsDiagnosticReport = AtomicBoolean(false)
            instrumentation.runOnMainSync {
                val clipboard = instrumentation.targetContext
                    .getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                containsDiagnosticReport.set(
                    clipboard.primaryClip?.getItemAt(0)?.text?.contains("MINDSIC-DIAGNOSTIC") == true
                )
            }
            assertTrue(
                "В буфере должен находиться полный технический отчёт",
                containsDiagnosticReport.get()
            )
            clickText("Назад")
            assertTextVisible("Версия")
            clickText("Назад")
            assertTextVisible("Настройки")

            clickText("Проверки и уведомления")
            assertTextVisible("Расписание")
            assertTextVisible("Проверка правил")
            assertTextVisible("Тихие часы")
        }
    }

    @Test
    fun opensMusicAndStateAnalyticsDestination() {
        ActivityScenario.launch(MainActivity::class.java).use {
            clickText("Анализ")
            assertTextVisible("Анализ")
            clickText("Музыка и состояние")
            assertTextVisible("Музыка и состояние")
            assertTextVisible("Как музыка соотносится с оценками")
        }
    }

    private fun clickExactText(text: String) {
        assertNotNull("Не найден точный доступный элемент: $text", awaitExactText(text))
        val root = instrumentation.uiAutomation.rootInActiveWindow
        assertNotNull("Нет активного окна приложения при нажатии: $text", root)
        assertTrue("Не удалось нажать точный элемент с текстом: $text", clickMatchingNodeExact(root!!, text))
        waitForIdle()
    }

    private fun clickMatchingNodeExact(
        node: AccessibilityNodeInfo,
        expected: String
    ): Boolean {
        val matches = node.text?.toString() == expected ||
            node.contentDescription?.toString() == expected
        if (matches) {
            var target: AccessibilityNodeInfo? = node
            while (target != null) {
                if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                target = target.parent
            }
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (clickMatchingNodeExact(child, expected)) return true
        }
        return false
    }

    private fun awaitExactText(text: String, timeoutMs: Long = 10_000): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        do {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root != null) {
                root.refresh()
                findExactTextNode(root, text)?.let { return it }
                if (scrollForward(root)) {
                    waitForIdle()
                    continue
                }
            }
            SystemClock.sleep(200)
        } while (SystemClock.uptimeMillis() < deadline)
        return null
    }

    private fun findExactTextNode(
        node: AccessibilityNodeInfo,
        expected: String
    ): AccessibilityNodeInfo? {
        if (node.text?.toString() == expected ||
            node.contentDescription?.toString() == expected
        ) return node
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            findExactTextNode(child, expected)?.let { return it }
        }
        return null
    }

    private fun clickText(text: String) {
        assertNotNull("Не найден доступный элемент: $text", awaitText(text))
        val root = instrumentation.uiAutomation.rootInActiveWindow
        assertNotNull("Нет активного окна приложения при нажатии: $text", root)
        assertTrue("Не удалось нажать ни один элемент с текстом: $text", clickMatchingNode(root!!, text))
        waitForIdle()
    }

    private fun clickMatchingNode(
        node: AccessibilityNodeInfo,
        expected: String
    ): Boolean {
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

    private fun assertTextVisible(text: String) {
        assertNotNull("Не отображается текст: $text", awaitText(text))
    }

    private fun awaitText(text: String, timeoutMs: Long = 10_000): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        do {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root != null) {
                root.refresh()
                findTextNode(root, text)?.let { return it }
                // LazyColumn only exposes currently composed items to the accessibility tree.
                // Scroll visible scroll containers so off-screen Settings entries can be discovered.
                if (scrollForward(root)) {
                    waitForIdle()
                    continue
                }
            }
            SystemClock.sleep(200)
        } while (SystemClock.uptimeMillis() < deadline)
        return null
    }

    private fun performScrollForward(node: AccessibilityNodeInfo): Boolean {
        // API 26 requires a Looper for AccessibilityNodeInfo.performAction(ACTION_SCROLL_FORWARD).
        // The instrumentation test thread has no Looper, so run this action on a short-lived
        // HandlerThread rather than crashing before the navigation assertion can be evaluated.
        val thread = HandlerThread("accessibility-scroll").apply { start() }
        val result = AtomicBoolean(false)
        val completed = CountDownLatch(1)
        return try {
            Handler(thread.looper).post {
                try {
                    result.set(node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD))
                } finally {
                    completed.countDown()
                }
            }
            completed.await(5, TimeUnit.SECONDS) && result.get()
        } finally {
            thread.quitSafely()
        }
    }

    private fun scrollForward(node: AccessibilityNodeInfo): Boolean {
        if (node.isScrollable && performScrollForward(node)) return true

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (scrollForward(child)) return true
        }
        return false
    }

    private fun findTextNode(
        node: AccessibilityNodeInfo,
        expected: String
    ): AccessibilityNodeInfo? {
        if (node.text?.toString()?.contains(expected, ignoreCase = true) == true ||
            node.contentDescription?.toString()?.contains(expected, ignoreCase = true) == true
        ) return node

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            findTextNode(child, expected)?.let { return it }
        }
        return null
    }

    private fun waitForIdle() {
        instrumentation.uiAutomation.waitForIdle(1_000, 10_000)
    }
}
