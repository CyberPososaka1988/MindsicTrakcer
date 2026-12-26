package com.mindsictrakcer.app.domain.markers

import java.time.LocalDateTime

/**
 * Validates marker input without assigning a timezone or converting local wall time to an instant.
 */
object MarkerInputValidator {
    fun validate(title: String, occurredAtLocal: String): String? {
        if (title.isBlank()) return "Укажи название события."
        val parsed = runCatching { LocalDateTime.parse(occurredAtLocal.trim()) }.getOrNull()
        if (parsed == null) return "Проверь дату и время. Используй формат ISO 8601, например 2026-12-26T18:30:00."
        return null
    }
}
