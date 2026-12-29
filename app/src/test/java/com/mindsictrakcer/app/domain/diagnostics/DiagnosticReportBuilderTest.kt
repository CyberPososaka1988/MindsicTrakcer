package com.mindsictrakcer.app.domain.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportBuilderTest {
    @Test
    fun reportContainsOperationalStatusButNotPrivateContent() {
        val report = DiagnosticReportBuilder.build(
            DiagnosticReportInput(
                generatedAt = "2026-12-29T12:00:00Z",
                appVersion = "0.1.0",
                device = "Test Device",
                androidApi = 36,
                moodEntryCount = 12,
                musicEventCount = 34,
                latestSyncStatus = "FAILED",
                latestSyncSource = "YANDEX",
                latestSyncMessage = "Authorization: Bearer abcdefghijklmnop",
                latestImportStatus = "COMPLETED",
                latestImportInserted = 4,
                latestImportDuplicates = 2,
                latestImportSkipped = 1,
                userDescription = "token=super-secret-value; contact me@example.com; +1 212 555 0199"
            )
        )

        assertTrue(report.contains("Последняя синхронизация: FAILED"))
        assertTrue(report.contains("Последний импорт CSV: COMPLETED · добавлено 4 · дубликатов 2 · пропущено 1"))
        assertTrue(report.contains("История исключений и stack trace: локальный журнал не ведётся"))
        assertFalse(report.contains("abcdefghijklmnop"))
        assertFalse(report.contains("super-secret-value"))
        assertFalse(report.contains("me@example.com"))
        assertFalse(report.contains("+1 212 555 0199"))
    }

    @Test
    fun sanitizerRedactsNamedAndYandexTokenFormats() {
        val sanitized = DiagnosticReportBuilder.redactSensitiveText(
            "oauth_token=abc1234567890 y0_abcdefghijklmnopqrstuvwxyz"
        )
        assertFalse(sanitized.contains("abc1234567890"))
        assertFalse(sanitized.contains("y0_abcdefghijklmnopqrstuvwxyz"))
        assertTrue(sanitized.contains("[СКРЫТО]"))
    }

    @Test
    fun blankDescriptionUsesExplicitFallback() {
        val report = DiagnosticReportBuilder.build(
            DiagnosticReportInput(
                generatedAt = "now",
                appVersion = "test",
                device = "test",
                androidApi = 36,
                moodEntryCount = 0,
                musicEventCount = 0,
                latestSyncStatus = null,
                latestSyncSource = null,
                latestSyncMessage = null,
                latestImportStatus = null,
                latestImportInserted = null,
                latestImportDuplicates = null,
                latestImportSkipped = null,
                userDescription = "  "
            )
        )
        assertTrue(report.contains("Описание проблемы пользователя:\nНе указано."))
    }
}
