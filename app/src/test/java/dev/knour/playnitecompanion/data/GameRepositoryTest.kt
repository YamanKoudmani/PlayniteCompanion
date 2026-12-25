package dev.knour.playnitecompanion.data

import dev.knour.playnitecompanion.data.cache.CachedLibrary
import dev.knour.playnitecompanion.data.cache.GamesCache
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.remote.PlayniteApi
import dev.knour.playnitecompanion.data.remote.PlayniteApiException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.encodeURLParameter
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val testJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private val cacheJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val serverUrl = "http://192.168.1.222:9999"
    private val otherServerUrl = "http://192.168.1.100:9999"
    private val testToken = "test-token"

    private fun apiWith(engine: MockEngine): PlayniteApi {
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(testJson)
            }
        }
        return PlayniteApi(client)
    }

    private fun cacheDirectory(): File = File(tempFolder.root, "cache")

    private fun newCache(): GamesCache = GamesCache(cacheDirectory())

    private fun repositoryWith(
        engine: MockEngine,
        cache: GamesCache = newCache(),
    ): GameRepository = GameRepository(apiWith(engine), cache)

    private fun jsonHeaders() =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun legacyFile(): File = File(tempFolder.root, "legacy-library.json")

    private fun writeLibrary(file: File, library: CachedLibrary) {
        file.writeText(cacheJson.encodeToString(CachedLibrary.serializer(), library))
    }

    private fun requestBodyText(request: HttpRequestData): String {
        val body = request.body
        if (body !is OutgoingContent.ByteArrayContent) {
            error("Expected byte-array request body but was " + body::class)
        }
        return body.bytes().decodeToString()
    }

    @Test
    fun fetchGames_success_sendsAuthorizationAndSavesNormalizedServerCache() = runTest {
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
        var requestedUrl: String? = null
        var authorizationHeader: String? = null
        val cache = newCache()
        val repository = repositoryWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
            cache,
        )

        val before = System.currentTimeMillis()
        repository.use {
            val result = repository.fetchGames("192.168.1.222:9999/", testToken)
            val after = System.currentTimeMillis()

            assertTrue(result is FetchResult.Success)
            val success = result as FetchResult.Success
            assertEquals("http://192.168.1.222:9999/games", requestedUrl)
            assertEquals("Bearer test-token", authorizationHeader)
            assertEquals(2, success.games.size)
            assertEquals("Hades", success.games[0].name)
            assertEquals("Steam", success.games[0].sourceName)
            assertEquals(605889.0, success.games[0].playtimeSeconds!!, 0.0)
            assertTrue(success.savedAtMillis in before..after)

            val cached = cache.load(serverUrl)
            assertNotNull(cached)
            assertEquals(success.savedAtMillis, cached!!.savedAtMillis)
            assertEquals(success.games, cached.games)
            assertEquals(serverUrl, cached.serverUrl)
            assertEquals(cached, repository.cachedLibrary(serverUrl))
            assertEquals(cached, repository.cachedLibrary("192.168.1.222:9999/"))
        }
    }

    @Test
    fun fetchGames_failure_returnsMessageAndCachedLibraryForSameServer() = runTest {
        val cachedGames = listOf(
            Game(id = "cached-1", name = "Hades", playtimeSeconds = 1234.0),
            Game(id = "cached-2", name = "Celeste"),
        )
        val cache = newCache()
        cache.save(cachedGames, savedAtMillis = 1_600_000_000_000L, serverUrl = serverUrl)
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = """{"error":"bridge error"}""",
                    status = HttpStatusCode.InternalServerError,
                    headers = jsonHeaders(),
                )
            },
            cache,
        )

        repository.use {
            val result = repository.fetchGames("192.168.1.222:9999/", testToken)

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals("Server returned HTTP 500.", failure.message)
            assertFalse(failure.unauthorized)
            val fallback = failure.cached
            assertNotNull(fallback)
            assertEquals(1_600_000_000_000L, fallback!!.savedAtMillis)
            assertEquals(cachedGames, fallback.games)
            assertEquals(serverUrl, fallback.serverUrl)
            assertEquals(fallback, cache.load(serverUrl))
        }
    }

    @Test
    fun fetchGames_failureWithCacheFromDifferentServer_returnsNullCachedLibrary() = runTest {
        val cache = newCache()
        cache.save(
            listOf(Game(id = "other-1", name = "Other Server Game")),
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = otherServerUrl,
        )
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = """{"error":"bridge error"}""",
                    status = HttpStatusCode.InternalServerError,
                    headers = jsonHeaders(),
                )
            },
            cache,
        )

        repository.use {
            val result = repository.fetchGames(serverUrl, testToken)

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals("Server returned HTTP 500.", failure.message)
            assertFalse(failure.unauthorized)
            assertNull(failure.cached)
            assertNull(repository.cachedLibrary(serverUrl))
            val otherCache = cache.load(otherServerUrl)
            assertNotNull(otherCache)
            assertEquals(otherServerUrl, otherCache!!.serverUrl)
        }
    }

    @Test
    fun fetchGames_failureWithLegacyCacheWithoutServerUrl_returnsCachedLibrary() = runTest {
        val legacy = legacyFile()
        val legacyLibrary = CachedLibrary(
            savedAtMillis = 99L,
            games = listOf(Game(id = "legacy-1", name = "Hades")),
            serverUrl = null,
        )
        writeLibrary(legacy, legacyLibrary)
        val cache = GamesCache(cacheDirectory(), legacy)
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = "missing",
                    status = HttpStatusCode.NotFound,
                    headers = jsonHeaders(),
                )
            },
            cache,
        )

        repository.use {
            val result = repository.fetchGames("192.168.1.222:9999/", testToken)

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertEquals(
                "The server did not recognise the request (HTTP 404). Check the address and port.",
                failure.message,
            )
            assertFalse(failure.unauthorized)
            assertEquals(legacyLibrary, failure.cached)
            assertEquals(legacyLibrary, repository.cachedLibrary(serverUrl))
        }
    }

    @Test
    fun fetchGames_unauthorizedWithCache_returnsUnauthorizedAndPreservesCache() = runTest {
        val cachedGames = listOf(Game(id = "cached-1", name = "Hades"))
        val cache = newCache()
        cache.save(cachedGames, savedAtMillis = 1_600_000_000_000L, serverUrl = serverUrl)
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = """{"error":"unauthorized"}""",
                    status = HttpStatusCode.Unauthorized,
                    headers = jsonHeaders(),
                )
            },
            cache,
        )

        repository.use {
            val result = repository.fetchGames(serverUrl, testToken)

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertTrue(failure.unauthorized)
            assertEquals(
                "This device is not paired with the bridge. Open Setup and enter the current pairing code shown in Playnite.",
                failure.message,
            )
            val cached = failure.cached
            assertNotNull(cached)
            assertEquals(cachedGames, cached!!.games)
            assertEquals(cached, cache.load(serverUrl))
        }
    }

    @Test
    fun fetchGames_unauthorizedWithoutCache_returnsUnauthorizedAndNullCache() = runTest {
        val cache = newCache()
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = """{"error":"unauthorized"}""",
                    status = HttpStatusCode.Unauthorized,
                    headers = jsonHeaders(),
                )
            },
            cache,
        )

        repository.use {
            val result = repository.fetchGames(serverUrl, testToken)

            assertTrue(result is FetchResult.Failure)
            val failure = result as FetchResult.Failure
            assertTrue(failure.unauthorized)
            assertTrue(failure.message.contains("pairing code"))
            assertNull(failure.cached)
            assertNull(cache.load(serverUrl))
        }
    }

    @Test
    fun fetchGames_invalidServerUrl_failsWithoutRequestOrUnauthorizedFlag() = runTest {
        var requestCount = 0
        val cache = newCache()
        cache.save(
            listOf(Game(id = "cached-1", name = "Hades")),
            savedAtMillis = 42L,
            serverUrl = serverUrl,
        )
        val repository = repositoryWith(
            MockEngine {
                requestCount++
                respond(
                    content = "[]",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
            cache,
        )

        repository.use {
            for (invalidUrl in listOf("   ", "ftp://192.168.1.222:9999", serverUrl + "?page=1")) {
                val result = repository.fetchGames(invalidUrl, testToken)

                assertTrue(result is FetchResult.Failure)
                val failure = result as FetchResult.Failure
                assertEquals(
                    "Invalid server address. Use a format like http://192.168.1.222:9999.",
                    failure.message,
                )
                assertFalse(failure.unauthorized)
                assertNull(failure.cached)
            }
            assertEquals(0, requestCount)
            assertNotNull(cache.load(serverUrl))
        }
    }

    @Test
    fun fetchGameDetail_success_returnsDetailAndSendsAuthorization() = runTest {
        var requestedUrl: String? = null
        var authorizationHeader: String? = null
        val detailBody = """
            {
              "Id": "game-1",
              "Name": "Hades",
              "Source": {"Id": "steam", "Name": "Steam"},
              "Platforms": [{"Id": "pc", "Name": "PC (Windows)"}],
              "Playtime": 7200
            }
        """.trimIndent()
        val repository = repositoryWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = detailBody,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
        )

        repository.use {
            val result = repository.fetchGameDetail("192.168.1.222:9999/", testToken, "game-1")

            assertTrue(result.isSuccess)
            assertEquals("http://192.168.1.222:9999/games/game-1", requestedUrl)
            assertEquals("Bearer test-token", authorizationHeader)
            val detail = result.getOrThrow()
            assertEquals("game-1", detail.id)
            assertEquals("Hades", detail.name)
            assertEquals("Steam", detail.sourceName)
            assertEquals("PC (Windows)", detail.platformName)
            assertEquals(7200.0, detail.playtimeSeconds!!, 0.0)
            assertEquals(2.0, detail.playtimeHours, 0.0)
        }
    }

    @Test
    fun fetchGameDetail_failure_returnsFailureResult() = runTest {
        val repository = repositoryWith(
            MockEngine {
                respond(
                    content = "not found",
                    status = HttpStatusCode.NotFound,
                    headers = jsonHeaders(),
                )
            },
        )

        repository.use {
            val result = repository.fetchGameDetail(serverUrl, testToken, "missing-game")

            assertTrue(result.isFailure)
            val error = result.exceptionOrNull()
            assertTrue(error is PlayniteApiException)
            assertEquals(
                "The server did not recognise the request (HTTP 404). Check the address and port.",
                error?.message,
            )
        }
    }

    @Test
    fun testConnection_delegatesToHealthEndpoint() = runTest {
        var requestedUrl: String? = null
        var authorizationHeader: String? = null
        val healthBody = """
            {
              "Status": "ok",
              "Name": "Living Room PC",
              "Version": "2.1.0",
              "Port": 9999,
              "AuthRequired": true,
              "Pairing": true,
              "ApiVersion": 2
            }
        """.trimIndent()
        val repository = repositoryWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = healthBody,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
        )

        repository.use {
            val result = repository.testConnection("192.168.1.222:9999/")

            assertTrue(result.isSuccess)
            assertEquals("http://192.168.1.222:9999/health", requestedUrl)
            assertNull(authorizationHeader)
            val health = result.getOrThrow()
            assertEquals("ok", health.status)
            assertTrue(health.isHealthy)
            assertEquals("Living Room PC", health.name)
            assertEquals("2.1.0", health.version)
            assertEquals(9999, health.port!!)
            assertTrue(health.authRequired)
            assertTrue(health.pairing)
            assertEquals(2, health.apiVersion)
        }
    }

    @Test
    fun pair_delegatesToPairEndpointAndReturnsPairResponse() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        var requestBody: String? = null
        val repository = repositoryWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                requestBody = requestBodyText(request)
                respond(
                    content = """{"Token":"paired-token","ServerName":"Living Room PC","MacAddress":"AA:BB:CC:DD:EE:FF"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
        )

        repository.use {
            val result = repository.pair("192.168.1.222:9999/", "123456", "Test Phone")

            assertTrue(result.isSuccess)
            assertEquals("http://192.168.1.222:9999/pair", requestedUrl)
            assertEquals(HttpMethod.Post, requestedMethod)
            assertNull(authorizationHeader)
            val payload = testJson.parseToJsonElement(requestBody!!).jsonObject
            assertEquals("123456", payload["Code"]?.jsonPrimitive?.content)
            assertEquals("Test Phone", payload["DeviceName"]?.jsonPrimitive?.content)
            val response = result.getOrThrow()
            assertEquals("paired-token", response.token)
            assertEquals("Living Room PC", response.serverName)
            assertEquals("AA:BB:CC:DD:EE:FF", response.macAddress)
        }
    }

    @Test
    fun launchGame_delegatesToLaunchEndpoint() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        val repository = repositoryWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"Success":true,"Message":"Launching Hades"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
        )

        repository.use {
            val result = repository.launchGame("192.168.1.222:9999/", testToken, "game-1")

            assertTrue(result.isSuccess)
            assertEquals("http://192.168.1.222:9999/launch/game-1", requestedUrl)
            assertEquals(HttpMethod.Post, requestedMethod)
            assertEquals("Bearer test-token", authorizationHeader)
            val response = result.getOrThrow()
            assertTrue(response.success)
            assertEquals("Launching Hades", response.message)
        }
    }

    @Test
    fun installGame_delegatesToInstallEndpoint() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        val repository = repositoryWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"Success":true,"Message":"Installing Celeste"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
        )

        repository.use {
            val result = repository.installGame("192.168.1.222:9999/", testToken, "game-2")

            assertTrue(result.isSuccess)
            assertEquals("http://192.168.1.222:9999/install/game-2", requestedUrl)
            assertEquals(HttpMethod.Post, requestedMethod)
            assertEquals("Bearer test-token", authorizationHeader)
            val response = result.getOrThrow()
            assertTrue(response.success)
            assertEquals("Installing Celeste", response.message)
        }
    }

    @Test
    fun getInfo_delegatesToInfoEndpoint() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        val repository = repositoryWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"Name":"Living Room PC","Version":"2.1.0","Port":9999,"MacAddress":"AA:BB:CC:DD:EE:FF"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            },
        )

        repository.use {
            val result = repository.getInfo("192.168.1.222:9999/", testToken)

            assertTrue(result.isSuccess)
            assertEquals("http://192.168.1.222:9999/info", requestedUrl)
            assertEquals(HttpMethod.Get, requestedMethod)
            assertEquals("Bearer test-token", authorizationHeader)
            val info = result.getOrThrow()
            assertEquals("Living Room PC", info.name)
            assertEquals("2.1.0", info.version)
            assertEquals(9999, info.port!!)
            assertEquals("AA:BB:CC:DD:EE:FF", info.macAddress)
        }
    }

    @Test
    fun cachedLibrary_forNormalizedServerUrl_returnsSnapshot() {
        val cache = newCache()
        val games = listOf(Game(id = "game-1", name = "Hades"))
        cache.save(games, savedAtMillis = 1_600_000_000_000L, serverUrl = serverUrl)
        val repository = repositoryWith(
            MockEngine {
                respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
            },
            cache,
        )

        repository.use {
            val loaded = cache.load(serverUrl)
            assertNotNull(loaded)
            assertEquals(loaded, repository.cachedLibrary("192.168.1.222:9999/"))
            assertEquals(loaded, repository.cachedLibrary(serverUrl))
        }
    }

    @Test
    fun cachedLibrary_forUnknownOrInvalidServerUrl_returnsNull() {
        val cache = newCache()
        cache.save(
            listOf(Game(id = "game-1", name = "Hades")),
            savedAtMillis = 1_600_000_000_000L,
            serverUrl = serverUrl,
        )
        val repository = repositoryWith(
            MockEngine {
                respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
            },
            cache,
        )

        repository.use {
            assertNull(repository.cachedLibrary(otherServerUrl))
            assertNull(repository.cachedLibrary("   "))
            assertNull(repository.cachedLibrary("ftp://192.168.1.222:9999"))
            assertNull(repository.cachedLibrary(serverUrl + "?debug=1"))
            assertNotNull(cache.load(serverUrl))
        }
    }

    @Test
    fun coverUrl_forwardsTokenToApi() {
        val repository = repositoryWith(
            MockEngine {
                respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
            },
        )

        repository.use {
            val coverToken = "abc 123"
            val expectedWithToken =
                "http://192.168.1.222:9999/game-cover/game%20id%2Fslash?token=" +
                    coverToken.encodeURLParameter()
            assertEquals(
                expectedWithToken,
                repository.coverUrl("192.168.1.222:9999/", "game id/slash", coverToken),
            )
            assertEquals(
                "http://192.168.1.222:9999/game-cover/game%20id%2Fslash",
                repository.coverUrl("192.168.1.222:9999/", "game id/slash"),
            )
            assertEquals("", repository.coverUrl("ftp://192.168.1.222:9999", "game-1", coverToken))
        }
    }
}
