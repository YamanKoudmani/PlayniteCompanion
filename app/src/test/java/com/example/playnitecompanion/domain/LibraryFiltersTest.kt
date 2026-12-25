package com.example.playnitecompanion.domain

import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.data.model.Platform
import com.example.playnitecompanion.data.model.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class LibraryFiltersTest {

    private fun game(
        id: String,
        name: String,
        source: String? = null,
        platforms: List<String>? = null,
        playtimeHours: Double? = null,
        installDir: String? = null,
    ): Game = Game(
        id = id,
        name = name,
        source = source?.let { Source(name = it) },
        platforms = platforms?.map { Platform(name = it) },
        playtimeSeconds = playtimeHours?.times(3600.0),
        installDir = installDir,
    )

    @Test
    fun queryIsTrimmedAndCaseInsensitive() {
        val games = listOf(
            game("1", "Hollow Knight"),
            game("2", "Celeste"),
            game("3", "HADES"),
        )

        assertEquals(
            listOf("1"),
            games.applyLibraryFilter(LibraryFilter(query = "  hollow KNIGHT  ")).map { it.id },
        )
        assertEquals(
            listOf("2", "3", "1"),
            games.applyLibraryFilter(LibraryFilter(query = "   ")).map { it.id },
        )
    }

    @Test
    fun sourceFilterMatchesExactSourceNameIncludingUnknown() {
        val games = listOf(
            game("steam", "Alpha", source = "Steam"),
            game("gog", "Beta", source = "GOG"),
            game("missing", "Gamma"),
            game("blank", "Delta", source = "   "),
        )

        assertEquals(
            listOf("steam"),
            games.applyLibraryFilter(LibraryFilter(source = "Steam")).map { it.id },
        )
        assertEquals(
            listOf("blank", "missing"),
            games.applyLibraryFilter(LibraryFilter(source = Game.UNKNOWN)).map { it.id },
        )
    }

    @Test
    fun platformFilterMatchesExactJoinedPlatformName() {
        val games = listOf(
            game("pc", "PC Game", platforms = listOf("PC")),
            game("both", "Switch Game", platforms = listOf("PC", "Nintendo Switch")),
            game("unknown", "Mystery", platforms = null),
            game("blank", "Blank Platform", platforms = listOf(" ")),
        )

        assertEquals(
            listOf("pc"),
            games.applyLibraryFilter(LibraryFilter(platform = "PC")).map { it.id },
        )
        assertEquals(
            listOf("both"),
            games.applyLibraryFilter(LibraryFilter(platform = "PC, Nintendo Switch")).map { it.id },
        )
        assertEquals(
            listOf("blank", "unknown"),
            games.applyLibraryFilter(LibraryFilter(platform = Game.UNKNOWN)).map { it.id },
        )
    }

    @Test
    fun installedOnlyKeepsGamesWithNonBlankInstallDirectory() {
        val games = listOf(
            game("installed", "Installed", installDir = "/games/installed"),
            game("blank", "Blank", installDir = "   "),
            game("missing", "Missing", installDir = null),
        )

        assertEquals(
            listOf("installed"),
            games.applyLibraryFilter(LibraryFilter(installedOnly = true)).map { it.id },
        )
        assertEquals(
            listOf("blank", "installed", "missing"),
            games.applyLibraryFilter(LibraryFilter(installedOnly = false)).map { it.id },
        )
    }

    @Test
    fun favoritesOnlyKeepsGamesWhoseIdIsInFavorites() {
        val games = listOf(
            game("1", "Alpha"),
            game("2", "Beta"),
            game("3", "Gamma"),
        )

        assertEquals(
            listOf("1", "3"),
            games.applyLibraryFilter(
                LibraryFilter(favoritesOnly = true, sort = SortOrder.NAME_ASC),
                favorites = setOf("3", "1"),
            ).map { it.id },
        )
        assertEquals(
            listOf("1", "2", "3"),
            games.applyLibraryFilter(LibraryFilter(favoritesOnly = false)).map { it.id },
        )
    }

    @Test
    fun sortByNameIsCaseInsensitiveThenId() {
        val games = listOf(
            game("3", "bravo"),
            game("2", "Alpha"),
            game("1", "alpha"),
            game("4", "Beta"),
        )

        assertEquals(
            listOf("1", "2", "4", "3"),
            games.applyLibraryFilter(LibraryFilter(sort = SortOrder.NAME_ASC)).map { it.id },
        )
    }

    @Test
    fun sortByPlaytimeDescendingThenNameThenId() {
        val games = listOf(
            game("short", "Short", playtimeHours = 2.0),
            game("mid-b", "Same", playtimeHours = 5.0),
            game("long", "Long", playtimeHours = 10.0),
            game("mid-a", "same", playtimeHours = 5.0),
            game("mid-c", "alpha", playtimeHours = 5.0),
            game("zero", "Zero", playtimeHours = null),
        )

        assertEquals(
            listOf("long", "mid-c", "mid-a", "mid-b", "short", "zero"),
            games.applyLibraryFilter(LibraryFilter(sort = SortOrder.PLAYTIME_DESC)).map { it.id },
        )
    }

    @Test
    fun sortBySourceIsCaseInsensitiveThenNameThenId() {
        val games = listOf(
            game("s2", "same", source = "Steam"),
            game("g1", "Beta", source = "GOG"),
            game("u1", "Zelda"),
            game("g2", "alpha", source = "gog"),
            game("s1", "Same", source = "steam"),
        )

        assertEquals(
            listOf("g2", "g1", "s1", "s2", "u1"),
            games.applyLibraryFilter(LibraryFilter(sort = SortOrder.SOURCE_ASC)).map { it.id },
        )
    }

    @Test
    fun combinedFiltersAreAppliedBeforeSorting() {
        val games = listOf(
            game("a", "Hollow Knight", source = "Steam", platforms = listOf("PC"), playtimeHours = 20.0, installDir = "/games/a"),
            game("b", "Hollow Knight: Silksong", source = "Steam", platforms = listOf("PC"), playtimeHours = 50.0, installDir = "/games/b"),
            game("wrong-query", "Celeste", source = "Steam", platforms = listOf("PC"), playtimeHours = 100.0, installDir = "/games/c"),
            game("wrong-source", "Hollow Knight Demo", source = "GOG", platforms = listOf("PC"), playtimeHours = 100.0, installDir = "/games/d"),
            game("wrong-platform", "Hollow Knight Console", source = "Steam", platforms = listOf("Nintendo Switch"), playtimeHours = 100.0, installDir = "/games/e"),
            game("not-installed", "Hollow Knight Cloud", source = "Steam", platforms = listOf("PC"), playtimeHours = 100.0, installDir = "  "),
            game("not-favorite", "Hollow Knight Free", source = "Steam", platforms = listOf("PC"), playtimeHours = 100.0, installDir = "/games/g"),
        )

        val result = games.applyLibraryFilter(
            LibraryFilter(
                query = "  HOLLOW KNIGHT ",
                source = "Steam",
                platform = "PC",
                installedOnly = true,
                favoritesOnly = true,
                sort = SortOrder.PLAYTIME_DESC,
            ),
            favorites = setOf("a", "b", "wrong-query", "wrong-source", "wrong-platform", "not-installed"),
        )

        assertEquals(listOf("b", "a"), result.map { it.id })
    }

    @Test
    fun applyLibraryFilterReturnsNewListAndDoesNotMutateReceiver() {
        val games = listOf(
            game("c", "Charlie"),
            game("a", "Alpha"),
            game("b", "Beta"),
        )
        val originalIds = games.map { it.id }

        val result = games.applyLibraryFilter(LibraryFilter())

        assertNotSame(games, result)
        assertEquals(originalIds, games.map { it.id })
        assertEquals(listOf("a", "b", "c"), result.map { it.id })
    }

    @Test
    fun availableSourcesAreDistinctCaseInsensitiveSortedAndUnknownLast() {
        val games = listOf(
            game("1", "One", source = "Steam"),
            game("2", "Two", source = "Zeta"),
            game("3", "Three", source = "Epic Games"),
            game("4", "Four", source = "Steam"),
            game("5", "Five", source = "GOG"),
            game("6", "Six"),
            game("7", "Seven", source = "   "),
        )

        assertEquals(
            listOf("Epic Games", "GOG", "Steam", "Zeta", Game.UNKNOWN),
            games.availableSources(),
        )
    }

    @Test
    fun availablePlatformsAreDistinctAndSortedCaseInsensitively() {
        val games = listOf(
            game("1", "One", platforms = listOf("Xbox")),
            game("2", "Two", platforms = listOf("PC")),
            game("3", "Three", platforms = listOf("Nintendo Switch")),
            game("4", "Four", platforms = listOf("PC")),
            game("5", "Five", platforms = null),
        )

        assertEquals(
            listOf("Nintendo Switch", "PC", "Unknown", "Xbox"),
            games.availablePlatforms(),
        )
    }

    @Test
    fun formatPlaytimeHandlesEdgeCasesAndFormattingBuckets() {
        assertEquals("0 h", formatPlaytime(0.0))
        assertEquals("0 h", formatPlaytime(-0.1))
        assertEquals("0 h", formatPlaytime(Double.NaN))
        assertEquals("0 h", formatPlaytime(Double.POSITIVE_INFINITY))
        assertEquals("0 h", formatPlaytime(Double.NEGATIVE_INFINITY))
        assertEquals("1.5 h", formatPlaytime(1.5))
        assertEquals("10.0 h", formatPlaytime(9.99))
        assertEquals("10 h", formatPlaytime(10.0))
        assertEquals("96 h", formatPlaytime(96.4))
        assertEquals("2,111 h", formatPlaytime(2111.05))
    }
}
