package com.mindsictrakcer.app.ui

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
            clickText("Музыка")
            assertTextVisible("Музыка")

            clickText("Настройки")
            assertTextVisible("Настройки")

            clickText("Версия и диагностика")
            assertTextVisible("Версия")
            clickText("Сообщить об ошибке")
            assertTextVisible("Предпросмотр отчёта")
            assertTextVisible("Скопировать")
            assertTextVisible("Сохранить TXT")
            clickText("Скопировать")
            val clipboard = instrumentation.targetContext
                .getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            assertTrue(
                "В буфере должен находиться полный технический отчёт",
                clipboard.primaryClip?.getItemAt(0)?.text?.contains("MINDSIC-DIAGNOSTIC") == true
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

    private fun scrollForward(node: AccessibilityNodeInfo): Boolean {
        if (node.isScrollable &&
            node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
        ) return true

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
