package dev.knour.playnitecompanion.data.remote

import dev.knour.playnitecompanion.data.ServerUrl
import dev.knour.playnitecompanion.data.model.ActionResponse
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.GameDetail
import dev.knour.playnitecompanion.data.model.PairRequest
import dev.knour.playnitecompanion.data.model.PairResponse
import dev.knour.playnitecompanion.data.model.ServerHealth
import dev.knour.playnitecompanion.data.model.ServerInfo
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.io.Closeable
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Raised when the Playnite bridge cannot be reached or returns an unusable response. */
class PlayniteApiException(
    message: String,
    cause: Throwable? = null,
    val isUnauthorized: Boolean = false,
) : Exception(message, cause)

@Serializable
private data class ServerErrorEnvelope(
    @SerialName("Error") val error: String? = null,
    @SerialName("Message") val message: String? = null,
)

private const val INVALID_SERVER_MESSAGE =
    "Invalid server address. Use a format like http://192.168.1.222:9999."

private const val UNEXPECTED_RESPONSE_MESSAGE =
    "The server sent an unexpected response. Make sure the Playnite bridge is up to date and running."

private const val GENERIC_API_MESSAGE = "Something went wrong while talking to the server."

private const val TIMEOUT_MESSAGE =
    "Connection timed out. Make sure the Playnite bridge is running and your phone is on the same Wi-Fi network."

private const val UNREACHABLE_MESSAGE =
    "Could not reach the server. Check the address and that your PC is turned on and on the same Wi-Fi network."

private const val SSL_MESSAGE = "Secure connection failed. Try http:// for a local Playnite bridge."

private const val UNAUTHORIZED_MESSAGE =
    "This device is not paired with the bridge. Open Setup and enter the current pairing code shown in Playnite."

/** Maps transport and protocol failures to text that can be shown directly to the user. */
fun Throwable.toUserMessage(): String = when (this) {
    is PlayniteApiException -> message ?: GENERIC_API_MESSAGE
    is SocketTimeoutException, is HttpRequestTimeoutException -> TIMEOUT_MESSAGE
    is ConnectException, is NoRouteToHostException, is UnknownHostException -> UNREACHABLE_MESSAGE
    is SSLException -> SSL_MESSAGE
    else -> UNREACHABLE_MESSAGE
}

/** HTTP client for the Playnite bridge endpoints used by the companion app. */
class PlayniteApi(private val client: HttpClient) : Closeable {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    suspend fun getGames(serverUrl: String, token: String): List<Game> =
        getJson("${baseUrl(serverUrl)}/games", token)

    suspend fun getGameDetail(serverUrl: String, token: String, gameId: String): GameDetail =
        getJson("${baseUrl(serverUrl)}/games/${gameId.encodeURLPathPart()}", token)

    suspend fun getInfo(serverUrl: String, token: String): ServerInfo =
        getJson("${baseUrl(serverUrl)}/info", token)

    suspend fun getHealth(serverUrl: String): ServerHealth =
        getJson("${baseUrl(serverUrl)}/health", null)

    suspend fun pair(serverUrl: String, code: String, deviceName: String): PairResponse {
        val payload = json.encodeToString(PairRequest.serializer(), PairRequest(code, deviceName))
        val response: PairResponse = postJson("${baseUrl(serverUrl)}/pair", null, payload)
        if (response.token.isBlank()) {
            throw PlayniteApiException("Pairing failed: the server did not return an access token.")
        }
        return response
    }

    suspend fun launchGame(serverUrl: String, token: String, gameId: String): ActionResponse =
        postJson("${baseUrl(serverUrl)}/launch/${gameId.encodeURLPathPart()}", token, null)

    fun coverUrl(serverUrl: String, gameId: String, token: String? = null, width: Int? = null): String {
        val base = ServerUrl.normalize(serverUrl) ?: return ""
        val url = "$base/game-cover/${gameId.encodeURLPathPart()}"
        val params = mutableListOf<String>()
        if (!token.isNullOrBlank()) params.add("token=${token.encodeURLParameter()}")
        if (width != null && width > 0) params.add("w=$width")
        return if (params.isEmpty()) url else url + "?" + params.joinToString("&")
    }

    suspend fun testConnection(serverUrl: String): Result<ServerHealth> = try {
        val health = getHealth(serverUrl)
        if (health.isHealthy) {
            Result.success(health)
        } else {
            Result.failure(PlayniteApiException("The server reported an unhealthy status."))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override fun close() {
        client.close()
    }

    private fun baseUrl(serverUrl: String): String =
        ServerUrl.normalize(serverUrl) ?: throw PlayniteApiException(INVALID_SERVER_MESSAGE)

    private fun statusException(status: HttpStatusCode): PlayniteApiException = when (status.value) {
        401, 403 -> PlayniteApiException(UNAUTHORIZED_MESSAGE, null, isUnauthorized = true)
        400 -> PlayniteApiException("The request was rejected (HTTP 400). Check the pairing code shown in Playnite and try again.")
        404 -> PlayniteApiException("The server did not recognise the request (HTTP 404). Check the address and port.")
        else -> PlayniteApiException("Server returned HTTP ${status.value}.")
    }

    private suspend inline fun <reified T> getJson(url: String, token: String?): T = execute {
        client.get(url) {
            header(HttpHeaders.Accept, ContentType.Application.Json.toString())
            if (!token.isNullOrBlank()) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
    }

    private suspend inline fun <reified T> postJson(url: String, token: String?, payload: String?): T = execute {
        client.post(url) {
            header(HttpHeaders.Accept, ContentType.Application.Json.toString())
            if (!token.isNullOrBlank()) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            if (payload != null) {
                setBody(TextContent(payload, ContentType.Application.Json))
            }
        }
    }

    private suspend inline fun <reified T> execute(crossinline request: suspend () -> HttpResponse): T {
        val response = try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PlayniteApiException(e.toUserMessage(), e)
        }
        if (!response.status.isSuccess()) {
            val bodyText = try {
                response.bodyAsText()
            } catch (_: Exception) {
                ""
            }
            val serverMessage = extractServerMessage(bodyText)
            val unauthorized = response.status.value == 401 || response.status.value == 403
            throw PlayniteApiException(
                serverMessage ?: statusException(response.status).message ?: GENERIC_API_MESSAGE,
                null,
                isUnauthorized = unauthorized,
            )
        }
        return try {
            response.body<T>()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PlayniteApiException(UNEXPECTED_RESPONSE_MESSAGE, e)
        }
    }

    private fun extractServerMessage(body: String): String? {
        if (body.isBlank()) return null
        return try {
            val envelope = json.decodeFromString(ServerErrorEnvelope.serializer(), body)
            envelope.error?.takeIf { it.isNotBlank() } ?: envelope.message?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun defaultClient(): HttpClient = HttpClient(CIO) {
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        explicitNulls = false
                    }
                )
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 15_000
            }
        }

        fun create(): PlayniteApi = PlayniteApi(defaultClient())
    }
}