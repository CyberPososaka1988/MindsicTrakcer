package com.mindsictrakcer.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mindsictrakcer.app.data.importer.SyncInterval
import com.mindsictrakcer.app.data.importer.CsvReminderSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.mindsicSettings by preferencesDataStore(name = "mindsic_settings")

class SettingsRepository(private val context: Context) {
    val csvExportFolderUri: Flow<String?> = context.mindsicSettings.data.map { it[CSV_EXPORT_FOLDER_URI] }

    val csvFolderAccessNeedsReauthorization: Flow<Boolean> = context.mindsicSettings.data.map { preferences ->
        preferences[CSV_FOLDER_ACCESS_NEEDS_REAUTHORIZATION] ?: false
    }

    val syncInterval: Flow<String> = context.mindsicSettings.data.map { preferences ->
        preferences[SYNC_INTERVAL] ?: DEFAULT_SYNC_INTERVAL
    }

    val csvReminderTimes: Flow<String> = context.mindsicSettings.data.map { preferences ->
        preferences[CSV_REMINDER_TIMES] ?: DEFAULT_CSV_REMINDER_TIMES
    }

    val automaticRuleChecksEnabled: Flow<Boolean> = context.mindsicSettings.data.map { preferences ->
        preferences[AUTOMATIC_RULE_CHECKS_ENABLED] ?: false
    }

    val notificationQuietHoursEnabled: Flow<Boolean> = context.mindsicSettings.data.map { preferences ->
        preferences[NOTIFICATION_QUIET_HOURS_ENABLED] ?: true
    }

    val notificationQuietHoursStart: Flow<String> = context.mindsicSettings.data.map { preferences ->
        preferences[NOTIFICATION_QUIET_HOURS_START] ?: DEFAULT_QUIET_HOURS_START
    }

    val notificationQuietHoursEnd: Flow<String> = context.mindsicSettings.data.map { preferences ->
        preferences[NOTIFICATION_QUIET_HOURS_END] ?: DEFAULT_QUIET_HOURS_END
    }

    val ruleCheckInterval: Flow<String> = context.mindsicSettings.data.map { preferences ->
        preferences[RULE_CHECK_INTERVAL] ?: DEFAULT_RULE_CHECK_INTERVAL
    }

    val dashboardWidgets: Flow<List<DashboardWidget>> = context.mindsicSettings.data.map { preferences ->
        DashboardWidgetConfig.decode(preferences[DASHBOARD_WIDGETS])
    }

    suspend fun setCsvExportFolderUri(uri: String?) {
        context.mindsicSettings.edit { preferences ->
            if (uri.isNullOrBlank()) {
                preferences.remove(CSV_EXPORT_FOLDER_URI)
                preferences.remove(CSV_FOLDER_ACCESS_NEEDS_REAUTHORIZATION)
            } else {
                if (preferences[CSV_EXPORT_FOLDER_URI] != uri) preferences[CSV_PROCESSED_FILES] = "{}"
                preferences[CSV_EXPORT_FOLDER_URI] = uri
                preferences[CSV_FOLDER_ACCESS_NEEDS_REAUTHORIZATION] = false
            }
        }
    }

    suspend fun setCsvFolderAccessNeedsReauthorization(needsReauthorization: Boolean) {
        context.mindsicSettings.edit { preferences ->
            preferences[CSV_FOLDER_ACCESS_NEEDS_REAUTHORIZATION] = needsReauthorization
        }
    }

    suspend fun processedCsvFingerprint(documentId: String): String? {
        val encoded = context.mindsicSettings.data.first()[CSV_PROCESSED_FILES] ?: "{}"
        return runCatching { JSONObject(encoded).optString(documentId).takeIf { it.isNotBlank() } }.getOrNull()
    }

    suspend fun markCsvFileProcessed(documentId: String, fingerprint: String) {
        context.mindsicSettings.edit { preferences ->
            val json = runCatching { JSONObject(preferences[CSV_PROCESSED_FILES] ?: "{}") }.getOrElse { JSONObject() }
            json.put(documentId, fingerprint)
            preferences[CSV_PROCESSED_FILES] = json.toString()
        }
    }

    suspend fun setSyncInterval(value: String) {
        SyncInterval.parse(value)
        context.mindsicSettings.edit { preferences ->
            preferences[SYNC_INTERVAL] = value.trim()
        }
    }

    suspend fun setCsvReminderTimes(value: String) {
        CsvReminderSchedule.parse(value)
        context.mindsicSettings.edit { preferences ->
            preferences[CSV_REMINDER_TIMES] = value.trim()
        }
    }

    suspend fun setDashboardWidgets(widgets: List<DashboardWidget>) {
        val serialized = DashboardWidgetConfig.encode(widgets)
        context.mindsicSettings.edit { preferences ->
            preferences[DASHBOARD_WIDGETS] = serialized
        }
    }

    /**
     * Restores backup-owned preferences in one DataStore transaction.
     * Older archives without a dashboard field leave the current dashboard untouched.
     */
    suspend fun restoreBackupSettings(
        syncInterval: String,
        dashboardWidgets: List<DashboardWidget>?
    ) {
        SyncInterval.parse(syncInterval)
        val serializedWidgets = dashboardWidgets?.let(DashboardWidgetConfig::encode)
        context.mindsicSettings.edit { preferences ->
            preferences[SYNC_INTERVAL] = syncInterval.trim()
            if (serializedWidgets != null) {
                preferences[DASHBOARD_WIDGETS] = serializedWidgets
            }
        }
    }

    suspend fun setAutomaticRuleChecksEnabled(enabled: Boolean) {
        context.mindsicSettings.edit { preferences ->
            preferences[AUTOMATIC_RULE_CHECKS_ENABLED] = enabled
        }
    }

    suspend fun setNotificationQuietHours(enabled: Boolean, start: String, end: String) {
        java.time.LocalTime.parse(start.trim())
        java.time.LocalTime.parse(end.trim())
        context.mindsicSettings.edit { preferences ->
            preferences[NOTIFICATION_QUIET_HOURS_ENABLED] = enabled
            preferences[NOTIFICATION_QUIET_HOURS_START] = start.trim()
            preferences[NOTIFICATION_QUIET_HOURS_END] = end.trim()
        }
    }

    suspend fun setRuleCheckInterval(value: String) {
        SyncInterval.parse(value)
        context.mindsicSettings.edit { preferences ->
            preferences[RULE_CHECK_INTERVAL] = value.trim()
        }
    }

    suspend fun setRuleAutomationSettings(
        enabled: Boolean,
        quietHoursEnabled: Boolean,
        quietHoursStart: String,
        quietHoursEnd: String,
        interval: String
    ) {
        SyncInterval.parse(interval)
        val start = java.time.LocalTime.parse(quietHoursStart.trim())
        val end = java.time.LocalTime.parse(quietHoursEnd.trim())
        require(start != end) { "Начало и конец тихих часов должны отличаться." }
        context.mindsicSettings.edit { preferences ->
            preferences[AUTOMATIC_RULE_CHECKS_ENABLED] = enabled
            preferences[NOTIFICATION_QUIET_HOURS_ENABLED] = quietHoursEnabled
            preferences[NOTIFICATION_QUIET_HOURS_START] = quietHoursStart.trim()
            preferences[NOTIFICATION_QUIET_HOURS_END] = quietHoursEnd.trim()
            preferences[RULE_CHECK_INTERVAL] = interval.trim()
        }
    }

    companion object {
        const val DEFAULT_CSV_REMINDER_TIMES = "09:00,15:00,22:00"
        private val CSV_REMINDER_TIMES = stringPreferencesKey("csv_reminder_times")
        const val DEFAULT_SYNC_INTERVAL = "24:00:00"
        const val DEFAULT_RULE_CHECK_INTERVAL = "24:00:00"
        const val DEFAULT_QUIET_HOURS_START = "22:00"
        const val DEFAULT_QUIET_HOURS_END = "08:00"
        private val CSV_EXPORT_FOLDER_URI = stringPreferencesKey("mind_tracker_csv_folder_uri")
        private val CSV_PROCESSED_FILES = stringPreferencesKey("mind_tracker_csv_processed_files")
        private val CSV_FOLDER_ACCESS_NEEDS_REAUTHORIZATION = androidx.datastore.preferences.core.booleanPreferencesKey("mind_tracker_csv_folder_access_needs_reauthorization")
        private val SYNC_INTERVAL = stringPreferencesKey("yandex_sync_interval")
        private val AUTOMATIC_RULE_CHECKS_ENABLED = androidx.datastore.preferences.core.booleanPreferencesKey("automatic_rule_checks_enabled")
        private val NOTIFICATION_QUIET_HOURS_ENABLED = androidx.datastore.preferences.core.booleanPreferencesKey("notification_quiet_hours_enabled")
        private val NOTIFICATION_QUIET_HOURS_START = stringPreferencesKey("notification_quiet_hours_start")
        private val NOTIFICATION_QUIET_HOURS_END = stringPreferencesKey("notification_quiet_hours_end")
        private val RULE_CHECK_INTERVAL = stringPreferencesKey("rule_check_interval")
        private val DASHBOARD_WIDGETS = stringPreferencesKey("dashboard_widget_order")
    }
}
