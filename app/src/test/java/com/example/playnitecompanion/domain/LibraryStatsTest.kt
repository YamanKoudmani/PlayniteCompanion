package com.example.playnitecompanion.domain

import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.data.model.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryStatsTest {

    private fun game(
        id: String,
        name: String,
        source: String? = null,
        playtimeHours: Double? = null,
        installDir: String? = null,
    ): Game = Game(
        id = id,
        name = name,
        source = source?.let { Source(name = it) },
        playtimeSeconds = playtimeHours?.times(3600.0),
        installDir = installDir,
    )

    @Test
    fun emptyLibraryReturnsEmptyStats() {
        val stats = emptyList<Game>().libraryStats()

        assertEquals(LibraryStats.EMPTY, stats)
        assertEquals(0, stats.totalGames)
        assertEquals(0, stats.installedGames)
        assertEquals(0, stats.playedGames)
        assertEquals(0.0, stats.totalPlaytimeHours, 0.0)
        assertTrue(stats.bySource.isEmpty())
        assertTrue(stats.topGames.isEmpty())
    }

    @Test
    fun totalsAndCountsAreComputedFromAllGames() {
        val games = listOf(
            game("a", "Alpha", source = "Steam", playtimeHours = 10.0, installDir = "/games/a"),
            game("b", "Beta", source = "Steam", playtimeHours = 2.5, installDir = "   "),
            game("c", "Gamma", source = "GOG", playtimeHours = 0.0, installDir = "/games/c"),
            game("d", "Delta", source = null, playtimeHours = null, installDir = "/games/d"),
        )

        val stats = games.libraryStats()

        assertEquals(4, stats.totalGames)
        assertEquals(3, stats.installedGames)
        assertEquals(2, stats.playedGames)
        assertEquals(12.5, stats.totalPlaytimeHours, 1e-9)
    }

    @Test
    fun bySourceGroupsCountsSortsAndIncludesUnknownSource() {
        val games = listOf(
            game("steam-1", "Steam One", source = "Steam", playtimeHours = 10.0),
            game("steam-2", "Steam Two", source = "Steam", playtimeHours = 2.0),
            game("gog-1", "GOG One", source = "gog", playtimeHours = 4.0),
            game("gog-2", "GOG Two", source = "gog", playtimeHours = 1.0),
            game("amazon-1", "Amazon One", source = "Amazon", playtimeHours = 0.0),
            game("epic-1", "Epic One", source = "Epic", playtimeHours = 3.0),
            game("unknown-1", "Unknown One", source = "   ", playtimeHours = 1.5),
        )

        val stats = games.libraryStats()

        assertEquals(
            listOf(
                SourceStat(source = "gog", gameCount = 2, playtimeHours = 5.0),
                SourceStat(source = "Steam", gameCount = 2, playtimeHours = 12.0),
                SourceStat(source = "Amazon", gameCount = 1, playtimeHours = 0.0),
                SourceStat(source = "Epic", gameCount = 1, playtimeHours = 3.0),
                SourceStat(source = "Unknown", gameCount = 1, playtimeHours = 1.5),
            ),
            stats.bySource,
        )
        assertEquals(7, stats.totalGames)
    }

    @Test
    fun topGamesAreLimitedSortedAndExcludeNonPositivePlaytime() {
        val games = listOf(
            game("a", "Alpha", playtimeHours = 5.0),
            game("b", "Beta", playtimeHours = 20.0),
            game("c", "Gamma", playtimeHours = 20.0),
            game("d", "delta", playtimeHours = 5.0),
            game("e", "Epsilon", playtimeHours = 1.0),
            game("f", "Foxtrot", playtimeHours = 2.0),
            game("z", "Zero", playtimeHours = 0.0),
            game("n", "NoPlaytime", playtimeHours = null),
        )

        val defaultStats = games.libraryStats()
        assertEquals(listOf("b", "c", "a", "d", "f"), defaultStats.topGames.map { it.id })
        assertEquals(6, defaultStats.playedGames)

        val allPositive = games.libraryStats(topGamesLimit = 10)
        assertEquals(listOf("b", "c", "a", "d", "f", "e"), allPositive.topGames.map { it.id })

        assertEquals(
            listOf("b", "c"),
            games.libraryStats(topGamesLimit = 2).topGames.map { it.id },
        )
        assertTrue(games.libraryStats(topGamesLimit = 0).topGames.isEmpty())
        assertTrue(games.libraryStats(topGamesLimit = -3).topGames.isEmpty())
    }
}
