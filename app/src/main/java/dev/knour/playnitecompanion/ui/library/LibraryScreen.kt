package dev.knour.playnitecompanion.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.knour.playnitecompanion.R
import dev.knour.playnitecompanion.domain.SortDirection
import dev.knour.playnitecompanion.domain.SortField
import dev.knour.playnitecompanion.ui.LibraryUiState
import dev.knour.playnitecompanion.ui.components.BrandLogo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    coverUrlFor: (String) -> String?,
    onRefresh: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGame: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onSourceToggle: (String) -> Unit,
    onGenreToggle: (String) -> Unit,
    onTagToggle: (String) -> Unit,
    onInstalledOnlyChange: (Boolean) -> Unit,
    onPlayedOnlyChange: (Boolean) -> Unit,
    onUnplayedOnlyChange: (Boolean) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onSortFieldChange: (SortField) -> Unit,
    onSortDirectionChange: (SortDirection) -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onClearFilters: () -> Unit,
    onDismissError: () -> Unit,
    onRandomPick: () -> Unit,
    onWakePc: () -> Unit,
) {
    var showFilterMenu by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.library_title)) },
                navigationIcon = {
                    BrandLogo(
                        modifier = Modifier
                            .padding(start = 12.dp, end = 4.dp)
                            .size(34.dp),
                    )
                },
                actions = {
                    IconButton(
                        onClick = onRandomPick,
                        enabled = state.filteredGames.isNotEmpty(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.cd_random_game),
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_library),
                        )
                    }
                    IconButton(onClick = onOpenStats) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(R.string.cd_library_statistics),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                LibrarySearchField(
                    query = state.filter.query,
                    onQueryChange = onQueryChange,
                )
                LibraryFilterToolbar(
                    filter = state.filter,
                    gridView = state.gridView,
                    onOpenFilters = { showFilterMenu = true },
                    onOpenSort = { showSortMenu = true },
                    onToggleViewMode = onToggleViewMode,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    when {
                        state.isLoading && state.games.isEmpty() -> {
                            LibraryLoadingState()
                        }

                        state.games.isEmpty() && state.errorMessage != null -> {
                            LibraryErrorState(
                                message = state.errorMessage,
                                onRetry = onRefresh,
                                canWakePc = state.canWakePc,
                                isWakingPc = state.isWakingPc,
                                onWakePc = onWakePc,
                            )
                        }

                        state.games.isEmpty() -> {
                            LibraryEmptyState(onRefresh = onRefresh)
                        }

                        else -> {
                            LibraryContent(
                                state = state,
                                coverUrlFor = coverUrlFor,
                                onOpenGame = onOpenGame,
                                onToggleFavorite = onToggleFavorite,
                                onRefresh = onRefresh,
                                onDismissError = onDismissError,
                                onClearFilters = onClearFilters,
                                canWakePc = state.canWakePc,
                                isWakingPc = state.isWakingPc,
                                onWakePc = onWakePc,
                            )
                        }
                    }
                }
            }
        }
    }
    if (showFilterMenu) {
        LibraryFilterSheet(
            filter = state.filter,
            availableSources = state.availableSources,
            availableGenres = state.availableGenres,
            availableTags = state.availableTags,
            resultCount = state.filteredGames.size,
            onDismiss = { showFilterMenu = false },
            onSourceToggle = onSourceToggle,
            onGenreToggle = onGenreToggle,
            onTagToggle = onTagToggle,
            onInstalledOnlyChange = onInstalledOnlyChange,
            onPlayedOnlyChange = onPlayedOnlyChange,
            onUnplayedOnlyChange = onUnplayedOnlyChange,
            onFavoritesOnlyChange = onFavoritesOnlyChange,
            onClearFilters = onClearFilters,
        )
    }
    if (showSortMenu) {
        LibrarySortSheet(
            filter = state.filter,
            resultCount = state.filteredGames.size,
            onDismiss = { showSortMenu = false },
            onSortFieldChange = onSortFieldChange,
            onSortDirectionChange = onSortDirectionChange,
        )
    }
}

@Composable
private fun LibraryContent(
    state: LibraryUiState,
    coverUrlFor: (String) -> String?,
    onOpenGame: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit,
    onClearFilters: () -> Unit,
    canWakePc: Boolean,
    isWakingPc: Boolean,
    onWakePc: () -> Unit,
) {
    val filteredGames = state.filteredGames
    val favorites = state.favorites
    val errorMessage = state.errorMessage

    if (state.gridView) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 120.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LibraryStatsHeader(stats = state.stats)
            }
            if (state.isUsingCache) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OfflineLibraryBanner(lastUpdatedMillis = state.lastUpdatedMillis)
                }
            }
            if (errorMessage != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LibraryErrorBanner(
                        message = errorMessage,
                        onRetry = onRefresh,
                        onDismiss = onDismissError,
                        canWakePc = canWakePc,
                        isWakingPc = isWakingPc,
                        onWakePc = onWakePc,
                    )
                }
            }
            if (filteredGames.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    NoMatchingGames(onClearFilters = onClearFilters)
                }
            } else {
                gridItems(
                    items = filteredGames,
                    key = { it.id },
                ) { game ->
                    GameGridCard(
                        game = game,
                        coverUrl = coverUrlFor(game.id),
                        isFavorite = game.id in favorites,
                        onClick = { onOpenGame(game.id) },
                        onToggleFavorite = { onToggleFavorite(game.id) },
                    )
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                LibraryStatsHeader(stats = state.stats)
            }
            if (state.isUsingCache) {
                item {
                    OfflineLibraryBanner(lastUpdatedMillis = state.lastUpdatedMillis)
                }
            }
            if (errorMessage != null) {
                item {
                    LibraryErrorBanner(
                        message = errorMessage,
                        onRetry = onRefresh,
                        onDismiss = onDismissError,
                        canWakePc = canWakePc,
                        isWakingPc = isWakingPc,
                        onWakePc = onWakePc,
                    )
                }
            }
            if (filteredGames.isEmpty()) {
                item {
                    NoMatchingGames(onClearFilters = onClearFilters)
                }
            } else {
                listItems(
                    items = filteredGames,
                    key = { it.id },
                ) { game ->
                    GameListRow(
                        game = game,
                        coverUrl = coverUrlFor(game.id),
                        isFavorite = game.id in favorites,
                        onClick = { onOpenGame(game.id) },
                        onToggleFavorite = { onToggleFavorite(game.id) },
                    )
                }
            }
        }
    }
}
