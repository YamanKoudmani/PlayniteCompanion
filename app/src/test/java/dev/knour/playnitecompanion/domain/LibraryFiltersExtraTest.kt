package dev.knour.playnitecompanion.domain

import dev.knour.playnitecompanion.data.model.Game
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFiltersExtraTest {

    private fun game(id: String, name: String, playtimeSeconds: Double? = null, lastActivity: Long? = null) =
        Game(
            id = id,
            name = name,
            playtimeSeconds = playtimeSeconds,
            lastActivityMillis = lastActivity,
        )

    @Test
    fun unplayedOnlyKeepsGamesWithNoPositivePlaytime() {
        val games = listOf(
            game("zero", "Zero", 0.0),
            game("null", "Null", null),
            game("played", "Played", 3600.0),
        )

        assertEquals(
            listOf("null", "zero"),
            games.applyLibraryFilter(LibraryFilter(unplayedOnly = true)).map { it.id },
        )
    }

    @Test
    fun recentlyPlayedSortsNewestFirstAndNullsLast() {
        val games = listOf(
            game("none", "None", lastActivity = null),
            game("old", "Old", lastActivity = 1_000L),
            game("new", "New", lastActivity = 5_000L),
        )

        assertEquals(
            listOf("new", "old", "none"),
            games.applyLibraryFilter(
                LibraryFilter(
                    sortField = SortField.RECENTLY_PLAYED,
                    sortDirection = SortDirection.DESCENDING,
                ),
            ).map { it.id },
        )
    }

    @Test
    fun unplayedAndPlayedFiltersIntersectWhenBothSet() {
        val games = listOf(
            game("zero", "Zero", 0.0),
            game("played", "Played", 60.0),
        )

        assertEquals(
            emptyList<String>(),
            games.applyLibraryFilter(LibraryFilter(playedOnly = true, unplayedOnly = true)).map { it.id },
        )
    }
}
