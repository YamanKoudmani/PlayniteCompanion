package com.example.playnitecompanion

import android.app.Application

class PlayniteApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
