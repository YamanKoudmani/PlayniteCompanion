package dev.knour.playnitecompanion.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NamedRef(
    @SerialName("Id")
    val id: String? = null,

    @SerialName("Name")
    val name: String? = null,
) {
    val displayName: String?
        get() = name?.takeIf { it.isNotBlank() }
}

@Serializable
data class Game(
    @SerialName("Id")
    val id: String,

    @SerialName("Name")
    val name: String,

    @SerialName("Source")
    val source: Source? = null,

    @SerialName("Platforms")
    val platforms: List<Platform>? = null,

    /** Playnite reports playtime in seconds. */
    @SerialName("Playtime")
    val playtimeSeconds: Double? = null,

    @SerialName("InstallDirectory")
    val installDir: String? = null,

    @SerialName("Genres")
    val genres: List<NamedRef>? = null,

    @SerialName("Tags")
    val tags: List<NamedRef>? = null,

    /** Authoritative install state reported by the bridge; null falls back to InstallDirectory. */
    @SerialName("IsInstalled")
    val isInstalledFromServer: Boolean? = null,

    /** Last activity time in epoch milliseconds, used for the Recently played sort. */
    @SerialName("LastActivity")
    val lastActivityMillis: Long? = null,
) {
    /** Playtime converted to hours for display. */
    val playtimeHours: Double
        get() = (playtimeSeconds ?: 0.0) / 3600.0

    val sourceName: String
        get() = source?.name?.takeIf { it.isNotBlank() } ?: UNKNOWN

    val platformName: String
        get() = platforms
            .orEmpty()
            .mapNotNull { it.name?.takeIf(String::isNotBlank) }
            .distinct()
            .joinToString(", ")
            .ifBlank { UNKNOWN }

    val isInstalled: Boolean
        get() = isInstalledFromServer ?: !installDir.isNullOrBlank()

    val genreNames: List<String>
        get() = genres.orEmpty().mapNotNull { it.displayName }.distinct()

    val tagNames: List<String>
        get() = tags.orEmpty().mapNotNull { it.displayName }.distinct()

    companion object {
        const val UNKNOWN = "Unknown"
    }
}

@Serializable
data class Platform(
    @SerialName("Id")
    val id: String? = null,

    @SerialName("Name")
    val name: String? = null,

    @SerialName("SpecificationId")
    val specificationId: String? = null,

    @SerialName("Icon")
    val icon: String? = null,

    @SerialName("Cover")
    val cover: String? = null,

    @SerialName("Background")
    val background: String? = null,
)

@Serializable
data class Source(
    @SerialName("Id")
    val id: String? = null,

    @SerialName("Name")
    val name: String? = null,

    @SerialName("SuppressNotifications")
    val suppressNotifications: Boolean? = null,
)