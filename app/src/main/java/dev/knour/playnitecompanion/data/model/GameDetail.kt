package dev.knour.playnitecompanion.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GameDetail(
    @SerialName("Id")
    val id: String,

    @SerialName("Name")
    val name: String,

    @SerialName("Description")
    val description: String? = null,

    @SerialName("Source")
    val source: Source? = null,

    @SerialName("Platforms")
    val platforms: List<Platform>? = null,

    @SerialName("Genres")
    val genres: List<NamedRef>? = null,

    @SerialName("Tags")
    val tags: List<NamedRef>? = null,

    @SerialName("Developers")
    val developers: List<NamedRef>? = null,

    @SerialName("Publishers")
    val publishers: List<NamedRef>? = null,

    @SerialName("ReleaseDate")
    val releaseDate: ReleaseDateDto? = null,

    @SerialName("CriticScore")
    val criticScore: Int? = null,

    @SerialName("CommunityScore")
    val communityScore: Int? = null,

    @SerialName("UserScore")
    val userScore: Int? = null,

    @SerialName("Links")
    val links: List<LinkDto>? = null,

    @SerialName("Playtime")
    val playtimeSeconds: Double? = null,

    @SerialName("InstallDirectory")
    val installDir: String? = null,

    @SerialName("IsInstalled")
    val isInstalledFromServer: Boolean? = null,

    @SerialName("LastActivity")
    val lastActivityMillis: Long? = null,
) {
    val playtimeHours: Double
        get() = (playtimeSeconds ?: 0.0) / 3600.0

    val sourceName: String
        get() = source?.name?.takeIf { it.isNotBlank() } ?: Game.UNKNOWN

    val platformName: String
        get() = platforms
            .orEmpty()
            .mapNotNull { it.name?.takeIf(String::isNotBlank) }
            .distinct()
            .joinToString(", ")
            .ifBlank { Game.UNKNOWN }

    val isInstalled: Boolean
        get() = isInstalledFromServer ?: !installDir.isNullOrBlank()

    val genreNames: List<String>
        get() = genres.orEmpty().mapNotNull { it.displayName }.distinct()

    val tagNames: List<String>
        get() = tags.orEmpty().mapNotNull { it.displayName }.distinct()

    val developerNames: List<String>
        get() = developers.orEmpty().mapNotNull { it.displayName }.distinct()

    val publisherNames: List<String>
        get() = publishers.orEmpty().mapNotNull { it.displayName }.distinct()
}

@Serializable
data class ReleaseDateDto(
    @SerialName("Year")
    val year: Int? = null,

    @SerialName("Month")
    val month: Int? = null,

    @SerialName("Day")
    val day: Int? = null,
) {
    val displayText: String?
        get() {
            val y = year ?: return null
            val monthName = month?.takeIf { it in 1..12 }?.let { MONTHS[it - 1] }
            return when {
                monthName != null && day != null -> "$monthName $day, $y"
                monthName != null -> "$monthName $y"
                else -> y.toString()
            }
        }

    private companion object {
        val MONTHS = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December",
        )
    }
}

@Serializable
data class LinkDto(
    @SerialName("Name")
    val name: String? = null,

    @SerialName("Url")
    val url: String? = null,
)