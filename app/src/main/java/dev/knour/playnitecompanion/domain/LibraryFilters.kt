package dev.knour.playnitecompanion.domain

import dev.knour.playnitecompanion.data.model.Game
import java.util.Locale

enum class SortDirection {
    ASCENDING,
    DESCENDING,
}

enum class SortField(val defaultDirection: SortDirection) {
    NAME(SortDirection.ASCENDING),
    PLAYTIME(SortDirection.DESCENDING),
    RECENTLY_PLAYED(SortDirection.DESCENDING),
    RECENTLY_ADDED(SortDirection.DESCENDING),
    RELEASE_DATE(SortDirection.DESCENDING),
    CRITIC_SCORE(SortDirection.DESCENDING),
    COMMUNITY_SCORE(SortDirection.DESCENDING),
    USER_SCORE(SortDirection.DESCENDING),
    HLTB(SortDirection.ASCENDING),
    SOURCE(SortDirection.ASCENDING),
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
    val sortField: SortField = SortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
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

    return filtered.sortedWith(Comparator { a, b -> compareGames(a, b, filter) })
}

private fun <T : Comparable<T>> compareNullable(a: T?, b: T?, direction: SortDirection): Int =
    when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        else -> {
            val comparison = a.compareTo(b)
            if (direction == SortDirection.ASCENDING) comparison else -comparison
        }
    }

private fun compareGames(a: Game, b: Game, filter: LibraryFilter): Int {
    val direction = filter.sortDirection
    val primary = when (filter.sortField) {
        SortField.NAME -> compareDirectional(
            a.name.lowercase(Locale.ROOT).compareTo(b.name.lowercase(Locale.ROOT)),
            direction,
        )
        SortField.PLAYTIME -> compareDirectional(a.playtimeHours.compareTo(b.playtimeHours), direction)
        SortField.RECENTLY_PLAYED -> compareNullable(a.lastActivityMillis, b.lastActivityMillis, direction)
        SortField.RECENTLY_ADDED -> compareNullable(a.addedAtMillis, b.addedAtMillis, direction)
        SortField.RELEASE_DATE -> compareNullable(a.releaseDateSortKey, b.releaseDateSortKey, direction)
        SortField.CRITIC_SCORE -> compareNullable(a.criticScore, b.criticScore, direction)
        SortField.COMMUNITY_SCORE -> compareNullable(a.communityScore, b.communityScore, direction)
        SortField.USER_SCORE -> compareNullable(a.userScore, b.userScore, direction)
        SortField.HLTB -> compareNullable(
            a.hltbSeconds?.takeIf { it > 0L },
            b.hltbSeconds?.takeIf { it > 0L },
            direction,
        )
        SortField.SOURCE -> compareDirectional(
            a.sourceName.lowercase(Locale.ROOT).compareTo(b.sourceName.lowercase(Locale.ROOT)),
            direction,
        )
    }
    if (primary != 0) return primary
    val nameComparison = a.name.lowercase(Locale.ROOT).compareTo(b.name.lowercase(Locale.ROOT))
    if (nameComparison != 0) return nameComparison
    return a.id.compareTo(b.id)
}

private fun compareDirectional(comparison: Int, direction: SortDirection): Int =
    if (direction == SortDirection.ASCENDING) comparison else -comparison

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
