package com.example.playnitecompanion.data

import com.example.playnitecompanion.data.cache.CachedLibrary
import com.example.playnitecompanion.data.cache.GamesCache
import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.data.remote.PlayniteApi
import com.example.playnitecompanion.data.remote.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable

/** Outcome of a library refresh, including the cached fallback when the refresh fails. */
sealed interface FetchResult {
    data class Success(val games: List<Game>, val savedAtMillis: Long) : FetchResult
    data class Failure(val message: String, val cached: CachedLibrary?) : FetchResult
}

/** Coordinates remote library fetches with the on-disk cache. */
class GameRepository(
    private val api: PlayniteApi,
    private val cache: GamesCache,
) : Closeable {

    fun cachedLibrary(serverUrl: String? = null): CachedLibrary? {
        if (serverUrl == null) return cache.load()
        val normalized = ServerUrl.normalize(serverUrl) ?: return null
        return cache.load()?.takeIf { isUsableFor(it, normalized) }
    }

    suspend fun fetchGames(serverUrl: String): FetchResult = withContext(Dispatchers.IO) {
        val normalized = ServerUrl.normalize(serverUrl)
        try {
            val games = api.getGames(serverUrl)
            val now = System.currentTimeMillis()
            cache.save(games, now, normalized)
            FetchResult.Success(games, now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FetchResult.Failure(e.toUserMessage(), cachedLibrary(normalized))
        }
    }

    suspend fun testConnection(serverUrl: String): Result<Int> = api.testConnection(serverUrl)

    fun coverUrl(serverUrl: String, gameId: String): String = api.coverUrl(serverUrl, gameId)

    override fun close() {
        api.close()
    }

    private fun isUsableFor(cached: CachedLibrary, normalizedUrl: String): Boolean =
        cached.serverUrl == null || cached.serverUrl == normalizedUrl
}

