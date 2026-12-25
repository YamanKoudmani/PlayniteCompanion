package dev.knour.playnitecompanion.data.model

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstalledStateTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun gameUsesAuthoritativeInstalledFlagWhenPresent() {
        val installed = json.decodeFromString<Game>(
            """{"Id":"1","Name":"A","InstallDirectory":null,"IsInstalled":true}"""
        )
        val notInstalled = json.decodeFromString<Game>(
            """{"Id":"2","Name":"B","InstallDirectory":"C:\\Games\\B","IsInstalled":false}"""
        )

        assertTrue(installed.isInstalled)
        assertFalse(notInstalled.isInstalled)
    }

    @Test
    fun gameFallsBackToInstallDirectoryWhenFlagMissing() {
        val installed = json.decodeFromString<Game>(
            """{"Id":"1","Name":"A","InstallDirectory":"C:\\Games\\A"}"""
        )
        val notInstalled = json.decodeFromString<Game>(
            """{"Id":"2","Name":"B","InstallDirectory":null}"""
        )

        assertTrue(installed.isInstalled)
        assertFalse(notInstalled.isInstalled)
    }

    @Test
    fun gameDetailUsesAuthoritativeInstalledFlag() {
        val installed = json.decodeFromString<GameDetail>(
            """{"Id":"1","Name":"A","InstallDirectory":null,"IsInstalled":true}"""
        )
        val notInstalled = json.decodeFromString<GameDetail>(
            """{"Id":"2","Name":"B","InstallDirectory":"C:\\Games\\B","IsInstalled":false}"""
        )

        assertTrue(installed.isInstalled)
        assertFalse(notInstalled.isInstalled)
    }

    @Test
    fun gameDetailFallsBackToInstallDirectoryWhenFlagMissing() {
        val installed = json.decodeFromString<GameDetail>(
            """{"Id":"1","Name":"A","InstallDirectory":"C:\\Games\\A"}"""
        )
        val notInstalled = json.decodeFromString<GameDetail>(
            """{"Id":"2","Name":"B","InstallDirectory":null}"""
        )

        assertTrue(installed.isInstalled)
        assertFalse(notInstalled.isInstalled)
    }
}