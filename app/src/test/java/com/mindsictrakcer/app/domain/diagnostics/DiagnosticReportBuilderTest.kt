package com.mindsictrakcer.app.domain.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportBuilderTest {
    @Test
    fun reportContainsOperationalStatusButNotPrivateContent() {
        val report = DiagnosticReportBuilder.build(
            DiagnosticReportInput(
                generatedAt = "2026-12-30T10:00:00Z",
                appVersion = "0.1.0",
                device = "Test Device",
                androidVersion = "16",
                androidApi = 36,
                moodEntryCount = 12,
                musicEventCount = 34,
                latestSyncStatus = "FAILED",
                latestSyncSource = "YANDEX",
                latestImportStatus = "COMPLETED",
                latestImportInserted = 4,
                latestImportDuplicates = 2,
                latestImportSkipped = 1,
                userDescription = "token=super-secret-value; contact me@example.com; +1 212 555 0199"
            )
        )

        assertTrue(report.contains("Версия Android: 16 (API 36)"))
        assertTrue(report.contains("Последняя синхронизация: FAILED"))
        assertTrue(report.contains("Источник последней синхронизации: YANDEX"))
        assertTrue(report.contains("Последний импорт CSV: COMPLETED · добавлено 4 · дубликатов 2 · пропущено 1"))
        assertTrue(report.contains("В последнем статусе синхронизации зафиксирован сбой."))
        assertTrue(report.contains("История исключений и stack trace: локальный журнал не ведётся"))
        assertTrue(report.contains("Подробности ответа синхронизации не включены"))
        assertTrue(report.contains("Ошибки фоновых задач: отдельный локальный журнал не ведётся"))
        assertFalse(report.contains("super-secret-value"))
        assertFalse(report.contains("me@example.com"))
        assertFalse(report.contains("+1 212 555 0199"))
    }

    @Test
    fun sanitizerRedactsNamedSecretsBearerYandexTokenAndJwt() {
        val jwt = "eyJabcdefghijk.abcdefghijk.abcdefghijk"
        val sanitized = DiagnosticReportBuilder.redactSensitiveText(
            "oauth_token=abc1234567890 client_secret='secret-value' " +
                "y0_abcdefghijklmnopqrstuvwxyz Bearer abcdefghijklmnop $jwt"
        )

        listOf(
            "abc1234567890",
            "secret-value",
            "y0_abcdefghijklmnopqrstuvwxyz",
            "abcdefghijklmnop",
            jwt
        ).forEach { assertFalse("Secret leaked: $it", sanitized.contains(it)) }
        assertTrue(sanitized.contains("[СКРЫТО]"))
    }

    @Test
    fun blankDescriptionUsesExplicitFallbackAndMissingStatusesAreClear() {
        val report = DiagnosticReportBuilder.build(
            DiagnosticReportInput(
                generatedAt = "now",
                appVersion = "test",
                device = "test",
                androidVersion = "16",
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

        assertTrue(report.contains("Последняя синхронизация: нет данных"))
        assertTrue(report.contains("Статусы синхронизации и импорта отсутствуют."))
        assertTrue(report.contains("Последний импорт CSV: нет данных"))
        assertTrue(report.contains("Описание проблемы пользователя:\nНе указано."))
    }
}
