package dev.knour.playnitecompanion.data.cache

import dev.knour.playnitecompanion.data.ServerUrl
import dev.knour.playnitecompanion.data.model.Game
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Snapshot of the last successfully fetched game library. */
@Serializable
data class CachedLibrary(
    val savedAtMillis: Long,
    val games: List<Game>,
    val serverUrl: String? = null,
)

/**
 * Stores one cached library per server URL, so switching bridges keeps each server's snapshot.
 * Files written by older versions to [legacyFile] are still accepted as a fallback.
 */
class GamesCache(
    private val directory: File,
    private val legacyFile: File? = null,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    },
) {

    fun load(serverUrl: String): CachedLibrary? {
        val normalized = ServerUrl.normalize(serverUrl) ?: return null
        val primary = fileFor(normalized).takeIf { it.isFile }?.let { readFile(it) }
        if (primary != null && matches(primary, normalized)) return primary
        val legacy = legacyFile?.takeIf { it.isFile }?.let { readFile(it) }
        if (legacy != null && matches(legacy, normalized)) return legacy
        return null
    }

    fun save(
        games: List<Game>,
        savedAtMillis: Long = System.currentTimeMillis(),
        serverUrl: String,
    ) {
        val normalized = ServerUrl.normalize(serverUrl) ?: return
        writeAtomic(fileFor(normalized), encode(games, savedAtMillis, normalized))
    }

    fun clear(serverUrl: String) {
        val normalized = ServerUrl.normalize(serverUrl) ?: return
        try {
            fileFor(normalized).delete()
        } catch (_: Exception) {
            // Ignore failures while clearing the cache.
        }
    }

    fun clearAll() {
        try {
            directory.listFiles()?.forEach { it.delete() }
            legacyFile?.delete()
        } catch (_: Exception) {
            // Ignore failures while clearing the cache.
        }
    }

    private fun matches(cached: CachedLibrary, normalizedUrl: String): Boolean =
        cached.serverUrl == null || cached.serverUrl == normalizedUrl

    private fun fileFor(normalizedUrl: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalizedUrl.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(directory, "$digest.json")
    }

    private fun encode(games: List<Game>, savedAtMillis: Long, serverUrl: String): String =
        json.encodeToString(CachedLibrary.serializer(), CachedLibrary(savedAtMillis, games, serverUrl))

    private fun readFile(file: File): CachedLibrary? = try {
        val raw = file.readText()
        if (raw.isBlank()) null else json.decodeFromString(CachedLibrary.serializer(), raw)
    } catch (_: Exception) {
        null
    }

    private fun writeAtomic(target: File, content: String) {
        var tempFile: File? = null
        try {
            val parent = target.absoluteFile.parentFile
            if (parent != null && !parent.exists()) parent.mkdirs()
            val temp = File(parent, target.name + "." + System.nanoTime() + ".tmp")
            tempFile = temp
            temp.writeText(content)
            if (temp.renameTo(target)) return
            if (target.exists() && target.delete()) {
                temp.renameTo(target)
            }
        } catch (_: IOException) {
            // Caching is best effort, so a failed write must not interrupt the refresh flow.
        } finally {
            val leftover = tempFile
            if (leftover != null) {
                try {
                    if (leftover.exists()) leftover.delete()
                } catch (_: Exception) {
                    // Ignore cleanup failures.
                }
            }
        }
    }
}