package dev.knour.playnitecompanion.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.knour.playnitecompanion.data.ServerUrl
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
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val PC_MAC = stringPreferencesKey("pc_mac")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SERVER_NAME = stringPreferencesKey("server_name")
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
                authToken = preferences[Keys.AUTH_TOKEN].orEmpty(),
                pcMacAddress = preferences[Keys.PC_MAC].orEmpty(),
                onboardingCompleted = preferences[Keys.ONBOARDING_COMPLETED] ?: false,
                serverName = preferences[Keys.SERVER_NAME].orEmpty(),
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

    suspend fun setAuthToken(token: String) {
        dataStore.edit { preferences -> preferences[Keys.AUTH_TOKEN] = token }
    }

    suspend fun setPcMacAddress(mac: String) {
        dataStore.edit { preferences -> preferences[Keys.PC_MAC] = mac }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.ONBOARDING_COMPLETED] = completed }
    }

    /** Stores everything returned by a successful pairing and marks onboarding complete. */
    suspend fun completePairing(
        serverUrl: String,
        authToken: String,
        pcMacAddress: String,
        serverName: String,
    ): Boolean {
        val normalized = ServerUrl.normalize(serverUrl) ?: return false
        dataStore.edit { preferences ->
            preferences[Keys.SERVER_URL] = normalized
            preferences[Keys.AUTH_TOKEN] = authToken
            preferences[Keys.PC_MAC] = pcMacAddress
            preferences[Keys.SERVER_NAME] = serverName
            preferences[Keys.ONBOARDING_COMPLETED] = true
        }
        return true
    }

    /** Forgets the paired bridge, forcing the guided setup screen on next navigation. */
    suspend fun clearConnection() {
        dataStore.edit { preferences ->
            preferences.remove(Keys.SERVER_URL)
            preferences.remove(Keys.AUTH_TOKEN)
            preferences.remove(Keys.PC_MAC)
            preferences.remove(Keys.SERVER_NAME)
            preferences[Keys.ONBOARDING_COMPLETED] = false
        }
    }
}