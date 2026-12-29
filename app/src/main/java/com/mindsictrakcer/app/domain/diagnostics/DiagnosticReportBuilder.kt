package com.mindsictrakcer.app.domain.diagnostics

data class DiagnosticReportInput(
    val generatedAt: String,
    val appVersion: String,
    val device: String,
    val androidApi: Int,
    val moodEntryCount: Int,
    val musicEventCount: Int,
    val latestSyncStatus: String?,
    val latestSyncSource: String?,
    val latestSyncMessage: String?,
    val latestImportStatus: String?,
    val latestImportInserted: Int?,
    val latestImportDuplicates: Int?,
    val latestImportSkipped: Int?,
    val userDescription: String
)

/** Builds a local, privacy-conscious report from operational metadata only. */
object DiagnosticReportBuilder {
    private val secretPatterns = listOf(
        Regex("(?i)(authorization\\s*[:=]\\s*bearer\\s+)[^\\s,;]+"),
        Regex("(?i)\\b(bearer\\s+)[A-Za-z0-9._~+/=-]{12,}"),
        Regex("(?i)\\b(oauth[_-]?token|access[_-]?token|refresh[_-]?token|token|password|passwd|secret|api[_-]?key)\\b(\\s*[:=]\\s*)(\"[^\"]*\"|'[^']*'|[^\\s,;]+)"),
        Regex("\\by0_[A-Za-z0-9_-]{16,}\\b"),
        Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b")
    )
    private val emailPattern = Regex("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b")
    private val phonePattern = Regex("(?<!\\w)\\+?\\d[\\d .()\\-]{7,}\\d(?!\\w)")

    fun redactSensitiveText(value: String): String {
        var safe = value
        secretPatterns.forEach { pattern ->
            safe = when (pattern.pattern) {
                secretPatterns[0].pattern -> safe.replace(pattern, "$1[СКРЫТО]")
                secretPatterns[1].pattern -> safe.replace(pattern, "$1[СКРЫТО]")
                secretPatterns[2].pattern -> safe.replace(pattern, "$1$2[СКРЫТО]")
                else -> safe.replace(pattern, "[СКРЫТО]")
            }
        }
        return safe
            .replace(emailPattern, "[адрес скрыт]")
            .replace(phonePattern, "[номер скрыт]")
    }

    fun build(input: DiagnosticReportInput): String = buildString {
        appendLine("MindsicTrakcer — технический отчёт")
        appendLine("Время: ${input.generatedAt}")
        appendLine("Версия приложения: ${input.appVersion}")
        appendLine("Устройство: ${input.device}")
        appendLine("Android API: ${input.androidApi}")
        appendLine("Количество локальных эмоциональных записей: ${input.moodEntryCount}")
        appendLine("Количество импортированных музыкальных событий: ${input.musicEventCount}")
        appendLine("Последняя синхронизация: ${input.latestSyncStatus ?: "нет данных"}")
        appendLine("Источник последней синхронизации: ${input.latestSyncSource ?: "—"}")
        input.latestSyncMessage?.takeIf(String::isNotBlank)?.let {
            appendLine("Сообщение синхронизации: ${redactSensitiveText(it)}")
        }
        appendLine(
            "Последний импорт CSV: " + (input.latestImportStatus ?: "нет данных") +
                (input.latestImportInserted?.let { " · добавлено $it" } ?: "") +
                (input.latestImportDuplicates?.let { " · дубликатов $it" } ?: "") +
                (input.latestImportSkipped?.let { " · пропущено $it" } ?: "")
        )
        appendLine("История исключений и stack trace: локальный журнал не ведётся; данные недоступны.")
        appendLine("Код отчёта: MINDSIC-DIAGNOSTIC")
        appendLine()
        appendLine("Описание проблемы пользователя:")
        appendLine(redactSensitiveText(input.userDescription).ifBlank { "Не указано." })
        appendLine()
        appendLine("В отчёт не включаются OAuth-токены, названия треков, исполнители, значения эмоциональных оценок или содержимое CSV.")
    }
}
