package dev.knour.playnitecompanion.data.settings

import dev.knour.playnitecompanion.data.ServerUrl

data class AppSettings(
    val serverUrl: String = ServerUrl.DEFAULT,
    val gridView: Boolean = true,
    val authToken: String = "",
    val pcMacAddress: String = "",
    val onboardingCompleted: Boolean = false,
    val serverName: String = "",
)