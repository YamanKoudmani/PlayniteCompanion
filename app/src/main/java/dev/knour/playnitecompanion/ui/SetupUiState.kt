package dev.knour.playnitecompanion.ui

import dev.knour.playnitecompanion.data.ServerUrl
import dev.knour.playnitecompanion.data.model.DiscoveredServer

/** State of the guided first-run setup and pairing screen. */
data class SetupUiState(
    val serverUrl: String = ServerUrl.DEFAULT,
    val pairingCode: String = "",
    val deviceName: String = "",
    val discoveredServers: List<DiscoveredServer> = emptyList(),
    val isDiscovering: Boolean = false,
    val isPairing: Boolean = false,
    val discoveredOnce: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)