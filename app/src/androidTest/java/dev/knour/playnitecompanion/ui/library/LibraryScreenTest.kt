package dev.knour.playnitecompanion.ui.library

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.Platform
import dev.knour.playnitecompanion.data.model.Source
import dev.knour.playnitecompanion.domain.SortDirection
import dev.knour.playnitecompanion.domain.SortField
import dev.knour.playnitecompanion.domain.libraryStats
import dev.knour.playnitecompanion.ui.LibraryUiState
import dev.knour.playnitecompanion.ui.theme.PlayniteCompanionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleGame(): Game = Game(
        id = "hades",
        name = "Hades",
        source = Source(name = "Steam"),
        platforms = listOf(Platform(name = "PC (Windows)")),
        playtimeSeconds = 7200.0,
        installDir = "C:\\Games\\Hades",
    )

    private fun libraryState(
        isLoading: Boolean = false,
        games: List<Game> = emptyList(),
        filteredGames: List<Game> = games,
        errorMessage: String? = null,
        gridView: Boolean = false,
        favorites: Set<String> = emptySet(),
        pcMacAddress: String = "",
    ): LibraryUiState = LibraryUiState(
        isLoading = isLoading,
        pcMacAddress = pcMacAddress,
        games = games,
        filteredGames = filteredGames,
        stats = games.libraryStats(),
        gridView = gridView,
        favorites = favorites,
        errorMessage = errorMessage,
    )

    private fun setLibraryContent(
        state: LibraryUiState,
        onRefresh: () -> Unit = {},
        onOpenStats: () -> Unit = {},
        onOpenSettings: () -> Unit = {},
        onOpenGame: (String) -> Unit = { _ -> },
        onQueryChange: (String) -> Unit = { _ -> },
        onSourceToggle: (String) -> Unit = { _ -> },
        onGenreToggle: (String) -> Unit = { _ -> },
        onTagToggle: (String) -> Unit = { _ -> },
        onInstalledOnlyChange: (Boolean) -> Unit = { _ -> },
        onPlayedOnlyChange: (Boolean) -> Unit = { _ -> },
    onUnplayedOnlyChange: (Boolean) -> Unit = { _ -> },
        onFavoritesOnlyChange: (Boolean) -> Unit = { _ -> },
        onSortFieldChange: (SortField) -> Unit = { _ -> },
        onSortDirectionChange: (SortDirection) -> Unit = { _ -> },
        onToggleViewMode: () -> Unit = {},
        onToggleFavorite: (String) -> Unit = { _ -> },
        onClearFilters: () -> Unit = {},
        onDismissError: () -> Unit = {},
        onRandomPick: () -> Unit = {},
        onWakePc: () -> Unit = {},
    ) {
        composeRule.setContent {
            PlayniteCompanionTheme {
                LibraryScreen(
                    state = state,
                    coverUrlFor = { null },
                    onRefresh = onRefresh,
                    onOpenStats = onOpenStats,
                    onOpenSettings = onOpenSettings,
                    onOpenGame = onOpenGame,
                    onQueryChange = onQueryChange,
                    onSourceToggle = onSourceToggle,
                    onGenreToggle = onGenreToggle,
                    onTagToggle = onTagToggle,
                    onInstalledOnlyChange = onInstalledOnlyChange,
                    onPlayedOnlyChange = onPlayedOnlyChange,
        onUnplayedOnlyChange = onUnplayedOnlyChange,
                    onFavoritesOnlyChange = onFavoritesOnlyChange,
                    onSortFieldChange = onSortFieldChange,
                    onSortDirectionChange = onSortDirectionChange,
                    onToggleViewMode = onToggleViewMode,
                    onToggleFavorite = onToggleFavorite,
                    onClearFilters = onClearFilters,
                    onDismissError = onDismissError,
                    onRandomPick = onRandomPick,
                    onWakePc = onWakePc,
                )
            }
        }
    }

    @Test
    fun loadingStateShowsSpinnerText() {
        setLibraryContent(libraryState(isLoading = true))

        composeRule.onNodeWithText("Loading your library...").assertIsDisplayed()
    }

    @Test
    fun errorStateShowsMessageAndRetry() {
        var refreshCount = 0
        setLibraryContent(
            state = libraryState(
                isLoading = false,
                errorMessage = "Could not reach the server.",
            ),
            onRefresh = { refreshCount++ },
        )

        composeRule.onNodeWithText("Could not reach the server.").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(1, refreshCount)
    }

    @Test
    fun errorStateWithMacAddress_wakePcCallsCallback() {
        var wakeCount = 0
        setLibraryContent(
            state = libraryState(
                isLoading = false,
                pcMacAddress = "AA:BB:CC:DD:EE:FF",
                errorMessage = "Could not reach the server.",
            ),
            onWakePc = { wakeCount++ },
        )

        composeRule.onNodeWithText("Wake PC").assertIsDisplayed().performClick()
        assertEquals(1, wakeCount)
    }

    @Test
    fun emptyStateShowsRefreshAction() {
        var refreshCount = 0
        setLibraryContent(
            state = libraryState(isLoading = false),
            onRefresh = { refreshCount++ },
        )

        composeRule.onNodeWithText("No games in your library yet.").assertIsDisplayed()
        composeRule.onNodeWithText("Refresh").performClick()
        assertEquals(1, refreshCount)
    }

    @Test
    fun filterMenu_playedChip_callsOnPlayedOnlyChange() {
        var playedOnlyCalled: Boolean? = null
        setLibraryContent(
            state = libraryState(isLoading = false),
            onPlayedOnlyChange = { playedOnlyCalled = it },
        )

        composeRule.onNodeWithText("Filters").performClick()
        composeRule.onNodeWithText("Filter library").assertIsDisplayed()
        composeRule.onNodeWithText("Played").performScrollTo().performClick()
        assertEquals(true, playedOnlyCalled)
    }

    @Test
    fun filterMenu_allowsSelectingMultipleSources() {
        val game = sampleGame()
        val toggledSources = mutableListOf<String>()
        setLibraryContent(
            state = libraryState(
                isLoading = false,
                games = listOf(game),
                filteredGames = listOf(game),
            ).copy(
                availableSources = listOf("Steam", "Epic"),
                availableGenres = listOf("Action", "RPG"),
            ),
            onSourceToggle = { toggledSources.add(it) },
        )

        composeRule.onNodeWithText("Filters").performClick()
        composeRule.onNodeWithText("Filter library").assertIsDisplayed()
        composeRule.onAllNodesWithText("Steam").onFirst().performScrollTo().performClick()
        composeRule.onNodeWithText("Epic").performScrollTo().performClick()
        assertEquals(listOf("Steam", "Epic"), toggledSources)
    }

    @Test
    fun sortMenu_allowsSelectingFieldAndDirection() {
        val game = sampleGame()
        var selectedField: SortField? = null
        var selectedDirection: SortDirection? = null
        setLibraryContent(
            state = libraryState(
                isLoading = false,
                games = listOf(game),
                filteredGames = listOf(game),
            ),
            onSortFieldChange = { selectedField = it },
            onSortDirectionChange = { selectedDirection = it },
        )

        composeRule.onNodeWithText("Sort").performClick()
        composeRule.onNodeWithText("Sort library").assertIsDisplayed()
        composeRule.onNodeWithText("HowLongToBeat").performScrollTo().performClick()
        composeRule.onNodeWithText("Descending").performScrollTo().performClick()
        assertEquals(SortField.HLTB, selectedField)
        assertEquals(SortDirection.DESCENDING, selectedDirection)
    }

    @Test
    fun contentStateShowsGameAndSearchCallsBack() {
        val game = sampleGame()
        var capturedQuery: String? = null
        var viewModeToggled = false
        var statsOpened = false
        setLibraryContent(
            state = libraryState(
                games = listOf(game),
                filteredGames = listOf(game),
                gridView = false,
            ),
            onOpenStats = { statsOpened = true },
            onQueryChange = { capturedQuery = it },
            onToggleViewMode = { viewModeToggled = true },
        )

        composeRule.onNodeWithText("Hades").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("Zelda")
        assertEquals("Zelda", capturedQuery)
        composeRule.onNodeWithText("Grid").performClick()
        assertTrue(viewModeToggled)
        composeRule.onNodeWithContentDescription("Library statistics").performClick()
        assertTrue(statsOpened)
    }

    @Test
    fun filteredEmptyStateOffersClearFilters() {
        val game = sampleGame()
        var clearFiltersCount = 0
        setLibraryContent(
            state = libraryState(
                games = listOf(game),
                filteredGames = emptyList(),
                gridView = false,
            ),
            onClearFilters = { clearFiltersCount++ },
        )

        composeRule.onNodeWithText("No games match your filters.").assertIsDisplayed()
        composeRule.onNodeWithText("Clear filters").performClick()
        assertEquals(1, clearFiltersCount)
    }

    @Test
    fun errorBannerWithGamesOffersRetryAndDismiss() {
        val game = sampleGame()
        var refreshCount = 0
        var dismissCount = 0
        setLibraryContent(
            state = libraryState(
                games = listOf(game),
                filteredGames = listOf(game),
                errorMessage = "Connection timed out.",
                gridView = false,
            ),
            onRefresh = { refreshCount++ },
            onDismissError = { dismissCount++ },
        )

        composeRule.onNodeWithText("Connection timed out.").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(1, refreshCount)
        composeRule.onNodeWithText("Dismiss").performClick()
        assertEquals(1, dismissCount)
    }

    @Test
    fun favoriteAndNavigationCallbacks() {
        val game = sampleGame()
        var toggledFavorite: String? = null
        var openedGame: String? = null
        setLibraryContent(
            state = libraryState(
                games = listOf(game),
                filteredGames = listOf(game),
                gridView = false,
            ),
            onOpenGame = { openedGame = it },
            onToggleFavorite = { toggledFavorite = it },
        )

        composeRule.onNodeWithContentDescription("Add Hades to favorites").performClick()
        assertEquals("hades", toggledFavorite)
        composeRule.onNodeWithText("Hades").assertHasClickAction().performClick()
        assertEquals("hades", openedGame)
    }
}
