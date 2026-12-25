package com.example.playnitecompanion.data.cache

import com.example.playnitecompanion.data.model.Game
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** Snapshot of the last successfully fetched game library. */
@Serializable
data class CachedLibrary(
    val savedAtMillis: Long,
    val games: List<Game>,
    val serverUrl: String? = null,
)

/**
 * Stores the last fetched library as JSON so the app can show it while offline.
 * Every operation is best effort and never throws.
 */
class GamesCache(
    private val file: File,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    },
) {

    fun load(): CachedLibrary? {
        return try {
            if (!file.isFile) return null
            val raw = file.readText()
            if (raw.isBlank()) return null
            decode(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun save(
        games: List<Game>,
        savedAtMillis: Long = System.currentTimeMillis(),
        serverUrl: String? = null,
    ) {
        var tempFile: File? = null
        try {
            val target = file.absoluteFile
            val directory = target.parentFile
            if (directory != null && !directory.exists()) {
                directory.mkdirs()
            }
            val temp = File(directory, target.name + "." + System.nanoTime() + ".tmp")
            tempFile = temp
            temp.writeText(encode(games, savedAtMillis, serverUrl))
            replace(temp, target)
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

    fun clear() {
        try {
            file.delete()
        } catch (_: Exception) {
            // Ignore failures while clearing the cache.
        }
    }

    private fun encode(games: List<Game>, savedAtMillis: Long, serverUrl: String?): String =
        json.encodeToString(
            CachedLibrary.serializer(),
            CachedLibrary(savedAtMillis, games, serverUrl),
        )

    private fun decode(raw: String): CachedLibrary? = try {
        json.decodeFromString(CachedLibrary.serializer(), raw)
    } catch (_: Exception) {
        null
    }

    private fun replace(temp: File, target: File): Boolean {
        if (temp.renameTo(target)) return true
        if (target.exists() && target.delete()) {
            return temp.renameTo(target)
        }
        return false
    }
}

