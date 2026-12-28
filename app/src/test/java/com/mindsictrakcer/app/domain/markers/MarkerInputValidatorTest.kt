package com.mindsictrakcer.app.domain.markers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarkerInputValidatorTest {
    @Test
    fun acceptsLocalIsoDateTimeWithoutAddingZone() {
        assertNull(MarkerInputValidator.validate("Встреча", "2026-12-26T18:30:00"))
    }

    @Test
    fun rejectsBlankTitle() {
        assertEquals("Укажи название события.", MarkerInputValidator.validate("  ", "2026-12-26T18:30:00"))
    }

    @Test
    fun rejectsInvalidLocalDateTime() {
        assertEquals(
            "Проверь дату и время. Используй формат ISO 8601, например 2026-12-26T18:30:00.",
            MarkerInputValidator.validate("Встреча", "26.12.2026 18:30")
        )
    }
}
