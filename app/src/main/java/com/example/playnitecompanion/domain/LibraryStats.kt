package com.example.playnitecompanion.domain

import com.example.playnitecompanion.data.model.Game
import java.util.Locale

data class SourceStat(
    val source: String,
    val gameCount: Int,
    val playtimeHours: Double,
)

data class LibraryStats(
    val totalGames: Int = 0,
    val installedGames: Int = 0,
    val playedGames: Int = 0,
    val totalPlaytimeHours: Double = 0.0,
    val bySource: List<SourceStat> = emptyList(),
    val topGames: List<Game> = emptyList(),
) {
    companion object {
        val EMPTY = LibraryStats()
    }
}

fun List<Game>.libraryStats(topGamesLimit: Int = 5): LibraryStats {
    if (isEmpty()) return LibraryStats.EMPTY

    val bySource = groupBy { it.sourceName }
        .map { (source, games) ->
            SourceStat(
                source = source,
                gameCount = games.size,
                playtimeHours = games.sumOf { it.playtimeHours },
            )
        }
        .sortedWith(
            compareByDescending<SourceStat> { it.gameCount }
                .thenBy { it.source.lowercase(Locale.ROOT) },
        )

    val topGames = filter { it.playtimeHours > 0.0 }
        .sortedWith(
            compareByDescending<Game> { it.playtimeHours }
                .thenBy { it.name.lowercase(Locale.ROOT) },
        )
        .take(maxOf(0, topGamesLimit))

    return LibraryStats(
        totalGames = size,
        installedGames = count { it.isInstalled },
        playedGames = count { it.playtimeHours > 0.0 },
        totalPlaytimeHours = sumOf { it.playtimeHours },
        bySource = bySource,
        topGames = topGames,
    )
}
