package com.example.playnitecompanion.data.remote

import com.example.playnitecompanion.data.model.Game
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayniteApiTest {

    private val testJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private fun apiWith(engine: MockEngine): PlayniteApi {
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(testJson)
            }
        }
        return PlayniteApi(client)
    }

    private fun jsonHeaders() =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private suspend fun captureApiError(block: suspend () -> Unit): PlayniteApiException? = try {
        block()
        null
    } catch (e: PlayniteApiException) {
        e
    }

    @Test
    fun getGames_parsesPascalCaseJson() = runTest {
        val body = """
            [
              {
                "Id": "game-1",
                "Name": "Hollow Knight",
                "Source": {"Id": "src-1", "Name": "Steam", "SuppressNotifications": false},
                "Platforms": [{"Id": "plat-1", "Name": "PC (Windows)"}],
                "Playtime": 12345,
                "InstallDirectory": "C:\\Games\\HollowKnight"
              },
              {
                "Id": "game-2",
                "Name": "Celeste",
                "Source": null,
                "Platforms": null,
                "Playtime": 0,
                "InstallDirectory": null
              }
            ]
        """.trimIndent()

        var requestedUrl: String? = null
        var acceptHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                acceptHeader = request.headers[HttpHeaders.Accept]
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val games = api.getGames("  192.168.1.222:9999/ ")

            assertEquals("http://192.168.1.222:9999/games", requestedUrl)
            assertEquals("application/json", acceptHeader)
            assertEquals(2, games.size)

            val first = games[0]
            assertEquals("game-1", first.id)
            assertEquals("Hollow Knight", first.name)
            assertEquals(12345.0, first.playtimeSeconds!!, 0.0)
            assertEquals("Steam", first.sourceName)
            assertEquals("PC (Windows)", first.platformName)
            assertEquals("src-1", first.source?.id)
            assertEquals("plat-1", first.platforms?.single()?.id)
            assertEquals("C:\\Games\\HollowKnight", first.installDir)
            assertTrue(first.isInstalled)

            val second = games[1]
            assertEquals("game-2", second.id)
            assertEquals("Celeste", second.name)
            assertEquals(0.0, second.playtimeSeconds!!, 0.0)
            assertEquals(Game.UNKNOWN, second.sourceName)
            assertEquals(Game.UNKNOWN, second.platformName)
            assertFalse(second.isInstalled)
        }
    }

    @Test
    fun getGames_parsesFullFixture() = runTest {
        val fixtureJson = checkNotNull(
            javaClass.getResourceAsStream("/games-example.json")
        ) { "games-example.json was not found on the test classpath" }
            .bufferedReader()
            .use { it.readText() }

        val api = apiWith(
            MockEngine {
                respond(
                    content = fixtureJson,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val games = api.getGames("http://192.168.1.222:9999")

            assertEquals(1218, games.size)
            assertEquals("Crash Bandicoot™ N. Sane Trilogy", games.first().name)
            assertEquals("c64a0b91-3555-4792-a1ca-1d931fb77fb7", games.first().id)
        }
    }

    @Test
    fun getGames_http500_throwsPlayniteApiExceptionMentioningStatus() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = """{"error":"bridge failure"}""",
                    status = HttpStatusCode.InternalServerError,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val error = captureApiError { api.getGames("http://192.168.1.222:9999") }

            assertNotNull(error)
            assertTrue(error!!.message.orEmpty().contains("500"))
            assertEquals("Server returned HTTP 500.", error.message)
        }
    }

    @Test
    fun getGames_http404_usesHelpfulMessage() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = "not found",
                    status = HttpStatusCode.NotFound,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val error = captureApiError { api.getGames("http://192.168.1.222:9999") }

            assertNotNull(error)
            assertEquals(
                "The server did not recognise the request (HTTP 404). Check the address and port.",
                error!!.message,
            )
        }
    }

    @Test
    fun getGames_malformedBody_throwsPlayniteApiException() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = "[{\"Id\": \"g1\", \"Name\": ",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val error = captureApiError { api.getGames("http://192.168.1.222:9999") }

            assertNotNull(error)
            assertEquals(
                "The server sent an unexpected response. Make sure the Playnite bridge is running and returning the game list.",
                error!!.message,
            )
            assertNotNull(error.cause)
        }
    }

    @Test
    fun getGames_invalidUrl_throwsWithoutSendingRequest() = runTest {
        var requestCount = 0
        val api = apiWith(
            MockEngine {
                requestCount++
                respond(
                    content = "[]",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val badUrls = listOf(
                "",
                "   ",
                "ftp://192.168.1.222:9999",
                "http://192.168.1.222:9999?page=2",
                "http://192.168.1.222:9999#games",
            )
            for (badUrl in badUrls) {
                val error = captureApiError { api.getGames(badUrl) }

                assertNotNull("Expected a failure for '$badUrl'", error)
                assertEquals(
                    "Invalid server address. Use a format like http://192.168.1.222:9999.",
                    error!!.message,
                )
            }
            assertEquals(0, requestCount)
        }
    }

    @Test
    fun coverUrl_buildsEncodedCoverAddress() {
        val api = apiWith(
            MockEngine {
                respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
            }
        )

        api.use {
            assertEquals(
                "http://192.168.1.222:9999/game-cover/game%20id%2Fslash",
                api.coverUrl("192.168.1.222:9999/", "game id/slash"),
            )
            assertEquals(
                "http://192.168.1.222:9999/game-cover/c64a0b91-3555-4792-a1ca-1d931fb77fb7",
                api.coverUrl("http://192.168.1.222:9999", "c64a0b91-3555-4792-a1ca-1d931fb77fb7"),
            )
            assertEquals("", api.coverUrl("   ", "some-id"))
            assertEquals("", api.coverUrl("ftp://192.168.1.222:9999", "some-id"))
        }
    }

    @Test
    fun testConnection_success_returnsGameCount() = runTest {
        val body = """[{"Id":"g1","Name":"One"},{"Id":"g2","Name":"Two"},{"Id":"g3","Name":"Three"}]"""
        val api = apiWith(
            MockEngine {
                respond(content = body, status = HttpStatusCode.OK, headers = jsonHeaders())
            }
        )

        api.use {
            val result = api.testConnection("192.168.1.222:9999/")

            assertTrue(result.isSuccess)
            assertEquals(3, result.getOrThrow())
        }
    }

    @Test
    fun testConnection_failure_returnsFailure() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = "bridge exploded",
                    status = HttpStatusCode.InternalServerError,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val result = api.testConnection("http://192.168.1.222:9999")

            assertTrue(result.isFailure)
            val error = result.exceptionOrNull()
            assertTrue(error is PlayniteApiException)
            assertEquals("Server returned HTTP 500.", error?.message)
        }
    }

    @Test
    fun testConnection_invalidUrl_returnsFailureWithoutRequest() = runTest {
        var requestCount = 0
        val api = apiWith(
            MockEngine {
                requestCount++
                respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders())
            }
        )

        api.use {
            val result = api.testConnection("   ")

            assertTrue(result.isFailure)
            val error = result.exceptionOrNull()
            assertTrue(error is PlayniteApiException)
            assertEquals(
                "Invalid server address. Use a format like http://192.168.1.222:9999.",
                error?.message,
            )
            assertEquals(0, requestCount)
        }
    }

    @Test
    fun toUserMessage_mapsKnownFailures() {
        val unreachable =
            "Could not reach the server. Check the address and that your PC is turned on and on the same Wi-Fi network."

        assertEquals("Custom message", PlayniteApiException("Custom message").toUserMessage())
        assertEquals(
            "Connection timed out. Make sure the Playnite bridge is running and your phone is on the same Wi-Fi network.",
            java.net.SocketTimeoutException("timeout").toUserMessage(),
        )
        assertEquals(unreachable, java.net.ConnectException("refused").toUserMessage())
        assertEquals(unreachable, java.net.NoRouteToHostException("no route").toUserMessage())
        assertEquals(unreachable, java.net.UnknownHostException("unknown").toUserMessage())
        assertEquals(
            "Secure connection failed. Try http:// for a local Playnite bridge.",
            javax.net.ssl.SSLException("handshake").toUserMessage(),
        )
        assertEquals(unreachable, IllegalStateException("other").toUserMessage())
    }
}

