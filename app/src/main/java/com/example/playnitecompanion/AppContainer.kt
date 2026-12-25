package com.example.playnitecompanion

import android.content.Context
import com.example.playnitecompanion.data.GameRepository
import com.example.playnitecompanion.data.cache.GamesCache
import com.example.playnitecompanion.data.remote.PlayniteApi
import com.example.playnitecompanion.data.settings.FavoritesRepository
import com.example.playnitecompanion.data.settings.SettingsRepository
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val settingsRepository = SettingsRepository(appContext)
    val favoritesRepository = FavoritesRepository(appContext)
    private val api = PlayniteApi.create()
    private val cache = GamesCache(File(appContext.filesDir, "games-cache.json"))
    val gameRepository = GameRepository(api, cache)
}
