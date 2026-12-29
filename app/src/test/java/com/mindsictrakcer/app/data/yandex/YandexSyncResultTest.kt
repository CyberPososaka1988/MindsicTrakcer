package com.mindsictrakcer.app.data.yandex

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YandexSyncResultTest {
    @Test
    fun userMessageIncludesUnresolvedTrackAndCompletenessWarnings() {
        val result = YandexSyncResult(
            received = 12,
            inserted = 8,
            duplicates = 4,
            sourceDescription = "Полнота истории не подтверждена; не удалось разрешить трековых элементов: 3"
        )

        val message = result.toUserMessage()

        assertTrue(message.contains("Элементов обработано: 12"))
        assertTrue(message.contains("добавлено: 8"))
        assertTrue(message.contains("дубликатов: 4"))
        assertTrue(message.contains("не удалось разрешить трековых элементов: 3"))
        assertTrue(message.contains("полнота истории не подтверждена"))
        assertFalse(message.contains("История получена"))
    }

    @Test
    fun userMessageStillIncludesCountsWhenSourceDescriptionIsBlank() {
        val result = YandexSyncResult(0, 0, 0, "")

        assertTrue(result.toUserMessage().contains("Элементов обработано: 0"))
    }
}
