package com.example.playnitecompanion.data.cache

import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.data.model.Platform
import com.example.playnitecompanion.data.model.Source
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GamesCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val sampleGames = listOf(
        Game(
            id = "game-1",
            name = "Hades",
            source = Source(id = "source-1", name = "Steam", suppressNotifications = false),
            platforms = listOf(Platform(id = "platform-1", name = "PC (Windows)")),
            playtimeSeconds = 605889.0,
            installDir = "C:\\Games\\Hades",
        ),
        Game(
            id = "game-2",
            name = "Celeste",
        ),
    )

    @Test
    fun saveThenLoad_roundTripsGamesAndTimestamp() {
        val file = File(tempFolder.root, "cache/library.json")
        val cache = GamesCache(file)
        val savedAt = 1_700_000_000_000L

        cache.save(sampleGames, savedAt)

        assertTrue(file.exists())
        assertTrue(file.parentFile?.isDirectory == true)
        val loaded = cache.load()
        assertNotNull(loaded)
        assertEquals(savedAt, loaded!!.savedAtMillis)
        assertEquals(sampleGames, loaded.games)
        assertNull(loaded.serverUrl)
    }

    @Test
    fun cachedLibrary_serializesAndRoundTripsServerUrl() {
        val library = CachedLibrary(
            savedAtMillis = 1_700_000_000_000L,
            games = sampleGames,
            serverUrl = "http://192.168.1.222:9999",
        )
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

        val encoded = json.encodeToString(CachedLibrary.serializer(), library)

        assertTrue(encoded.contains("\"serverUrl\":\"http://192.168.1.222:9999\""))
        val decoded = json.decodeFromString(CachedLibrary.serializer(), encoded)
        assertEquals(library, decoded)
        assertEquals("http://192.168.1.222:9999", decoded.serverUrl)
    }

    @Test
    fun load_decodesLegacyJsonWithoutServerUrl() {
        val file = tempFolder.newFile("legacy.json")
        file.writeText(
            """{"savedAtMillis":1700000000000,"games":[{"Id":"game-1","Name":"Hades","Playtime":605889.0}]}"""
        )

        val loaded = GamesCache(file).load()

        assertNotNull(loaded)
        assertEquals(1_700_000_000_000L, loaded!!.savedAtMillis)
        assertEquals(1, loaded.games.size)
        assertEquals("game-1", loaded.games[0].id)
        assertEquals("Hades", loaded.games[0].name)
        assertEquals(605889.0, loaded.games[0].playtimeSeconds!!, 0.0)
        assertNull(loaded.serverUrl)
    }

    @Test
    fun save_storesServerUrl() {
        val file = File(tempFolder.root, "library.json")
        val cache = GamesCache(file)
        val serverUrl = "http://192.168.1.222:9999"

        cache.save(sampleGames, savedAtMillis = 42L, serverUrl = serverUrl)

        val loaded = cache.load()
        assertNotNull(loaded)
        assertEquals(42L, loaded!!.savedAtMillis)
        assertEquals(sampleGames, loaded.games)
        assertEquals(serverUrl, loaded.serverUrl)
        assertTrue(file.readText().contains(serverUrl))
    }

    @Test
    fun save_overwritesExistingCacheFile() {
        val file = File(tempFolder.root, "library.json")
        val cache = GamesCache(file)
        cache.save(sampleGames, 100L)

        val updated = listOf(Game(id = "game-3", name = "Hollow Knight", playtimeSeconds = 42.0))
        cache.save(updated, 200L)

        val loaded = cache.load()
        assertNotNull(loaded)
        assertEquals(200L, loaded!!.savedAtMillis)
        assertEquals(updated, loaded.games)
    }

    @Test
    fun save_usesCurrentTimeWhenTimestampOmitted() {
        val file = File(tempFolder.root, "library.json")
        val cache = GamesCache(file)
        val before = System.currentTimeMillis()

        cache.save(sampleGames)

        val loaded = cache.load()
        assertNotNull(loaded)
        assertTrue(loaded!!.savedAtMillis >= before)
        assertTrue(loaded.savedAtMillis <= System.currentTimeMillis())
    }

    @Test
    fun load_returnsNullAfterClear() {
        val file = File(tempFolder.root, "library.json")
        val cache = GamesCache(file)
        cache.save(sampleGames, 123L)
        assertNotNull(cache.load())

        cache.clear()

        assertFalse(file.exists())
        assertNull(cache.load())
    }

    @Test
    fun clear_ignoresMissingFile() {
        val cache = GamesCache(File(tempFolder.root, "never-created.json"))

        cache.clear()

        assertNull(cache.load())
    }

    @Test
    fun load_returnsNullWhenFileIsMissing() {
        val cache = GamesCache(File(tempFolder.root, "does-not-exist/library.json"))

        assertNull(cache.load())
    }

    @Test
    fun load_returnsNullWhenFileIsBlank() {
        val file = tempFolder.newFile("blank.json")
        file.writeText("   \n\t ")

        assertNull(GamesCache(file).load())
    }

    @Test
    fun load_returnsNullWhenFileIsCorrupt() {
        val file = tempFolder.newFile("corrupt.json")
        file.writeText("{ this is not valid json")

        assertNull(GamesCache(file).load())
    }

    @Test
    fun load_returnsNullForJsonWithWrongShape() {
        val file = tempFolder.newFile("wrong-shape.json")
        file.writeText("""["not", "a", "cached", "library"]""")

        assertNull(GamesCache(file).load())
    }
}

