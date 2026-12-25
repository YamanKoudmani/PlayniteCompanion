package dev.knour.playnitecompanion

import android.content.Context
import dev.knour.playnitecompanion.data.GameRepository
import dev.knour.playnitecompanion.data.cache.GamesCache
import dev.knour.playnitecompanion.data.discovery.ServerDiscovery
import dev.knour.playnitecompanion.data.remote.PlayniteApi
import dev.knour.playnitecompanion.data.settings.FavoritesRepository
import dev.knour.playnitecompanion.data.settings.SettingsRepository
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val settingsRepository = SettingsRepository(appContext)
    val favoritesRepository = FavoritesRepository(appContext)
    private val api = PlayniteApi.create()
    private val cache = GamesCache(
        directory = File(appContext.filesDir, "games-cache"),
        legacyFile = File(appContext.filesDir, "games-cache.json"),
    )
    val gameRepository = GameRepository(api, cache)
    val serverDiscovery = ServerDiscovery()
}