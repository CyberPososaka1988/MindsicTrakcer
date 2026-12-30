package com.mindsictrakcer.app.domain.diagnostics

data class DiagnosticReportInput(
    val generatedAt: String,
    val appVersion: String,
    val device: String,
    val androidVersion: String,
    val androidApi: Int,
    val moodEntryCount: Int,
    val musicEventCount: Int,
    val latestSyncStatus: String?,
    val latestSyncSource: String?,
    val latestImportStatus: String?,
    val latestImportInserted: Int?,
    val latestImportDuplicates: Int?,
    val latestImportSkipped: Int?,
    val userDescription: String
)

/**
 * Builds a local diagnostic report from operational metadata only.
 *
 * The app does not keep a persistent exception log, so stack traces are
 * intentionally not fabricated or collected here.
 */
object DiagnosticReportBuilder {
    private val secretPatterns = listOf(
        Regex("(?i)(authorization\\s*[:=]\\s*bearer\\s+)[^\\s,;]+"),
        Regex("(?i)\\b(bearer\\s+)[A-Za-z0-9._~+/=-]{12,}"),
        Regex(
            """(?i)\b(oauth[_-]?token|access[_-]?token|refresh[_-]?token|client[_-]?secret|token|password|passwd|secret|api[_-]?key)\b(\s*[:=]\s*)("[^"]*"|'[^']*'|[^\s,;]+)"""
        ),
        Regex("\\by0_[A-Za-z0-9_-]{16,}\\b"),
        Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b")
    )
    private val emailPattern = Regex("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b")
    private val phonePattern = Regex("(?<!\\w)\\+?\\d[\\d .()\\-]{7,}\\d(?!\\w)")

    fun redactSensitiveText(value: String): String {
        var safe = value
        secretPatterns.forEachIndexed { index, pattern ->
            val replacement = when (index) {
                0, 1 -> "\$1[СКРЫТО]"
                2 -> "\$1\$2[СКРЫТО]"
                else -> "[СКРЫТО]"
            }
            safe = safe.replace(pattern, replacement)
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
        appendLine("Версия Android: ${input.androidVersion} (API ${input.androidApi})")
        appendLine("Количество локальных эмоциональных записей: ${input.moodEntryCount}")
        appendLine("Количество импортированных музыкальных событий: ${input.musicEventCount}")
        appendLine("Последняя синхронизация: ${input.latestSyncStatus ?: "нет данных"}")
        appendLine("Источник последней синхронизации: ${input.latestSyncSource ?: "—"}")
        appendLine("Подробности ответа синхронизации не включены: сообщение источника может содержать пользовательские данные.")
        appendLine(
            "Последний импорт CSV: " + (input.latestImportStatus ?: "нет данных") +
                (input.latestImportInserted?.let { " · добавлено $it" } ?: "") +
                (input.latestImportDuplicates?.let { " · дубликатов $it" } ?: "") +
                (input.latestImportSkipped?.let { " · пропущено $it" } ?: "")
        )
        val syncFailed = input.latestSyncStatus.equals("FAILED", ignoreCase = true)
        val importFailed = input.latestImportStatus.equals("FAILED", ignoreCase = true)
        val hasOperationalStatus = input.latestSyncStatus != null || input.latestImportStatus != null
        appendLine(
            when {
                syncFailed && importFailed -> "В последних статусах синхронизации и импорта зафиксированы сбои."
                syncFailed -> "В последнем статусе синхронизации зафиксирован сбой."
                importFailed -> "В последнем статусе импорта зафиксирован сбой."
                hasOperationalStatus -> "В последних доступных статусах синхронизации и импорта ошибка не обнаружена."
                else -> "Статусы синхронизации и импорта отсутствуют."
            }
        )
        appendLine("История исключений и stack trace: локальный журнал не ведётся; данные недоступны.")
        appendLine("Ошибки фоновых задач: отдельный локальный журнал не ведётся.")
        appendLine("Код отчёта: MINDSIC-DIAGNOSTIC")
        appendLine()
        appendLine("Описание проблемы пользователя:")
        appendLine(redactSensitiveText(input.userDescription).ifBlank { "Не указано." })
        appendLine()
        appendLine("В отчёт не включаются OAuth-токены, названия треков, исполнители, значения эмоциональных оценок, исходные CSV или имена файлов.")
    }
}
