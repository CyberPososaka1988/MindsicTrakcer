package com.mindsictrakcer.app.domain.notifications

/**
 * Resolves only explicitly supplied values. Missing/unknown variables are omitted or replaced
 * with a caller-provided fallback; raw variable names are never shown to the user.
 */
object NotificationTemplateRenderer {
    private val variablePattern = Regex("\\$([А-Яа-яЁёA-Za-z0-9_]+)\\$")

    fun render(
        template: String,
        values: Map<String, String?>,
        fallbacks: Map<String, String> = emptyMap()
    ): String {
        val replaced = variablePattern.replace(template) { match ->
            val key = match.groupValues[1]
            values[key]?.takeIf { it.isNotBlank() } ?: fallbacks[key].orEmpty()
        }
        return replaced
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex(" +([,.!?;:])"), "\\$1")
            .replace(Regex("([,;:]) +([,.!?;:])"), "\\$1")
            .replace(Regex(" {2,}"), " ")
            .trim()
    }
}
