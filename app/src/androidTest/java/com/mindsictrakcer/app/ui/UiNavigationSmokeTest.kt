package com.mindsictrakcer.app.ui

import android.os.SystemClock
import android.view.KeyEvent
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

            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            waitForIdle()
            clickText("Музыка")
            assertTextVisible("Музыка")

            clickText("Настройки")
            assertTextVisible("Настройки")

            clickText("Проверки и уведомления")
            assertTextVisible("Расписание")
            assertTextVisible("Проверка правил")
            assertTextVisible("Тихие часы")
        }
    }

    private fun clickText(text: String) {
        val node = awaitText(text)
        assertNotNull("Не найден доступный элемент: $text", node)
        var clickable: AccessibilityNodeInfo? = node
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        assertNotNull("Элемент не поддерживает нажатие: $text", clickable)
        assertTrue("Не удалось нажать: $text", clickable!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        waitForIdle()
    }

    private fun assertTextVisible(text: String) {
        assertNotNull("Не отображается текст: $text", awaitText(text))
    }

    private fun awaitText(text: String, timeoutMs: Long = 10_000): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        do {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            val match = root?.findAccessibilityNodeInfosByText(text)
                ?.firstOrNull { node ->
                    node.text?.toString()?.contains(text, ignoreCase = true) == true ||
                        node.contentDescription?.toString()?.contains(text, ignoreCase = true) == true
                }
            if (match != null) return match
            SystemClock.sleep(200)
        } while (SystemClock.uptimeMillis() < deadline)
        return null
    }

    private fun waitForIdle() {
        instrumentation.uiAutomation.waitForIdle(1_000, 10_000)
    }
}
