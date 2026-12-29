package dev.knour.playnitecompanion.domain

import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.NamedRef
import dev.knour.playnitecompanion.data.model.Platform
import dev.knour.playnitecompanion.data.model.ReleaseDateDto
import dev.knour.playnitecompanion.data.model.Source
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
        genres: List<String>? = null,
        tags: List<String>? = null,
        addedAtMillis: Long? = null,
        releaseDate: ReleaseDateDto? = null,
        criticScore: Int? = null,
        communityScore: Int? = null,
        userScore: Int? = null,
        hltbSeconds: Long? = null,
    ): Game = Game(
        id = id,
        name = name,
        source = source?.let { Source(name = it) },
        platforms = platforms?.map { Platform(name = it) },
        playtimeSeconds = playtimeHours?.times(3600.0),
        installDir = installDir,
        genres = genres?.map { NamedRef(name = it) },
        tags = tags?.map { NamedRef(name = it) },
        addedAtMillis = addedAtMillis,
        releaseDate = releaseDate,
        criticScore = criticScore,
        communityScore = communityScore,
        userScore = userScore,
        hltbSeconds = hltbSeconds,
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
            games.applyLibraryFilter(LibraryFilter(sources = setOf("Steam"))).map { it.id },
        )
        assertEquals(
            listOf("blank", "missing"),
            games.applyLibraryFilter(LibraryFilter(sources = setOf(Game.UNKNOWN))).map { it.id },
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
            games.applyLibraryFilter(LibraryFilter(platforms = setOf("PC"))).map { it.id },
        )
        assertEquals(
            listOf("both"),
            games.applyLibraryFilter(LibraryFilter(platforms = setOf("PC, Nintendo Switch"))).map { it.id },
        )
        assertEquals(
            listOf("blank", "unknown"),
            games.applyLibraryFilter(LibraryFilter(platforms = setOf(Game.UNKNOWN))).map { it.id },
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
                LibraryFilter(favoritesOnly = true, sortField = SortField.NAME, sortDirection = SortDirection.ASCENDING),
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
            games.applyLibraryFilter(LibraryFilter(sortField = SortField.NAME, sortDirection = SortDirection.ASCENDING)).map { it.id },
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
            games.applyLibraryFilter(LibraryFilter(sortField = SortField.PLAYTIME, sortDirection = SortDirection.DESCENDING)).map { it.id },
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
            games.applyLibraryFilter(LibraryFilter(sortField = SortField.SOURCE, sortDirection = SortDirection.ASCENDING)).map { it.id },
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
                sources = setOf("Steam"),
                platforms = setOf("PC"),
                installedOnly = true,
                favoritesOnly = true,
                sortField = SortField.PLAYTIME, sortDirection = SortDirection.DESCENDING,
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

    @Test
    fun genreFilterMatchesExactGenreName() {
        val games = listOf(
            game("action", "Action Game", genres = listOf("Action")),
            game("multi", "Multi Genre", genres = listOf("RPG", "Action")),
            game("case", "Case Game", genres = listOf("action")),
            game("other", "Other Game", genres = listOf("RPG")),
            game("none", "No Genre"),
        )

        assertEquals(
            listOf("action", "multi"),
            games.applyLibraryFilter(LibraryFilter(genres = setOf("Action"))).map { it.id },
        )
        assertEquals(
            listOf("case"),
            games.applyLibraryFilter(LibraryFilter(genres = setOf("action"))).map { it.id },
        )
        assertEquals(
            listOf("multi", "other"),
            games.applyLibraryFilter(LibraryFilter(genres = setOf("RPG"))).map { it.id },
        )
        assertEquals(
            emptyList<String>(),
            games.applyLibraryFilter(LibraryFilter(genres = setOf("Act"))).map { it.id },
        )
    }

    @Test
    fun tagFilterMatchesExactTagName() {
        val games = listOf(
            game("coop", "Co-op Game", tags = listOf("Co-op")),
            game("multi", "Tagged Twice", tags = listOf("Indie", "Co-op")),
            game("case", "Lowercase Tag", tags = listOf("co-op")),
            game("indie", "Indie Game", tags = listOf("Indie")),
            game("none", "Untagged"),
        )

        assertEquals(
            listOf("coop", "multi"),
            games.applyLibraryFilter(LibraryFilter(tags = setOf("Co-op"))).map { it.id },
        )
        assertEquals(
            listOf("case"),
            games.applyLibraryFilter(LibraryFilter(tags = setOf("co-op"))).map { it.id },
        )
        assertEquals(
            listOf("indie", "multi"),
            games.applyLibraryFilter(LibraryFilter(tags = setOf("Indie"))).map { it.id },
        )
        assertEquals(
            emptyList<String>(),
            games.applyLibraryFilter(LibraryFilter(tags = setOf("Co"))).map { it.id },
        )
    }

    @Test
    fun playedOnlyKeepsGamesWithPositivePlaytime() {
        val games = listOf(
            game("played", "Played", playtimeHours = 1.5),
            game("tiny", "Tiny", playtimeHours = 0.001),
            game("zero", "Zero", playtimeHours = 0.0),
            game("negative", "Negative", playtimeHours = -2.0),
            game("unknown", "Unknown Playtime"),
        )

        assertEquals(
            listOf("played", "tiny"),
            games.applyLibraryFilter(LibraryFilter(playedOnly = true)).map { it.id },
        )
        assertEquals(
            listOf("negative", "played", "tiny", "unknown", "zero"),
            games.applyLibraryFilter(LibraryFilter(playedOnly = false)).map { it.id },
        )
    }

    @Test
    fun combinedGenreTagAndPlayedFiltersAreAppliedWithExistingFilters() {
        val games = listOf(
            game(
                "match",
                "Action Quest",
                source = "Steam",
                platforms = listOf("PC"),
                playtimeHours = 12.0,
                installDir = "/games/match",
                genres = listOf("Action", "RPG"),
                tags = listOf("Co-op"),
            ),
            game(
                "match-older",
                "Action Quest II",
                source = "Steam",
                platforms = listOf("PC"),
                playtimeHours = 20.0,
                installDir = "/games/older",
                genres = listOf("Action"),
                tags = listOf("Co-op", "Indie"),
            ),
            game(
                "wrong-genre",
                "Action Quest RPG",
                source = "Steam",
                platforms = listOf("PC"),
                playtimeHours = 30.0,
                installDir = "/games/wrong-genre",
                genres = listOf("RPG"),
                tags = listOf("Co-op"),
            ),
            game(
                "wrong-tag",
                "Action Quest Solo",
                source = "Steam",
                platforms = listOf("PC"),
                playtimeHours = 40.0,
                installDir = "/games/wrong-tag",
                genres = listOf("Action"),
                tags = listOf("Single-player"),
            ),
            game(
                "unplayed",
                "Action Quest Unplayed",
                source = "Steam",
                platforms = listOf("PC"),
                playtimeHours = 0.0,
                installDir = "/games/unplayed",
                genres = listOf("Action"),
                tags = listOf("Co-op"),
            ),
            game(
                "not-favorite",
                "Action Quest Extra",
                source = "Steam",
                platforms = listOf("PC"),
                playtimeHours = 50.0,
                installDir = "/games/not-favorite",
                genres = listOf("Action"),
                tags = listOf("Co-op"),
            ),
        )

        val result = games.applyLibraryFilter(
            LibraryFilter(
                query = "  ACTION ",
                sources = setOf("Steam"),
                platforms = setOf("PC"),
                genres = setOf("Action"),
                tags = setOf("Co-op"),
                installedOnly = true,
                playedOnly = true,
                favoritesOnly = true,
                sortField = SortField.PLAYTIME, sortDirection = SortDirection.DESCENDING,
            ),
            favorites = setOf("match", "match-older", "wrong-genre", "wrong-tag", "unplayed"),
        )

        assertEquals(listOf("match-older", "match"), result.map { it.id })
    }


    @Test
    fun multipleSelectedSourcesPlatformsGenresAndTagsMatchAnyValueWithinACategory() {
        val games = listOf(
            game("steam", "Steam", source = "Steam", platforms = listOf("PC"), genres = listOf("Action"), tags = listOf("Co-op")),
            game("epic", "Epic", source = "Epic", platforms = listOf("Steam Deck"), genres = listOf("RPG"), tags = listOf("Indie")),
            game("gog", "GOG", source = "GOG", platforms = listOf("Switch"), genres = listOf("Puzzle"), tags = listOf("Solo")),
        )

        assertEquals(
            listOf("epic", "steam"),
            games.applyLibraryFilter(
                LibraryFilter(
                    sources = setOf("Steam", "Epic"),
                    platforms = setOf("PC", "Steam Deck"),
                    genres = setOf("Action", "RPG"),
                    tags = setOf("Co-op", "Indie"),
                ),
            ).map { it.id },
        )
    }

    @Test
    fun multipleSelectedValuesCombineWithOtherFiltersUsingAndSemantics() {
        val games = listOf(
            game("match", "Match", source = "Epic", platforms = listOf("PC"), genres = listOf("RPG"), tags = listOf("Indie"), playtimeHours = 2.0, installDir = "/games/match"),
            game("not-installed", "Not installed", source = "Epic", platforms = listOf("PC"), genres = listOf("RPG"), tags = listOf("Indie"), playtimeHours = 2.0, installDir = " "),
            game("steam", "Steam", source = "Steam", platforms = listOf("PC"), genres = listOf("RPG"), tags = listOf("Indie"), playtimeHours = 2.0, installDir = "/games/steam"),
            game("action", "Action", source = "Epic", platforms = listOf("PC"), genres = listOf("Action"), tags = listOf("Indie"), playtimeHours = 2.0, installDir = "/games/action"),
        )

        assertEquals(
            listOf("match"),
            games.applyLibraryFilter(
                LibraryFilter(
                    sources = setOf("Epic", "GOG"),
                    genres = setOf("RPG", "Adventure"),
                    installedOnly = true,
                ),
            ).map { it.id },
        )
    }


    @Test
    fun recentlyAddedSortsNewestFirstByDirectionAndKeepsUnknownLast() {
        val games = listOf(
            game("none", "None"),
            game("old", "Old", addedAtMillis = 1_000L),
            game("new", "New", addedAtMillis = 5_000L),
        )

        assertEquals(
            listOf("new", "old", "none"),
            games.applyLibraryFilter(
                LibraryFilter(
                    sortField = SortField.RECENTLY_ADDED,
                    sortDirection = SortDirection.DESCENDING,
                ),
            ).map { it.id },
        )
        assertEquals(
            listOf("old", "new", "none"),
            games.applyLibraryFilter(
                LibraryFilter(
                    sortField = SortField.RECENTLY_ADDED,
                    sortDirection = SortDirection.ASCENDING,
                ),
            ).map { it.id },
        )
    }

    @Test
    fun releaseDateSortsByFullDateAndKeepsUnknownLast() {
        val games = listOf(
            game("unknown", "Unknown"),
            game("newer", "Newer", releaseDate = ReleaseDateDto(2024, 6, 1)),
            game("older", "Older", releaseDate = ReleaseDateDto(2020, 12, 10)),
            game("same-year-earlier", "Same Year Earlier", releaseDate = ReleaseDateDto(2024, 1, 5)),
        )

        assertEquals(
            listOf("newer", "same-year-earlier", "older", "unknown"),
            games.applyLibraryFilter(
                LibraryFilter(
                    sortField = SortField.RELEASE_DATE,
                    sortDirection = SortDirection.DESCENDING,
                ),
            ).map { it.id },
        )
        assertEquals(
            listOf("older", "same-year-earlier", "newer", "unknown"),
            games.applyLibraryFilter(
                LibraryFilter(
                    sortField = SortField.RELEASE_DATE,
                    sortDirection = SortDirection.ASCENDING,
                ),
            ).map { it.id },
        )
    }

    @Test
    fun scoreSortFieldsRespectDirectionAndKeepUnscoredLast() {
        val games = listOf(
            game("unknown", "Unknown"),
            game("high", "High", criticScore = 95, communityScore = 90, userScore = 9),
            game("low", "Low", criticScore = 70, communityScore = 60, userScore = 4),
            game("mid", "Mid", criticScore = 85, communityScore = 80, userScore = 7),
        )

        assertEquals(
            listOf("high", "mid", "low", "unknown"),
            games.applyLibraryFilter(
                LibraryFilter(sortField = SortField.CRITIC_SCORE, sortDirection = SortDirection.DESCENDING),
            ).map { it.id },
        )
        assertEquals(
            listOf("low", "mid", "high", "unknown"),
            games.applyLibraryFilter(
                LibraryFilter(sortField = SortField.COMMUNITY_SCORE, sortDirection = SortDirection.ASCENDING),
            ).map { it.id },
        )
        assertEquals(
            listOf("high", "mid", "low", "unknown"),
            games.applyLibraryFilter(
                LibraryFilter(sortField = SortField.USER_SCORE, sortDirection = SortDirection.DESCENDING),
            ).map { it.id },
        )
    }

    @Test
    fun hltbSortUsesMainStorySecondsAndKeepsUnknownLast() {
        val games = listOf(
            game("unknown", "Unknown"),
            game("zero", "Zero Time", hltbSeconds = 0L),
            game("long", "Long", hltbSeconds = 120_000L),
            game("short", "Short", hltbSeconds = 30_000L),
        )

        assertEquals(
            listOf("short", "long", "unknown", "zero"),
            games.applyLibraryFilter(
                LibraryFilter(sortField = SortField.HLTB, sortDirection = SortDirection.ASCENDING),
            ).map { it.id },
        )
        assertEquals(
            listOf("long", "short", "unknown", "zero"),
            games.applyLibraryFilter(
                LibraryFilter(sortField = SortField.HLTB, sortDirection = SortDirection.DESCENDING),
            ).map { it.id },
        )
    }

    @Test
    fun sortFieldDefaultsUseSensibleDirections() {
        assertEquals(SortDirection.ASCENDING, SortField.NAME.defaultDirection)
        assertEquals(SortDirection.ASCENDING, SortField.HLTB.defaultDirection)
        assertEquals(SortDirection.DESCENDING, SortField.PLAYTIME.defaultDirection)
        assertEquals(SortDirection.DESCENDING, SortField.RECENTLY_ADDED.defaultDirection)
        assertEquals(SortDirection.DESCENDING, SortField.RELEASE_DATE.defaultDirection)
        assertEquals(SortDirection.DESCENDING, SortField.CRITIC_SCORE.defaultDirection)
    }

    @Test
    fun activeFilterCountCountsEverySelectedFacetAndToggle() {
        val filter = LibraryFilter(
            query = "  ",
            sources = setOf("Steam", "Epic"),
            platforms = setOf("PC"),
            genres = setOf("Action", "RPG"),
            tags = setOf("Co-op"),
            installedOnly = true,
            favoritesOnly = true,
        )

        assertEquals(8, filter.activeFilterCount())
        assertEquals(true, filter.hasActiveFilters())
        assertEquals(false, LibraryFilter(sortField = SortField.NAME, sortDirection = SortDirection.ASCENDING).hasActiveFilters())
    }

    @Test
    fun availableGenresAreDistinctSortedCaseInsensitivelyAndSkipBlank() {
        val games = listOf(
            game("1", "One", genres = listOf("RPG", "action")),
            game("2", "Two", genres = listOf("action", "Strategy")),
            game("3", "Three", genres = listOf("Puzzle")),
            game("4", "Four", genres = listOf("  ", "RPG")),
            game("5", "Five", genres = null),
        )

        assertEquals(
            listOf("action", "Puzzle", "RPG", "Strategy"),
            games.availableGenres(),
        )
    }

    @Test
    fun availableTagsAreDistinctSortedCaseInsensitivelyAndSkipBlank() {
        val games = listOf(
            game("1", "One", tags = listOf("Co-op", "Indie")),
            game("2", "Two", tags = listOf("Indie", "metroidvania")),
            game("3", "Three", tags = listOf("Roguelike")),
            game("4", "Four", tags = listOf("  ", "Co-op")),
            game("5", "Five", tags = null),
        )

        assertEquals(
            listOf("Co-op", "Indie", "metroidvania", "Roguelike"),
            games.availableTags(),
        )
    }

    @Test
    fun availableGenresAndTagsAreEmptyForEmptyLibrary() {
        val games = emptyList<Game>()

        assertEquals(emptyList<String>(), games.availableGenres())
        assertEquals(emptyList<String>(), games.availableTags())
    }
}
