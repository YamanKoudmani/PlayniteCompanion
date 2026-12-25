package com.example.playnitecompanion.ui

import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.domain.LibraryFilter
import com.example.playnitecompanion.domain.LibraryStats

/** Result of the "Test connection" action on the settings screen. */
sealed interface ConnectionCheck {
    data object Idle : ConnectionCheck
    data object Testing : ConnectionCheck
    data class Success(val gameCount: Int) : ConnectionCheck
    data class Failure(val message: String) : ConnectionCheck
}

/** Single immutable snapshot rendered by the app's screens. */
data class LibraryUiState(
    val serverUrl: String = "",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val games: List<Game> = emptyList(),
    val filteredGames: List<Game> = emptyList(),
    val filter: LibraryFilter = LibraryFilter(),
    val favorites: Set<String> = emptySet(),
    val gridView: Boolean = true,
    val availableSources: List<String> = emptyList(),
    val availablePlatforms: List<String> = emptyList(),
    val stats: LibraryStats = LibraryStats.EMPTY,
    val isUsingCache: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    val errorMessage: String? = null,
    val connectionCheck: ConnectionCheck = ConnectionCheck.Idle,
)
