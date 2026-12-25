package com.example.playnitecompanion.data.model

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun playtimeIsReportedInSecondsAndExposedInHours() {
        val game = json.decodeFromString<Game>(
            """{"Id":"1","Name":"Test","Playtime":7200}"""
        )

        assertEquals(7200.0, game.playtimeSeconds!!, 0.0)
        assertEquals(2.0, game.playtimeHours, 0.0001)
    }

    @Test
    fun missingPlaytimeIsZeroHours() {
        val game = json.decodeFromString<Game>("""{"Id":"1","Name":"Test"}""")

        assertEquals(0.0, game.playtimeHours, 0.0)
    }

    @Test
    fun missingSourceAndPlatformFallBackToUnknown() {
        val game = json.decodeFromString<Game>("""{"Id":"1","Name":"Test","Source":null,"Platforms":null}""")

        assertEquals(Game.UNKNOWN, game.sourceName)
        assertEquals(Game.UNKNOWN, game.platformName)
    }

    @Test
    fun blankSourceNameFallsBackToUnknown() {
        val game = json.decodeFromString<Game>("""{"Id":"1","Name":"Test","Source":{"Name":"  "}}""")

        assertEquals(Game.UNKNOWN, game.sourceName)
    }

    @Test
    fun sourceAndPlatformNamesAreReadFromPlayniteShape() {
        val game = json.decodeFromString<Game>(
            """{"Id":"1","Name":"Test","Source":{"Id":"s","Name":"Steam"},"Platforms":[{"Name":"PC (Windows)"}]}"""
        )

        assertEquals("Steam", game.sourceName)
        assertEquals("PC (Windows)", game.platformName)
    }

    @Test
    fun installedIsDerivedFromInstallDirectory() {
        val installed = json.decodeFromString<Game>(
            """{"Id":"1","Name":"Test","InstallDirectory":"C:\\Games\\Test"}"""
        )
        val notInstalled = json.decodeFromString<Game>("""{"Id":"2","Name":"Test","InstallDirectory":null}""")
        val blank = json.decodeFromString<Game>("""{"Id":"3","Name":"Test","InstallDirectory":"   "}""")

        assertTrue(installed.isInstalled)
        assertFalse(notInstalled.isInstalled)
        assertFalse(blank.isInstalled)
    }

    @Test
    fun unknownFieldsFromTheExporterAreIgnored() {
        val game = json.decodeFromString<Game>(
            """{"Id":"1","Name":"Test","Source":{"Id":"s","Name":"Steam","SupprgaessNotifications":null},"ExtraField":true}"""
        )

        assertEquals("Steam", game.sourceName)
    }
}
