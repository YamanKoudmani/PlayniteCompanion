package com.example.playnitecompanion.data.remote

import com.example.playnitecompanion.data.ServerUrl
import com.example.playnitecompanion.data.model.Game
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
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
class PlayniteApiException(message: String, cause: Throwable? = null) : Exception(message, cause)

private const val INVALID_SERVER_MESSAGE =
    "Invalid server address. Use a format like http://192.168.1.222:9999."

private const val UNEXPECTED_RESPONSE_MESSAGE =
    "The server sent an unexpected response. Make sure the Playnite bridge is running and returning the game list."

private const val GENERIC_API_MESSAGE = "Something went wrong while talking to the server."

private const val TIMEOUT_MESSAGE =
    "Connection timed out. Make sure the Playnite bridge is running and your phone is on the same Wi-Fi network."

private const val UNREACHABLE_MESSAGE =
    "Could not reach the server. Check the address and that your PC is turned on and on the same Wi-Fi network."

private const val SSL_MESSAGE = "Secure connection failed. Try http:// for a local Playnite bridge."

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

    suspend fun getGames(serverUrl: String): List<Game> {
        val base = ServerUrl.normalize(serverUrl)
            ?: throw PlayniteApiException(INVALID_SERVER_MESSAGE)

        val response = try {
            client.get("$base/games") {
                header(HttpHeaders.Accept, ContentType.Application.Json.toString())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PlayniteApiException(e.toUserMessage(), e)
        }

        val status = response.status
        if (!status.isSuccess()) {
            val message = if (status.value == 404) {
                "The server did not recognise the request (HTTP 404). Check the address and port."
            } else {
                "Server returned HTTP ${status.value}."
            }
            throw PlayniteApiException(message)
        }

        return try {
            response.body<List<Game>>()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PlayniteApiException(UNEXPECTED_RESPONSE_MESSAGE, e)
        }
    }

    fun coverUrl(serverUrl: String, gameId: String): String {
        val base = ServerUrl.normalize(serverUrl) ?: return ""
        return "$base/game-cover/${gameId.encodeURLPathPart()}"
    }

    suspend fun testConnection(serverUrl: String): Result<Int> {
        val base = ServerUrl.normalize(serverUrl)
            ?: return Result.failure(PlayniteApiException(INVALID_SERVER_MESSAGE))
        return try {
            Result.success(getGames(base).size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    override fun close() {
        client.close()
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

