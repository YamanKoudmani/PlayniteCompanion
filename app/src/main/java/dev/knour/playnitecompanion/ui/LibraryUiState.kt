package dev.knour.playnitecompanion.ui

import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.model.GameDetail
import dev.knour.playnitecompanion.domain.LibraryFilter
import dev.knour.playnitecompanion.domain.LibraryStats

/** Result of the "Test connection" action on the settings screen. */
sealed interface ConnectionCheck {
    data object Idle : ConnectionCheck
    data object Testing : ConnectionCheck
    data class Success(val serverName: String, val version: String? = null) : ConnectionCheck
    data class Failure(val message: String) : ConnectionCheck
}

/** Loading state for the rich game detail endpoint. */
sealed interface GameDetailUiState {
    data object Idle : GameDetailUiState
    data object Loading : GameDetailUiState
    data class Success(val detail: GameDetail) : GameDetailUiState
    data class Error(val message: String) : GameDetailUiState
}

/** Result of a remote action such as launch, install, or Wake-on-LAN. */
sealed interface GameActionState {
    data object Idle : GameActionState
    data class InProgress(val message: String) : GameActionState
    data class Success(val message: String) : GameActionState
    data class Error(val message: String) : GameActionState
}

/** Single immutable snapshot rendered by the library and supporting screens. */
data class LibraryUiState(
    val settingsLoaded: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val serverUrl: String = "",
    val serverName: String = "",
    val authToken: String = "",
    val pcMacAddress: String = "",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isWakingPc: Boolean = false,
    val games: List<Game> = emptyList(),
    val filteredGames: List<Game> = emptyList(),
    val filter: LibraryFilter = LibraryFilter(),
    val favorites: Set<String> = emptySet(),
    val gridView: Boolean = true,
    val availableSources: List<String> = emptyList(),
    val availablePlatforms: List<String> = emptyList(),
    val availableGenres: List<String> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val stats: LibraryStats = LibraryStats.EMPTY,
    val isUsingCache: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    val errorMessage: String? = null,
    val connectionCheck: ConnectionCheck = ConnectionCheck.Idle,
    val gameDetail: GameDetailUiState = GameDetailUiState.Idle,
    val actionState: GameActionState = GameActionState.Idle,
) {
    val canWakePc: Boolean
        get() = pcMacAddress.isNotBlank()
}