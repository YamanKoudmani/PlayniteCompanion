package com.example.playnitecompanion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.playnitecompanion.AppContainer
import com.example.playnitecompanion.data.FetchResult
import com.example.playnitecompanion.data.GameRepository
import com.example.playnitecompanion.data.ServerUrl
import com.example.playnitecompanion.data.model.Game
import com.example.playnitecompanion.data.settings.FavoritesRepository
import com.example.playnitecompanion.data.settings.SettingsRepository
import com.example.playnitecompanion.domain.LibraryFilter
import com.example.playnitecompanion.domain.SortOrder
import com.example.playnitecompanion.domain.applyLibraryFilter
import com.example.playnitecompanion.domain.availablePlatforms
import com.example.playnitecompanion.domain.availableSources
import com.example.playnitecompanion.domain.libraryStats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Owns the library screen state. Settings and favorites are observed as flows, the game list is
 * fetched remotely with the on-disk cache acting as the offline fallback.
 */
class LibraryViewModel(
    private val gameRepository: GameRepository,
    private val settingsRepository: SettingsRepository,
    private val favoritesRepository: FavoritesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var testJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val urlChanged = settings.serverUrl != _uiState.value.serverUrl
                updateState { current ->
                    recompute(current.copy(serverUrl = settings.serverUrl, gridView = settings.gridView))
                }
                if (urlChanged) {
                    loadForUrl(settings.serverUrl)
                }
            }
        }
        viewModelScope.launch {
            favoritesRepository.favorites.collect { favorites ->
                updateState { current -> recompute(current.copy(favorites = favorites)) }
            }
        }
    }

    /** Shows the cached library straight away when available, then fetches fresh data. */
    private fun loadForUrl(url: String) {
        loadJob?.cancel()
        val cached = gameRepository.cachedLibrary(url)
        val cachedGames = cached?.games.orEmpty()
        val hasCache = cachedGames.isNotEmpty()
        updateState { current ->
            recompute(
                current.copy(
                    serverUrl = url,
                    games = cachedGames,
                    isLoading = !hasCache,
                    isRefreshing = hasCache,
                    isUsingCache = hasCache,
                    lastUpdatedMillis = if (hasCache) cached?.savedAtMillis else null,
                    errorMessage = null,
                    connectionCheck = ConnectionCheck.Idle,
                )
            )
        }
        loadJob = viewModelScope.launch { fetchGames(url) }
    }

    private suspend fun fetchGames(url: String) {
        val result = try {
            gameRepository.fetchGames(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FetchResult.Failure(
                message = e.message ?: "Could not reach the server.",
                cached = gameRepository.cachedLibrary(url),
            )
        }
        // A settings change may have started a newer load while this one was in flight.
        if (_uiState.value.serverUrl != url) return

        when (result) {
            is FetchResult.Success -> updateState { current ->
                recompute(
                    current.copy(
                        games = result.games,
                        isLoading = false,
                        isRefreshing = false,
                        isUsingCache = false,
                        lastUpdatedMillis = result.savedAtMillis,
                        errorMessage = null,
                    )
                )
            }

            is FetchResult.Failure -> updateState { current ->
                val fallback = result.cached
                val hasCurrentGames = current.games.isNotEmpty()
                val displayGames = if (hasCurrentGames) current.games else fallback?.games.orEmpty()
                val usingCache = if (hasCurrentGames) {
                    current.isUsingCache
                } else {
                    fallback != null && fallback.games.isNotEmpty()
                }
                recompute(
                    current.copy(
                        games = displayGames,
                        isLoading = false,
                        isRefreshing = false,
                        isUsingCache = usingCache,
                        lastUpdatedMillis = current.lastUpdatedMillis ?: fallback?.savedAtMillis,
                        errorMessage = result.message,
                    )
                )
            }
        }
    }

    fun refresh() {
        val url = _uiState.value.serverUrl.ifBlank { ServerUrl.DEFAULT }
        loadJob?.cancel()
        updateState { current ->
            current.copy(
                isLoading = current.games.isEmpty(),
                isRefreshing = current.games.isNotEmpty(),
                errorMessage = null,
            )
        }
        loadJob = viewModelScope.launch { fetchGames(url) }
    }

    fun dismissError() = updateState { it.copy(errorMessage = null) }

    fun setQuery(query: String) = updateFilter { it.copy(query = query) }

    fun setSource(source: String?) = updateFilter { it.copy(source = source) }

    fun setPlatform(platform: String?) = updateFilter { it.copy(platform = platform) }

    fun setInstalledOnly(enabled: Boolean) = updateFilter { it.copy(installedOnly = enabled) }

    fun setFavoritesOnly(enabled: Boolean) = updateFilter { it.copy(favoritesOnly = enabled) }

    fun setSort(sort: SortOrder) = updateFilter { it.copy(sort = sort) }

    fun clearFilters() = updateFilter { LibraryFilter(sort = it.sort) }

    private fun updateFilter(transform: (LibraryFilter) -> LibraryFilter) {
        updateState { current -> recompute(current.copy(filter = transform(current.filter))) }
    }

    fun toggleFavorite(gameId: String) {
        viewModelScope.launch { favoritesRepository.toggleFavorite(gameId) }
    }

    fun toggleViewMode() {
        val newValue = !_uiState.value.gridView
        updateState { it.copy(gridView = newValue) }
        viewModelScope.launch { settingsRepository.setGridView(newValue) }
    }

    fun saveServerUrl(raw: String) {
        viewModelScope.launch {
            val saved = settingsRepository.setServerUrl(raw)
            if (!saved) {
                updateState {
                    it.copy(
                        connectionCheck = ConnectionCheck.Failure(
                            "Invalid server address. Use a format like http://192.168.1.222:9999."
                        )
                    )
                }
            }
        }
    }

    fun resetServerUrl() {
        viewModelScope.launch {
            settingsRepository.resetServerUrl()
            updateState { it.copy(connectionCheck = ConnectionCheck.Idle) }
        }
    }

    fun testConnection(raw: String) {
        val normalized = ServerUrl.normalize(raw)
        if (normalized == null) {
            updateState {
                it.copy(
                    connectionCheck = ConnectionCheck.Failure(
                        "Invalid server address. Use a format like http://192.168.1.222:9999."
                    )
                )
            }
            return
        }
        testJob?.cancel()
        updateState { it.copy(connectionCheck = ConnectionCheck.Testing) }
        testJob = viewModelScope.launch {
            val result = gameRepository.testConnection(normalized)
            result.fold(
                onSuccess = { count ->
                    updateState { it.copy(connectionCheck = ConnectionCheck.Success(count)) }
                },
                onFailure = { error ->
                    updateState {
                        it.copy(
                            connectionCheck = ConnectionCheck.Failure(
                                error.message ?: "Could not connect to the server."
                            )
                        )
                    }
                },
            )
        }
    }

    fun coverUrlFor(gameId: String): String? {
        val url = _uiState.value.serverUrl
        if (url.isBlank()) return null
        return gameRepository.coverUrl(url, gameId).ifBlank { null }
    }

    fun randomGame(): Game? = _uiState.value.filteredGames.randomOrNull()

    private fun recompute(state: LibraryUiState): LibraryUiState {
        val games = state.games
        return state.copy(
            filteredGames = games.applyLibraryFilter(state.filter, state.favorites),
            availableSources = games.availableSources(),
            availablePlatforms = games.availablePlatforms(),
            stats = games.libraryStats(topGamesLimit = 10),
        )
    }

    private inline fun updateState(transform: (LibraryUiState) -> LibraryUiState) {
        _uiState.update(transform)
    }

    override fun onCleared() {
        loadJob?.cancel()
        testJob?.cancel()
        gameRepository.close()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
                        return LibraryViewModel(
                            gameRepository = container.gameRepository,
                            settingsRepository = container.settingsRepository,
                            favoritesRepository = container.favoritesRepository,
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
