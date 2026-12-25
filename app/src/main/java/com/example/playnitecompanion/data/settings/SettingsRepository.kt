package com.example.playnitecompanion.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.playnitecompanion.data.ServerUrl
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "playnite_settings")

class SettingsRepository(private val context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val GRID_VIEW = booleanPreferencesKey("grid_view")
    }

    val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            AppSettings(
                serverUrl = preferences[Keys.SERVER_URL]?.let { ServerUrl.normalize(it) } ?: ServerUrl.DEFAULT,
                gridView = preferences[Keys.GRID_VIEW] ?: true,
            )
        }

    suspend fun setServerUrl(raw: String): Boolean {
        val normalized = ServerUrl.normalize(raw) ?: return false
        dataStore.edit { preferences ->
            preferences[Keys.SERVER_URL] = normalized
        }
        return true
    }

    suspend fun resetServerUrl() {
        dataStore.edit { preferences ->
            preferences[Keys.SERVER_URL] = ServerUrl.DEFAULT
        }
    }

    suspend fun setGridView(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.GRID_VIEW] = enabled
        }
    }
}
