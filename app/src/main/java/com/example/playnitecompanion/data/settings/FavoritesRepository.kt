package com.example.playnitecompanion.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.favoritesDataStore: DataStore<Preferences> by preferencesDataStore(name = "playnite_favorites")

class FavoritesRepository(private val context: Context) {
    private val dataStore = context.applicationContext.favoritesDataStore
    private val favoritesKey = stringSetPreferencesKey("favorite_ids")

    val favorites: Flow<Set<String>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[favoritesKey]?.toSet() ?: emptySet()
        }

    suspend fun toggleFavorite(gameId: String) {
        dataStore.edit { preferences ->
            val current = preferences[favoritesKey]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(gameId)) current.remove(gameId)
            preferences[favoritesKey] = current
        }
    }

    suspend fun setFavorite(gameId: String, favorite: Boolean) {
        dataStore.edit { preferences ->
            val current = preferences[favoritesKey]?.toMutableSet() ?: mutableSetOf()
            if (favorite) current.add(gameId) else current.remove(gameId)
            preferences[favoritesKey] = current
        }
    }
}
