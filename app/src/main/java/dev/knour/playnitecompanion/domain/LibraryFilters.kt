package dev.knour.playnitecompanion.domain

import dev.knour.playnitecompanion.data.model.Game
import java.util.Locale

enum class SortOrder(val label: String) {
    NAME_ASC("Name (A-Z)"),
    PLAYTIME_DESC("Highest playtime"),
    RECENTLY_PLAYED_DESC("Recently played"),
    SOURCE_ASC("Source"),
}

data class LibraryFilter(
    val query: String = "",
    val sources: Set<String> = emptySet(),
    val platforms: Set<String> = emptySet(),
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val installedOnly: Boolean = false,
    val playedOnly: Boolean = false,
    val unplayedOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val sort: SortOrder = SortOrder.NAME_ASC,
)

fun LibraryFilter.activeFilterCount(): Int =
    sources.size + platforms.size + genres.size + tags.size +
        listOf(installedOnly, playedOnly, unplayedOnly, favoritesOnly).count { it }

fun LibraryFilter.hasActiveFilters(): Boolean = query.isNotBlank() || activeFilterCount() > 0

fun List<Game>.applyLibraryFilter(
    filter: LibraryFilter,
    favorites: Set<String> = emptySet(),
): List<Game> {
    val trimmedQuery = filter.query.trim()
    val filtered = this.filter { game ->
        val matchesQuery = trimmedQuery.isEmpty() || game.name.contains(trimmedQuery, ignoreCase = true)
        val matchesSource = filter.sources.isEmpty() || game.sourceName in filter.sources
        val matchesPlatform = filter.platforms.isEmpty() || game.platformName in filter.platforms
        val matchesGenre = filter.genres.isEmpty() || game.genreNames.any { it in filter.genres }
        val matchesTag = filter.tags.isEmpty() || game.tagNames.any { it in filter.tags }
        val matchesInstalled = !filter.installedOnly || game.isInstalled
        val matchesPlayed = !filter.playedOnly || (game.playtimeSeconds ?: 0.0) > 0.0
        val matchesUnplayed = !filter.unplayedOnly || (game.playtimeSeconds ?: 0.0) <= 0.0
        val matchesFavorites = !filter.favoritesOnly || game.id in favorites
        matchesQuery && matchesSource && matchesPlatform && matchesGenre && matchesTag &&
            matchesInstalled && matchesPlayed && matchesUnplayed && matchesFavorites
    }

    val comparator: Comparator<Game> = when (filter.sort) {
        SortOrder.NAME_ASC -> compareBy<Game> { it.name.lowercase(Locale.ROOT) }
            .thenBy { it.id }
        SortOrder.PLAYTIME_DESC -> compareByDescending<Game> { it.playtimeHours }
            .thenBy { it.name.lowercase(Locale.ROOT) }
            .thenBy { it.id }
        SortOrder.RECENTLY_PLAYED_DESC -> compareByDescending<Game> { it.lastActivityMillis ?: Long.MIN_VALUE }
            .thenBy { it.name.lowercase(Locale.ROOT) }
            .thenBy { it.id }
        SortOrder.SOURCE_ASC -> compareBy<Game> { it.sourceName.lowercase(Locale.ROOT) }
            .thenBy { it.name.lowercase(Locale.ROOT) }
            .thenBy { it.id }
    }
    return filtered.sortedWith(comparator)
}

fun List<Game>.availableSources(): List<String> =
    map { it.sourceName }
        .distinct()
        .sortedWith(
            compareBy<String> { it == Game.UNKNOWN }
                .thenBy { it.lowercase(Locale.ROOT) },
        )

fun List<Game>.availablePlatforms(): List<String> =
    map { it.platformName }
        .distinct()
        .sortedBy { it.lowercase(Locale.ROOT) }

fun List<Game>.availableGenres(): List<String> =
    flatMap { it.genreNames }
        .distinct()
        .sortedBy { it.lowercase(Locale.ROOT) }

fun List<Game>.availableTags(): List<String> =
    flatMap { it.tagNames }
        .distinct()
        .sortedBy { it.lowercase(Locale.ROOT) }

fun formatPlaytime(hours: Double): String {
    if (!hours.isFinite() || hours <= 0.0) return "0 h"
    return if (hours < 10.0) {
        String.format(Locale.US, "%.1f h", hours)
    } else {
        String.format(Locale.US, "%,.0f h", hours)
    }
}
