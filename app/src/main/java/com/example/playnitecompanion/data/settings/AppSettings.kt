package com.example.playnitecompanion.data.settings

import com.example.playnitecompanion.data.ServerUrl

data class AppSettings(
    val serverUrl: String = ServerUrl.DEFAULT,
    val gridView: Boolean = true,
)
