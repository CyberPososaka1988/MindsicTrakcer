package com.mindsictrakcer.app.domain.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTemplateRendererTest {
    @Test
    fun substitutesKnownVariables() {
        assertEquals(
            "Исполнитель: Radiohead; изменений: 25%.",
            NotificationTemplateRenderer.render(
                "Исполнитель: \$исполнитель$; изменений: \$процент_изменения$.",
                mapOf("исполнитель" to "Radiohead", "процент_изменения" to "25%")
            )
        )
    }

    @Test
    fun missingVariablesUseFallbackOrDisappearWithoutExposingNames() {
        val result = NotificationTemplateRenderer.render(
            "Настроение: \$настроение$. Музыка: \$исполнитель$!",
            mapOf("настроение" to null, "исполнитель" to ""),
            mapOf("настроение" to "нет оценки")
        )
        assertEquals("Настроение: нет оценки. Музыка:!", result)
        assertEquals(false, result.contains("исполнитель"))
    }

    @Test
    fun unknownVariablesAreRemovedAndWhitespaceIsCleaned() {
        assertEquals(
            "Новая сводка.",
            NotificationTemplateRenderer.render("Новая \$неизвестно$ сводка.", emptyMap())
        )
    }

    @Test
    fun preservesOrdinaryDollarAmounts() {
        assertEquals("Цена \$10.", NotificationTemplateRenderer.render("Цена \$10.", emptyMap()))
    }
}
