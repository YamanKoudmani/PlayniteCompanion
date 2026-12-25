package dev.knour.playnitecompanion.data

import dev.knour.playnitecompanion.data.cache.CachedLibrary
import dev.knour.playnitecompanion.data.cache.GamesCache
import dev.knour.playnitecompanion.data.model.ActionResponse
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.GameDetail
import dev.knour.playnitecompanion.data.model.PairResponse
import dev.knour.playnitecompanion.data.model.ServerHealth
import dev.knour.playnitecompanion.data.model.ServerInfo
import dev.knour.playnitecompanion.data.remote.PlayniteApi
import dev.knour.playnitecompanion.data.remote.PlayniteApiException
import dev.knour.playnitecompanion.data.remote.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable

/** Outcome of a library refresh, including the cached fallback when the refresh fails. */
sealed interface FetchResult {
    data class Success(val games: List<Game>, val savedAtMillis: Long) : FetchResult
    data class Failure(
        val message: String,
        val cached: CachedLibrary?,
        val unauthorized: Boolean = false,
    ) : FetchResult
}

/** Coordinates remote library fetches with the per-server on-disk cache. */
class GameRepository(
    private val api: PlayniteApi,
    private val cache: GamesCache,
) : Closeable {

    fun cachedLibrary(serverUrl: String): CachedLibrary? = cache.load(serverUrl)

    suspend fun fetchGames(serverUrl: String, token: String): FetchResult = withContext(Dispatchers.IO) {
        try {
            val games = api.getGames(serverUrl, token)
            val now = System.currentTimeMillis()
            cache.save(games, now, serverUrl)
            FetchResult.Success(games, now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val unauthorized = e is PlayniteApiException && e.isUnauthorized
            FetchResult.Failure(e.toUserMessage(), cache.load(serverUrl), unauthorized)
        }
    }

    suspend fun fetchGameDetail(serverUrl: String, token: String, gameId: String): Result<GameDetail> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(api.getGameDetail(serverUrl, token, gameId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun testConnection(serverUrl: String): Result<ServerHealth> = api.testConnection(serverUrl)

    suspend fun pair(serverUrl: String, code: String, deviceName: String): Result<PairResponse> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(api.pair(serverUrl, code, deviceName))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun launchGame(serverUrl: String, token: String, gameId: String): Result<ActionResponse> =
        action { api.launchGame(serverUrl, token, gameId) }

    suspend fun installGame(serverUrl: String, token: String, gameId: String): Result<ActionResponse> =
        action { api.installGame(serverUrl, token, gameId) }

    suspend fun getInfo(serverUrl: String, token: String): Result<ServerInfo> =
        action { api.getInfo(serverUrl, token) }

    fun coverUrl(serverUrl: String, gameId: String, token: String = ""): String =
        api.coverUrl(serverUrl, gameId, token)

    private suspend fun <T> action(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun close() {
        api.close()
    }
}