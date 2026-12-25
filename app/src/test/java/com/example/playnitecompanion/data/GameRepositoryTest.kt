package com.example.playnitecompanion.data

import com.example.playnitecompanion.data.cache.GamesCache
import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.data.remote.PlayniteApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GameRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun apiWith(engine: MockEngine): PlayniteApi {
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        explicitNulls = false
                    }
                )
            }
        }
        return PlayniteApi(client)
    }

    private fun cacheFile(): File = File(tempFolder.root, "library-cache.json")

    private fun repositoryWith(engine: MockEngine): GameRepository =
        GameRepository(apiWith(engine), GamesCache(cacheFile()))

    private fun jsonHeaders() =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    @Test
    fun fetchGames_success_savesToCacheAndReturnsSuccess() = runTest {
        val body = """
            [
              {
                "Id": "g1",
                "Name": "Hades",
                "Source": {"Id": "s1", "Name": "Steam"},
                "Platforms": [{"Id": "p1", "Name": "PC (Windows)"}],
                "Playtime": 605889
              },
              {
                "Id": "g2",
                "Name": "Celeste",
                "Playtime": 0
              }
            ]
        """.trimIndent()
        val cache = GamesCache(cacheFile())
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders())
                }
            ),
            cache,
        )

        val before = System.currentTimeMillis()
        repository.use {
            val result = repository.fetchGames("192.168.1.222:9999/")
            val after = System.currentTimeMillis()

            assertTrue(result is FetchResult.Success)
            val success = result as FetchResult.Success
            assertEquals(2, success.games.size)
            assertEquals("Hades", success.games[0].name)
            assertEquals("Steam", success.games[0].sourceName)
            assertEquals(605889.0, success.games[0].playtimeSeconds!!, 0.0)
            assertTrue(success.savedAtMillis in before..after)

            val cached = cache.load()
            assertNotNull(cached)
            assertEquals(success.savedAtMillis, cached!!.savedAtMillis)
            assertEquals(success.games, cached.games)
            assertEquals("http://192.168.1.222:9999", cached.serverUrl)
            assertEquals(cached, repository.cachedLibrary())
            assertEquals(cached, repository.cachedLibrary("192.168.1.222:9999/"))
        }
    }

    @Test
    fun fetchGames_success_savesNormalizedServerUrl() = runTest {
        val cache = GamesCache(cacheFile())
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
                }
            ),
            cache,
        )

        repository.use {
            val result = repository.fetchGames("http://192.168.1.222:9999/")

            assertTrue(result is FetchResult.Success)
            val cached = cache.load()
            assertNotNull(cached)
            assertEquals("http://192.168.1.222:9999", cached!!.serverUrl)
        }
    }

    @Test
    fun fetchGames_failure_returnsMessageAndCachedLibrary() = runTest {
        val cachedGames = listOf(
            Game(id = "cached-1", name = "Hades", playtimeSeconds = 1234.0),
            Game(id = "cached-2", name = "Celeste"),
        )
        val cache = GamesCache(cacheFile())
        cache.save(cachedGames, savedAtMillis = 1_600_000_000_000L)

        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(
                        content = """{"error":"bridge error"}""",
                        status = HttpStatusCode.InternalServerError,
                        headers = jsonHeaders(),
                    )
                }
            ),
            cache,
        )

        repository.use {
            val result = repository.fetchGames("http://192.168.1.222:9999")

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals("Server returned HTTP 500.", failure.message)
            val fallback = failure.cached
            assertNotNull(fallback)
            assertEquals(1_600_000_000_000L, fallback!!.savedAtMillis)
            assertEquals(cachedGames, fallback.games)
            assertEquals(fallback, cache.load())
        }
    }

    @Test
    fun fetchGames_failureWithCacheFromSameServer_returnsCachedLibrary() = runTest {
        val cachedGames = listOf(
            Game(id = "cached-1", name = "Hades", playtimeSeconds = 1234.0),
            Game(id = "cached-2", name = "Celeste"),
        )
        val cache = GamesCache(cacheFile())
        cache.save(
            cachedGames,
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = "http://192.168.1.222:9999",
        )
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(
                        content = """{"error":"bridge error"}""",
                        status = HttpStatusCode.InternalServerError,
                        headers = jsonHeaders(),
                    )
                }
            ),
            cache,
        )

        repository.use {
            val result = repository.fetchGames("192.168.1.222:9999/")

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals("Server returned HTTP 500.", failure.message)
            val fallback = failure.cached
            assertNotNull(fallback)
            assertEquals(1_600_000_000_000L, fallback!!.savedAtMillis)
            assertEquals(cachedGames, fallback.games)
            assertEquals("http://192.168.1.222:9999", fallback.serverUrl)
        }
    }

    @Test
    fun fetchGames_failureWithCacheFromDifferentServer_returnsFailureWithNullCache() = runTest {
        val cache = GamesCache(cacheFile())
        cache.save(
            listOf(Game(id = "other-1", name = "Other Server Game")),
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = "http://192.168.1.100:9999",
        )
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(
                        content = """{"error":"bridge error"}""",
                        status = HttpStatusCode.InternalServerError,
                        headers = jsonHeaders(),
                    )
                }
            ),
            cache,
        )

        repository.use {
            val result = repository.fetchGames("http://192.168.1.222:9999")

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals("Server returned HTTP 500.", failure.message)
            assertNull(failure.cached)
            val stillCached = cache.load()
            assertNotNull(stillCached)
            assertEquals("http://192.168.1.100:9999", stillCached!!.serverUrl)
        }
    }

    @Test
    fun fetchGames_failureWithLegacyCacheWithoutServerUrl_returnsCachedLibrary() = runTest {
        val cachedGames = listOf(Game(id = "legacy-1", name = "Hades"))
        val cache = GamesCache(cacheFile())
        cache.save(cachedGames, savedAtMillis = 99L)

        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(
                        content = "missing",
                        status = HttpStatusCode.NotFound,
                        headers = jsonHeaders(),
                    )
                }
            ),
            cache,
        )

        repository.use {
            val result = repository.fetchGames("http://192.168.1.222:9999")

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            val fallback = failure.cached
            assertNotNull(fallback)
            assertEquals(99L, fallback!!.savedAtMillis)
            assertEquals(cachedGames, fallback.games)
            assertNull(fallback.serverUrl)
        }
    }

    @Test
    fun fetchGames_failureWithoutCache_returnsFailureWithNullCache() = runTest {
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = "missing",
                    status = HttpStatusCode.NotFound,
                    headers = jsonHeaders(),
                )
            }
        )

        repository.use {
            val result = repository.fetchGames("http://192.168.1.222:9999")

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals(
                "The server did not recognise the request (HTTP 404). Check the address and port.",
                failure.message,
            )
            assertNull(failure.cached)
        }
    }

    @Test
    fun fetchGames_invalidAddress_returnsFailureWithCachedLibrary() = runTest {
        val cachedGames = listOf(Game(id = "cached-1", name = "Hades"))
        val cache = GamesCache(cacheFile())
        cache.save(cachedGames, savedAtMillis = 42L)

        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
                }
            ),
            cache,
        )

        repository.use {
            val result = repository.fetchGames("   ")

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals(
                "Invalid server address. Use a format like http://192.168.1.222:9999.",
                failure.message,
            )
            assertNotNull(failure.cached)
            assertEquals(42L, failure.cached!!.savedAtMillis)
            assertEquals(cachedGames, failure.cached!!.games)
        }
    }

    @Test
    fun cachedLibrary_withSameNormalizedServerUrl_returnsCachedLibrary() {
        val cache = GamesCache(cacheFile())
        cache.save(
            listOf(Game(id = "game-1", name = "Hades")),
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = "http://192.168.1.222:9999",
        )
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
                }
            ),
            cache,
        )

        repository.use {
            val loaded = cache.load()
            assertNotNull(loaded)
            assertEquals(loaded, repository.cachedLibrary("192.168.1.222:9999/"))
            assertEquals(loaded, repository.cachedLibrary("http://192.168.1.222:9999"))
        }
    }

    @Test
    fun cachedLibrary_withDifferentServerUrl_returnsNull() {
        val cache = GamesCache(cacheFile())
        cache.save(
            listOf(Game(id = "game-1", name = "Hades")),
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = "http://192.168.1.222:9999",
        )
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
                }
            ),
            cache,
        )

        repository.use {
            assertNull(repository.cachedLibrary("http://192.168.1.100:9999"))
            assertNull(repository.cachedLibrary("http://192.168.1.222:9998"))
        }
    }

    @Test
    fun cachedLibrary_withNullServerUrl_returnsWhateverIsCached() {
        val cache = GamesCache(cacheFile())
        cache.save(
            listOf(Game(id = "game-1", name = "Hades")),
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = "http://192.168.1.222:9999",
        )
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
                }
            ),
            cache,
        )

        repository.use {
            val loaded = cache.load()
            assertNotNull(loaded)
            assertEquals(loaded, repository.cachedLibrary())
            assertEquals(loaded, repository.cachedLibrary(null))
        }
    }

    @Test
    fun cachedLibrary_withInvalidServerUrl_returnsNull() {
        val cache = GamesCache(cacheFile())
        cache.save(
            listOf(Game(id = "game-1", name = "Hades")),
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = "http://192.168.1.222:9999",
        )
        val repository = GameRepository(
            apiWith(
                MockEngine {
                    respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
                }
            ),
            cache,
        )

        repository.use {
            assertNull(repository.cachedLibrary("   "))
            assertNull(repository.cachedLibrary("ftp://192.168.1.222:9999"))
            assertNull(repository.cachedLibrary("http://192.168.1.222:9999?debug=1"))
        }
    }

    @Test
    fun testConnection_delegatesToApi() = runTest {
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = """[{"Id":"g1","Name":"One"},{"Id":"g2","Name":"Two"}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        repository.use {
            val result = repository.testConnection("192.168.1.222:9999/")

            assertTrue(result.isSuccess)
            assertEquals(2, result.getOrThrow())
        }
    }

    @Test
    fun coverUrl_delegatesToApi_andCachedLibraryIsNullWithoutCache() {
        val repository = repositoryWith(
            MockEngine {
                respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
            }
        )

        repository.use {
            assertEquals(
                "http://192.168.1.222:9999/game-cover/game%20id%2Fslash",
                repository.coverUrl("192.168.1.222:9999/", "game id/slash"),
            )
            assertNull(repository.cachedLibrary())
        }
    }
}

