package dev.knour.playnitecompanion.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ServerHealth(
    @SerialName("Status")
    val status: String = "ok",

    @SerialName("Name")
    val name: String = "",

    @SerialName("Version")
    val version: String = "",

    @SerialName("Port")
    val port: Int? = null,

    @SerialName("AuthRequired")
    val authRequired: Boolean = false,

    @SerialName("Pairing")
    val pairing: Boolean = false,

    @SerialName("ApiVersion")
    val apiVersion: Int = 1,
) {
    val isHealthy: Boolean
        get() = status.equals("ok", ignoreCase = true)
}

@Serializable
data class PairRequest(
    @SerialName("Code")
    val code: String,

    @SerialName("DeviceName")
    val deviceName: String,
)

@Serializable
data class PairResponse(
    @SerialName("Token")
    val token: String = "",

    @SerialName("ServerName")
    val serverName: String = "",

    @SerialName("MacAddress")
    val macAddress: String? = null,
)

@Serializable
data class ServerInfo(
    @SerialName("Name")
    val name: String = "",

    @SerialName("Version")
    val version: String = "",

    @SerialName("Port")
    val port: Int? = null,

    @SerialName("MacAddress")
    val macAddress: String? = null,
)

@Serializable
data class ActionResponse(
    @SerialName("Success")
    val success: Boolean = false,

    @SerialName("Message")
    val message: String? = null,
)

@Serializable
data class DiscoveryResponse(
    @SerialName("Service")
    val service: String = "",

    @SerialName("Name")
    val name: String = "",

    @SerialName("Port")
    val port: Int = 9999,

    @SerialName("Version")
    val version: String = "",

    @SerialName("ApiVersion")
    val apiVersion: Int = 2,
) {
    val isCompanion: Boolean
        get() = service == "playnite-companion"
}

data class DiscoveredServer(
    val name: String,
    val host: String,
    val port: Int,
    val version: String = "",
) {
    val baseUrl: String
        get() = "http://$host:$port"

    val displayName: String
        get() = if (name.isBlank()) host else "$name ($host)"
}