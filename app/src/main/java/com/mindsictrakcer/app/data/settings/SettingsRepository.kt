package com.mindsictrakcer.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mindsictrakcer.app.data.importer.SyncInterval
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mindsicSettings by preferencesDataStore(name = "mindsic_settings")

class SettingsRepository(private val context: Context) {
    val syncInterval: Flow<String> = context.mindsicSettings.data.map { preferences ->
        preferences[SYNC_INTERVAL] ?: DEFAULT_SYNC_INTERVAL
    }

    suspend fun setSyncInterval(value: String) {
        SyncInterval.parse(value)
        context.mindsicSettings.edit { preferences ->
            preferences[SYNC_INTERVAL] = value.trim()
        }
    }

    companion object {
        const val DEFAULT_SYNC_INTERVAL = "24:00:00"
        private val SYNC_INTERVAL = stringPreferencesKey("yandex_sync_interval")
    }
}
