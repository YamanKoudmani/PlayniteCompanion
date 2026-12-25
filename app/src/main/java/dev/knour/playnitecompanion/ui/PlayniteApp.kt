package dev.knour.playnitecompanion.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.knour.playnitecompanion.ui.detail.GameDetailScreen
import dev.knour.playnitecompanion.ui.library.LibraryScreen
import dev.knour.playnitecompanion.ui.settings.SettingsScreen
import dev.knour.playnitecompanion.ui.setup.SetupScreen
import dev.knour.playnitecompanion.ui.stats.StatsScreen

private object Routes {
    const val LIBRARY = "library"
    const val GAME = "game/{gameId}"
    const val SETTINGS = "settings"
    const val STATS = "stats"
    const val SETUP = "setup"

    fun game(gameId: String): String = "game/${Uri.encode(gameId)}"
}

@Composable
fun PlayniteApp(viewModel: LibraryViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val setupState by viewModel.setupState.collectAsStateWithLifecycle()

    if (!state.settingsLoaded) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val navController = rememberNavController()
    val startDestination = remember {
        if (state.onboardingCompleted) Routes.LIBRARY else Routes.SETUP
    }

    LaunchedEffect(state.onboardingCompleted) {
        if (!state.onboardingCompleted) {
            if (navController.currentDestination?.route != Routes.SETUP) {
                navController.navigate(Routes.SETUP) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(setupState.successMessage) {
        if (setupState.successMessage != null) {
            navController.navigate(Routes.LIBRARY) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
            viewModel.consumeSetupSuccess()
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                state = state,
                coverUrlFor = viewModel::coverUrlFor,
                onRefresh = viewModel::refresh,
                onOpenStats = { navController.navigate(Routes.STATS) { launchSingleTop = true } },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                onOpenGame = { gameId ->
                    navController.navigate(Routes.game(gameId)) { launchSingleTop = true }
                },
                onQueryChange = viewModel::setQuery,
                onSourceChange = viewModel::setSource,
                onPlatformChange = viewModel::setPlatform,
                onGenreChange = viewModel::setGenre,
                onTagChange = viewModel::setTag,
                onInstalledOnlyChange = viewModel::setInstalledOnly,
                onPlayedOnlyChange = viewModel::setPlayedOnly,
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
                onWakePc = viewModel::wakePc,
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
                LaunchedEffect(game.id) { viewModel.loadGameDetail(game.id) }
                GameDetailScreen(
                    game = game,
                    coverUrl = viewModel.coverUrlFor(game.id),
                    isFavorite = game.id in state.favorites,
                    detailState = state.gameDetail,
                    actionState = state.actionState,
                    onBack = {
                        viewModel.clearGameDetail()
                        navController.popBackStack()
                    },
                    onToggleFavorite = { viewModel.toggleFavorite(game.id) },
                    onRetryDetail = { viewModel.loadGameDetail(game.id) },
                    onLaunch = { viewModel.launchGame(game.id) },
                    onInstall = { viewModel.installGame(game.id) },
                    onDismissAction = viewModel::dismissAction,
                )
            }
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                serverUrl = state.serverUrl,
                serverName = state.serverName,
                authToken = state.authToken,
                pcMacAddress = state.pcMacAddress,
                connectionCheck = state.connectionCheck,
                onBack = { navController.popBackStack() },
                onTestConnection = viewModel::testConnection,
                onOpenSetup = {
                    viewModel.prepareSetup()
                    navController.navigate(Routes.SETUP) { launchSingleTop = true }
                },
                onDisconnect = viewModel::disconnect,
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

        composable(Routes.SETUP) {
            SetupScreen(
                state = setupState,
                canGoBack = navController.previousBackStackEntry != null,
                onBack = { navController.popBackStack() },
                onServerUrlChange = viewModel::onSetupServerUrlChange,
                onPairingCodeChange = viewModel::onSetupPairingCodeChange,
                onDeviceNameChange = viewModel::onSetupDeviceNameChange,
                onDiscover = viewModel::discoverServers,
                onSelectServer = viewModel::onSetupSelectServer,
                onPair = viewModel::pairAndConnect,
            )
        }
    }
}