package dev.knour.playnitecompanion.data.cache

import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.NamedRef
import dev.knour.playnitecompanion.data.model.Platform
import dev.knour.playnitecompanion.data.model.Source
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

    private val cacheJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val serverA = "http://192.168.1.222:9999"
    private val serverB = "http://192.168.1.100:9999"

    private val sampleGames = listOf(
        Game(
            id = "game-1",
            name = "Hades",
            source = Source(id = "source-1", name = "Steam", suppressNotifications = false),
            platforms = listOf(Platform(id = "platform-1", name = "PC (Windows)")),
            playtimeSeconds = 605889.0,
            installDir = "C:\\Games\\Hades",
            genres = listOf(NamedRef(id = "genre-1", name = "Roguelike")),
            tags = listOf(NamedRef(id = "tag-1", name = "Indie")),
        ),
        Game(
            id = "game-2",
            name = "Celeste",
        ),
    )

    private val otherGames = listOf(
        Game(id = "other-1", name = "Hollow Knight", playtimeSeconds = 42.0),
    )

    private fun cacheDirectory(): File = File(tempFolder.root, "cache")

    private fun legacyFile(): File = File(tempFolder.root, "legacy-library.json")

    private fun writeLibrary(file: File, library: CachedLibrary) {
        file.writeText(cacheJson.encodeToString(CachedLibrary.serializer(), library))
    }

    private fun onlyPerServerFile(directory: File): File {
        val files = directory.listFiles().orEmpty().filter { it.isFile }
        assertEquals("Expected exactly one per-server cache file", 1, files.size)
        return files.single()
    }

    @Test
    fun saveThenLoad_roundTripsGamesTimestampAndNormalizedServerUrl() {
        val directory = cacheDirectory()
        val cache = GamesCache(directory)
        val savedAt = 1_700_000_000_000L

        cache.save(sampleGames, savedAt, "192.168.1.222:9999/")

        assertTrue(directory.isDirectory)
        onlyPerServerFile(directory)
        val loaded = cache.load(serverA)
        assertNotNull(loaded)
        assertEquals(savedAt, loaded!!.savedAtMillis)
        assertEquals(sampleGames, loaded.games)
        assertEquals(serverA, loaded.serverUrl)
        assertEquals(loaded, cache.load("192.168.1.222:9999/"))
    }

    @Test
    fun saveWithoutTimestamp_usesCurrentTime() {
        val cache = GamesCache(cacheDirectory())
        val before = System.currentTimeMillis()

        cache.save(sampleGames, serverUrl = serverA)

        val loaded = cache.load(serverA)
        assertNotNull(loaded)
        assertTrue(loaded!!.savedAtMillis >= before)
        assertTrue(loaded.savedAtMillis <= System.currentTimeMillis())
    }

    @Test
    fun separateServerUrls_keepIndependentSnapshots() {
        val cache = GamesCache(cacheDirectory())

        cache.save(sampleGames, savedAtMillis = 100L, serverUrl = serverA)
        cache.save(otherGames, savedAtMillis = 200L, serverUrl = "192.168.1.100:9999/")

        val loadedA = cache.load("192.168.1.222:9999/")
        val loadedB = cache.load(serverB)
        assertNotNull(loadedA)
        assertNotNull(loadedB)
        assertEquals(sampleGames, loadedA!!.games)
        assertEquals(100L, loadedA.savedAtMillis)
        assertEquals(serverA, loadedA.serverUrl)
        assertEquals(otherGames, loadedB!!.games)
        assertEquals(200L, loadedB.savedAtMillis)
        assertEquals(serverB, loadedB.serverUrl)
        assertEquals(loadedA, cache.load(serverA))
    }

    @Test
    fun clearServerUrl_removesOnlyThatServersSnapshot() {
        val directory = cacheDirectory()
        val cache = GamesCache(directory)
        cache.save(sampleGames, savedAtMillis = 100L, serverUrl = serverA)
        cache.save(otherGames, savedAtMillis = 200L, serverUrl = serverB)

        cache.clear("192.168.1.222:9999/")

        assertNull(cache.load(serverA))
        val loadedB = cache.load(serverB)
        assertNotNull(loadedB)
        assertEquals(otherGames, loadedB!!.games)
        assertEquals(1, directory.listFiles().orEmpty().count { it.isFile })
    }

    @Test
    fun clearAll_removesAllServerSnapshotsAndLegacyFile() {
        val directory = cacheDirectory()
        val legacy = legacyFile()
        val cache = GamesCache(directory, legacy)
        cache.save(sampleGames, savedAtMillis = 100L, serverUrl = serverA)
        cache.save(otherGames, savedAtMillis = 200L, serverUrl = serverB)
        writeLibrary(
            legacy,
            CachedLibrary(savedAtMillis = 50L, games = otherGames, serverUrl = null),
        )

        cache.clearAll()

        assertNull(cache.load(serverA))
        assertNull(cache.load(serverB))
        assertFalse(legacy.exists())
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun save_invalidServerUrl_isNoOp() {
        val directory = cacheDirectory()
        val cache = GamesCache(directory)
        val invalidUrls = listOf(
            "",
            "   ",
            "ftp://192.168.1.222:9999",
            "http://192.168.1.222:9999?page=1",
            "http://192.168.1.222:9999#games",
        )

        for (invalidUrl in invalidUrls) {
            cache.save(sampleGames, savedAtMillis = 42L, serverUrl = invalidUrl)
        }

        assertFalse(directory.exists())
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun load_invalidOrUnknownServerUrl_returnsNull() {
        val cache = GamesCache(cacheDirectory())
        cache.save(sampleGames, savedAtMillis = 42L, serverUrl = serverA)

        assertNull(cache.load(""))
        assertNull(cache.load("   "))
        assertNull(cache.load("ftp://192.168.1.222:9999"))
        assertNull(cache.load("http://192.168.1.222:9999?debug=1"))
        assertNull(cache.load(serverB))
        assertNotNull(cache.load(serverA))
    }

    @Test
    fun load_missingCache_returnsNull() {
        val cache = GamesCache(File(tempFolder.root, "never-created"))

        assertNull(cache.load(serverA))
    }

    @Test
    fun load_corruptOrBlankPerServerFile_returnsNull() {
        val cases = listOf(
            "blank" to "   \n\t ",
            "corrupt" to "{ this is not valid json",
            "wrong-shape" to "[\"not\", \"a\", \"library\"]",
        )

        for ((name, rawContents) in cases) {
            val directory = File(tempFolder.root, name)
            val cache = GamesCache(directory)
            cache.save(sampleGames, savedAtMillis = 42L, serverUrl = serverA)
            onlyPerServerFile(directory).writeText(rawContents)

            assertNull("Expected null for " + name + " cache file", cache.load(serverA))
        }
    }

    @Test
    fun legacyFileWithNullServerUrl_isAcceptedForServer() {
        val legacy = legacyFile()
        val library = CachedLibrary(
            savedAtMillis = 111L,
            games = sampleGames,
            serverUrl = null,
        )
        writeLibrary(legacy, library)
        val cache = GamesCache(cacheDirectory(), legacy)

        assertEquals(library, cache.load("192.168.1.222:9999/"))
        assertEquals(library, cache.load(serverA))
    }

    @Test
    fun legacyFileWithMatchingServerUrl_isAccepted() {
        val legacy = legacyFile()
        val library = CachedLibrary(
            savedAtMillis = 222L,
            games = sampleGames,
            serverUrl = serverA,
        )
        writeLibrary(legacy, library)
        val cache = GamesCache(cacheDirectory(), legacy)

        assertEquals(library, cache.load("192.168.1.222:9999/"))
        assertNull(cache.load(serverB))
    }

    @Test
    fun legacyFileWithDifferentServerUrl_isRejected() {
        val legacy = legacyFile()
        val library = CachedLibrary(
            savedAtMillis = 333L,
            games = sampleGames,
            serverUrl = serverB,
        )
        writeLibrary(legacy, library)
        val cache = GamesCache(cacheDirectory(), legacy)

        assertNull(cache.load(serverA))
        assertTrue(legacy.exists())
    }

    @Test
    fun perServerFile_winsOverLegacyFile() {
        val directory = cacheDirectory()
        val legacy = legacyFile()
        writeLibrary(
            legacy,
            CachedLibrary(savedAtMillis = 100L, games = otherGames, serverUrl = serverA),
        )
        val cache = GamesCache(directory, legacy)

        cache.save(sampleGames, savedAtMillis = 200L, serverUrl = serverA)

        val loaded = cache.load(serverA)
        assertNotNull(loaded)
        assertEquals(200L, loaded!!.savedAtMillis)
        assertEquals(sampleGames, loaded.games)
        assertEquals(serverA, loaded.serverUrl)
        assertTrue(legacy.exists())
    }
}
