package com.example.playnitecompanion.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.playnitecompanion.ui.detail.GameDetailScreen
import com.example.playnitecompanion.ui.library.LibraryScreen
import com.example.playnitecompanion.ui.settings.SettingsScreen
import com.example.playnitecompanion.ui.stats.StatsScreen

private object Routes {
    const val LIBRARY = "library"
    const val GAME = "game/{gameId}"
    const val SETTINGS = "settings"
    const val STATS = "stats"

    fun game(gameId: String): String = "game/${Uri.encode(gameId)}"
}

@Composable
fun PlayniteApp(viewModel: LibraryViewModel) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    NavHost(navController = navController, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                state = state,
                coverUrlFor = viewModel::coverUrlFor,
                onRefresh = viewModel::refresh,
                onOpenStats = {
                    navController.navigate(Routes.STATS) { launchSingleTop = true }
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                },
                onOpenGame = { gameId ->
                    navController.navigate(Routes.game(gameId)) { launchSingleTop = true }
                },
                onQueryChange = viewModel::setQuery,
                onSourceChange = viewModel::setSource,
                onPlatformChange = viewModel::setPlatform,
                onInstalledOnlyChange = viewModel::setInstalledOnly,
                onFavoritesOnlyChange = viewModel::setFavoritesOnly,
                onSortChange = viewModel::setSort,
                onToggleViewMode = viewModel::toggleViewMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onClearFilters = viewModel::clearFilters,
                onDismissError = viewModel::dismissError,
                onRandomPick = {
                    viewModel.randomGame()?.let { game ->
                        navController.navigate(Routes.game(game.id)) { launchSingleTop = true }
                    }
                },
            )
        }

        composable(
            route = Routes.GAME,
            arguments = listOf(navArgument("gameId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val gameId = backStackEntry.arguments?.getString("gameId")
            val game = state.games.firstOrNull { it.id == gameId }
            if (game == null) {
                LaunchedEffect(gameId) { navController.popBackStack() }
            } else {
                GameDetailScreen(
                    game = game,
                    coverUrl = viewModel.coverUrlFor(game.id),
                    isFavorite = game.id in state.favorites,
                    onBack = { navController.popBackStack() },
                    onToggleFavorite = { viewModel.toggleFavorite(game.id) },
                )
            }
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                serverUrl = state.serverUrl,
                connectionCheck = state.connectionCheck,
                onBack = { navController.popBackStack() },
                onSaveServerUrl = viewModel::saveServerUrl,
                onTestConnection = viewModel::testConnection,
                onResetServerUrl = viewModel::resetServerUrl,
            )
        }

        composable(Routes.STATS) {
            StatsScreen(
                stats = state.stats,
                onBack = { navController.popBackStack() },
                onOpenGame = { gameId ->
                    navController.navigate(Routes.game(gameId)) { launchSingleTop = true }
                },
            )
        }
    }
}
