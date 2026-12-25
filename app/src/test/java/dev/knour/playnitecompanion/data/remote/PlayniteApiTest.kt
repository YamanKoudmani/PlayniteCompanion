package dev.knour.playnitecompanion.data.remote

import dev.knour.playnitecompanion.data.model.Game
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

    private fun requestBodyText(request: HttpRequestData): String {
        val body = request.body
        if (body !is OutgoingContent.ByteArrayContent) {
            error("Expected byte-array request body but was " + body::class)
        }
        return body.bytes().decodeToString()
    }

    @Test
    fun getGames_parsesPascalCaseJsonAndSendsAuthorization() = runTest {
        val body = """
            [
              {
                "Id": "game-1",
                "Name": "Hollow Knight",
                "Source": {"Id": "src-1", "Name": "Steam", "SuppressNotifications": false},
                "Platforms": [{"Id": "plat-1", "Name": "PC (Windows)"}],
                "Playtime": 12345,
                "InstallDirectory": "C:\\Games\\HollowKnight",
                "Genres": [{"Id": "genre-1", "Name": "Metroidvania"}],
                "Tags": [{"Id": "tag-1", "Name": "Indie"}]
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
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                acceptHeader = request.headers[HttpHeaders.Accept]
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val games = api.getGames("  192.168.1.222:9999/ ", "token")

            assertEquals("http://192.168.1.222:9999/games", requestedUrl)
            assertEquals("application/json", acceptHeader)
            assertEquals("Bearer token", authorizationHeader)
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
            assertEquals(listOf("Metroidvania"), first.genreNames)
            assertEquals(listOf("Indie"), first.tagNames)
            assertTrue(first.isInstalled)

            val second = games[1]
            assertEquals("game-2", second.id)
            assertEquals("Celeste", second.name)
            assertEquals(0.0, second.playtimeSeconds!!, 0.0)
            assertEquals(Game.UNKNOWN, second.sourceName)
            assertEquals(Game.UNKNOWN, second.platformName)
            assertTrue(second.genreNames.isEmpty())
            assertTrue(second.tagNames.isEmpty())
            assertFalse(second.isInstalled)
        }
    }

    @Test
    fun getGames_parsesFullFixtureAndSendsAuthorization() = runTest {
        val fixtureJson = checkNotNull(
            javaClass.getResourceAsStream("/games-example.json")
        ) { "games-example.json was not found on the test classpath" }
            .bufferedReader()
            .use { it.readText() }

        var requestedUrl: String? = null
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = fixtureJson,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val games = api.getGames("http://192.168.1.222:9999", "token")

            assertEquals("http://192.168.1.222:9999/games", requestedUrl)
            assertEquals("Bearer token", authorizationHeader)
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
            val error = captureApiError {
                api.getGames("http://192.168.1.222:9999", "token")
            }

            assertNotNull(error)
            assertTrue(error!!.message.orEmpty().contains("500"))
            assertEquals("Server returned HTTP 500.", error.message)
            assertFalse(error.isUnauthorized)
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
            val error = captureApiError {
                api.getGames("http://192.168.1.222:9999", "token")
            }

            assertNotNull(error)
            assertEquals(
                "The server did not recognise the request (HTTP 404). Check the address and port.",
                error!!.message,
            )
            assertFalse(error.isUnauthorized)
        }
    }

    @Test
    fun getGames_http400_mentionsPairingCodeAndRejectedRequest() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = "bad request",
                    status = HttpStatusCode.BadRequest,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val error = captureApiError {
                api.getGames("http://192.168.1.222:9999", "token")
            }

            assertNotNull(error)
            assertTrue(error!!.message.orEmpty().contains("rejected"))
            assertTrue(error.message.orEmpty().contains("pairing code"))
            assertEquals(
                "The request was rejected (HTTP 400). Check the pairing code shown in Playnite and try again.",
                error.message,
            )
            assertFalse(error.isUnauthorized)
        }
    }

    @Test
    fun getGames_http401_marksUnauthorizedAndMentionsPairing() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = "unauthorized",
                    status = HttpStatusCode.Unauthorized,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val error = captureApiError {
                api.getGames("http://192.168.1.222:9999", "token")
            }

            assertNotNull(error)
            assertTrue(error!!.isUnauthorized)
            assertTrue(error.message.orEmpty().contains("pairing code"))
            assertEquals(
                "This device is not paired with the bridge. Open Setup and enter the current pairing code shown in Playnite.",
                error.message,
            )
        }
    }

    @Test
    fun getGames_http403_marksUnauthorizedAndMentionsPairing() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = "forbidden",
                    status = HttpStatusCode.Forbidden,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val error = captureApiError {
                api.getGames("http://192.168.1.222:9999", "token")
            }

            assertNotNull(error)
            assertTrue(error!!.isUnauthorized)
            assertTrue(error.message.orEmpty().contains("pairing code"))
            assertEquals(
                "This device is not paired with the bridge. Open Setup and enter the current pairing code shown in Playnite.",
                error.message,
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
            val error = captureApiError {
                api.getGames("http://192.168.1.222:9999", "token")
            }

            assertNotNull(error)
            assertEquals(
                "The server sent an unexpected response. Make sure the Playnite bridge is up to date and running.",
                error!!.message,
            )
            assertNotNull(error.cause)
            assertFalse(error.isUnauthorized)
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
                val error = captureApiError { api.getGames(badUrl, "token") }

                assertNotNull("Expected a failure for '" + badUrl + "'", error)
                assertEquals(
                    "Invalid server address. Use a format like http://192.168.1.222:9999.",
                    error!!.message,
                )
                assertFalse(error.isUnauthorized)
            }
            assertEquals(0, requestCount)
        }
    }

    @Test
    fun coverUrl_buildsEncodedCoverAddressWithOptionalToken() {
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
            val coverToken = "abc 123"
            val expectedWithToken =
                "http://192.168.1.222:9999/game-cover/game%20id%2Fslash?token=" +
                    coverToken.encodeURLParameter()
            assertEquals(
                expectedWithToken,
                api.coverUrl("192.168.1.222:9999/", "game id/slash", coverToken),
            )
            assertEquals(
                "http://192.168.1.222:9999/game-cover/game%20id%2Fslash",
                api.coverUrl("192.168.1.222:9999/", "game id/slash", "   "),
            )
            assertEquals("", api.coverUrl("   ", "some-id", coverToken))
            assertEquals("", api.coverUrl("ftp://192.168.1.222:9999", "some-id", coverToken))
        }
    }

    @Test
    fun getHealth_requestsHealthEndpointWithoutAuthorizationAndParsesFields() = runTest {
        val body = """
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
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val health = api.getHealth("192.168.1.222:9999/")

            assertEquals("http://192.168.1.222:9999/health", requestedUrl)
            assertEquals(HttpMethod.Get, requestedMethod)
            assertNull(authorizationHeader)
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
    fun testConnection_healthyStatus_returnsSuccess() = runTest {
        var requestedUrl: String? = null
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"Status":"ok","Name":"Living Room PC","Version":"2.1.0","ApiVersion":2}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val result = api.testConnection("192.168.1.222:9999/")

            assertTrue(result.isSuccess)
            assertEquals("http://192.168.1.222:9999/health", requestedUrl)
            assertNull(authorizationHeader)
            val health = result.getOrThrow()
            assertEquals("Living Room PC", health.name)
            assertEquals("2.1.0", health.version)
            assertTrue(health.isHealthy)
        }
    }

    @Test
    fun testConnection_unhealthyStatus_returnsFailure() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = """{"Status":"down","Name":"Living Room PC"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val result = api.testConnection("http://192.168.1.222:9999")

            assertTrue(result.isFailure)
            val error = result.exceptionOrNull()
            assertTrue(error is PlayniteApiException)
            assertEquals("The server reported an unhealthy status.", error?.message)
            assertFalse((error as PlayniteApiException).isUnauthorized)
        }
    }

    @Test
    fun testConnection_httpFailure_returnsFailure() = runTest {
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
            assertFalse((error as PlayniteApiException).isUnauthorized)
            assertEquals(0, requestCount)
        }
    }

    @Test
    fun pair_postsCodeAndDeviceNameWithoutAuthorizationAndParsesResponse() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        var contentType: String? = null
        var requestBody: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                contentType = request.body.contentType?.toString()
                requestBody = requestBodyText(request)
                respond(
                    content = """{"Token":"paired-token","ServerName":"Living Room PC","MacAddress":"AA:BB:CC:DD:EE:FF"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val response = api.pair("192.168.1.222:9999/", "123456", "Test Phone")

            assertEquals("http://192.168.1.222:9999/pair", requestedUrl)
            assertEquals(HttpMethod.Post, requestedMethod)
            assertNull(authorizationHeader)
            assertEquals("application/json", contentType)
            val payload = testJson.parseToJsonElement(requestBody!!).jsonObject
            assertEquals("123456", payload["Code"]?.jsonPrimitive?.content)
            assertEquals("Test Phone", payload["DeviceName"]?.jsonPrimitive?.content)
            assertEquals("paired-token", response.token)
            assertEquals("Living Room PC", response.serverName)
            assertEquals("AA:BB:CC:DD:EE:FF", response.macAddress)
        }
    }

    @Test
    fun pair_blankTokenInResponse_throwsPlayniteApiException() = runTest {
        val api = apiWith(
            MockEngine {
                respond(
                    content = """{"Token":"   ","ServerName":"Living Room PC"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val error = captureApiError {
                api.pair("http://192.168.1.222:9999", "123456", "Test Phone")
            }

            assertNotNull(error)
            assertEquals(
                "Pairing failed: the server did not return an access token.",
                error!!.message,
            )
            assertFalse(error.isUnauthorized)
        }
    }

    @Test
    fun getGameDetail_parsesRichDetailAndComputedFields() = runTest {
        val body = """
            {
              "Id": "hades-1",
              "Name": "Hades",
              "Description": "Defy the god of the dead.",
              "Source": {"Id": "steam", "Name": "Steam", "SuppressNotifications": false},
              "Platforms": [
                {"Id": "pc", "Name": "PC (Windows)"},
                {"Id": "mac", "Name": "macOS"},
                {"Id": "pc-dup", "Name": "PC (Windows)"}
              ],
              "Genres": [
                {"Id": "g1", "Name": "Action"},
                {"Id": "g2", "Name": "Roguelike"}
              ],
              "Tags": [{"Id": "t1", "Name": "Indie"}],
              "Developers": [{"Id": "d1", "Name": "Supergiant Games"}],
              "Publishers": [{"Id": "p1", "Name": "Supergiant Games"}],
              "ReleaseDate": {"Year": 2020, "Month": 9, "Day": 17},
              "CriticScore": 93,
              "CommunityScore": 91,
              "UserScore": 89,
              "Links": [{"Name": "Store", "Url": "https://store.steampowered.com/app/1145360"}],
              "Playtime": 7200,
              "InstallDirectory": "C:\\Games\\Hades"
            }
        """.trimIndent()
        var requestedUrl: String? = null
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val detail = api.getGameDetail("192.168.1.222:9999/", "token", "hades-1")

            assertEquals("http://192.168.1.222:9999/games/hades-1", requestedUrl)
            assertEquals("Bearer token", authorizationHeader)
            assertEquals("hades-1", detail.id)
            assertEquals("Hades", detail.name)
            assertEquals("Defy the god of the dead.", detail.description)
            assertEquals("steam", detail.source?.id)
            assertEquals("Steam", detail.sourceName)
            assertEquals(listOf("PC (Windows)", "macOS", "PC (Windows)"), detail.platforms?.mapNotNull { it.name })
            assertEquals("PC (Windows), macOS", detail.platformName)
            assertEquals(listOf("Action", "Roguelike"), detail.genreNames)
            assertEquals(listOf("Indie"), detail.tagNames)
            assertEquals(listOf("Supergiant Games"), detail.developerNames)
            assertEquals(listOf("Supergiant Games"), detail.publisherNames)
            val releaseDate = detail.releaseDate
            assertNotNull(releaseDate)
            assertEquals(2020, releaseDate!!.year!!)
            assertEquals(9, releaseDate.month!!)
            assertEquals(17, releaseDate.day!!)
            assertEquals("September 17, 2020", releaseDate.displayText)
            assertEquals(93, detail.criticScore!!)
            assertEquals(91, detail.communityScore!!)
            assertEquals(89, detail.userScore!!)
            val link = detail.links?.single()
            assertNotNull(link)
            assertEquals("Store", link!!.name)
            assertEquals("https://store.steampowered.com/app/1145360", link.url)
            assertEquals(7200.0, detail.playtimeSeconds!!, 0.0)
            assertEquals(2.0, detail.playtimeHours, 0.0)
            assertEquals("C:\\Games\\Hades", detail.installDir)
            assertTrue(detail.isInstalled)
        }
    }

    @Test
    fun launchGame_postsToLaunchEndpointWithAuthorizationAndParsesActionResponse() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"Success":true,"Message":"Launching Hades"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val response = api.launchGame("192.168.1.222:9999/", "token", "hades-1")

            assertEquals("http://192.168.1.222:9999/launch/hades-1", requestedUrl)
            assertEquals(HttpMethod.Post, requestedMethod)
            assertEquals("Bearer token", authorizationHeader)
            assertTrue(response.success)
            assertEquals("Launching Hades", response.message)
        }
    }

    @Test
    fun installGame_postsToInstallEndpointWithAuthorizationAndParsesActionResponse() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"Success":false,"Message":"Install failed"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val response = api.installGame("192.168.1.222:9999/", "token", "celeste-1")

            assertEquals("http://192.168.1.222:9999/install/celeste-1", requestedUrl)
            assertEquals(HttpMethod.Post, requestedMethod)
            assertEquals("Bearer token", authorizationHeader)
            assertFalse(response.success)
            assertEquals("Install failed", response.message)
        }
    }

    @Test
    fun getInfo_getsInfoEndpointWithAuthorizationAndParsesServerInfo() = runTest {
        var requestedUrl: String? = null
        var requestedMethod: HttpMethod? = null
        var authorizationHeader: String? = null
        val api = apiWith(
            MockEngine { request ->
                requestedUrl = request.url.toString()
                requestedMethod = request.method
                authorizationHeader = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"Name":"Living Room PC","Version":"2.1.0","Port":9999,"MacAddress":"AA:BB:CC:DD:EE:FF"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders(),
                )
            }
        )

        api.use {
            val info = api.getInfo("192.168.1.222:9999/", "token")

            assertEquals("http://192.168.1.222:9999/info", requestedUrl)
            assertEquals(HttpMethod.Get, requestedMethod)
            assertEquals("Bearer token", authorizationHeader)
            assertEquals("Living Room PC", info.name)
            assertEquals("2.1.0", info.version)
            assertEquals(9999, info.port!!)
            assertEquals("AA:BB:CC:DD:EE:FF", info.macAddress)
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
