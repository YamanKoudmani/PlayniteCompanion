package dev.knour.playnitecompanion.ui

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.knour.playnitecompanion.AppContainer
import dev.knour.playnitecompanion.data.FetchResult
import dev.knour.playnitecompanion.data.GameRepository
import dev.knour.playnitecompanion.data.ServerUrl
import dev.knour.playnitecompanion.data.discovery.ServerDiscovery
import dev.knour.playnitecompanion.data.model.ActionResponse
import dev.knour.playnitecompanion.data.model.DiscoveredServer
import dev.knour.playnitecompanion.data.model.Game
import dev.knour.playnitecompanion.data.remote.PlayniteApiException
import dev.knour.playnitecompanion.data.remote.toUserMessage
import dev.knour.playnitecompanion.data.settings.FavoritesRepository
import dev.knour.playnitecompanion.data.settings.SettingsRepository
import dev.knour.playnitecompanion.data.wol.WakeOnLan
import dev.knour.playnitecompanion.domain.LibraryFilter
import dev.knour.playnitecompanion.domain.SortDirection
import dev.knour.playnitecompanion.domain.SortField
import dev.knour.playnitecompanion.domain.applyLibraryFilter
import dev.knour.playnitecompanion.domain.availableGenres
import dev.knour.playnitecompanion.domain.availablePlatforms
import dev.knour.playnitecompanion.domain.availableSources
import dev.knour.playnitecompanion.domain.availableTags
import dev.knour.playnitecompanion.domain.libraryStats
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Owns the library, setup, detail, settings, and remote action state. */
class LibraryViewModel(
    private val gameRepository: GameRepository,
    private val settingsRepository: SettingsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val serverDiscovery: ServerDiscovery,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _setupState = MutableStateFlow(
        SetupUiState()
    )
    val setupState: StateFlow<SetupUiState> = _setupState.asStateFlow()

    private var loadJob: Job? = null
    private var retryJob: Job? = null
    private var testJob: Job? = null
    private var detailJob: Job? = null
    private var actionJob: Job? = null
    private var wakeJob: Job? = null
    private var discoveryJob: Job? = null
    private var pairJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val previous = _uiState.value
                val firstLoad = !previous.settingsLoaded
                val connectionChanged = settings.serverUrl != previous.serverUrl ||
                    settings.authToken != previous.authToken
                updateState { current ->
                    current.copy(
                        settingsLoaded = true,
                        onboardingCompleted = settings.onboardingCompleted,
                        serverUrl = settings.serverUrl,
                        serverName = settings.serverName,
                        authToken = settings.authToken,
                        pcMacAddress = settings.pcMacAddress,
                        gridView = settings.gridView,
                    )
                }
                if (!settings.onboardingCompleted) {
                    loadJob?.cancel()
                    retryJob?.cancel()
                    detailJob?.cancel()
                    actionJob?.cancel()
                    updateState { current ->
                        current.copy(
                            isLoading = false,
                            isRefreshing = false,
                            games = emptyList(),
                            filteredGames = emptyList(),
                            stats = dev.knour.playnitecompanion.domain.LibraryStats.EMPTY,
                            isUsingCache = false,
                            lastUpdatedMillis = null,
                            errorMessage = null,
                            gameDetail = GameDetailUiState.Idle,
                            actionState = GameActionState.Idle,
                        )
                    }
                    _setupState.update { s ->
                        if (s.isPairing) s else s.copy(
                            serverUrl = settings.serverUrl,
                            pairingCode = "",
                            errorMessage = null,
                            successMessage = null,
                            discoveredServers = emptyList(),
                            discoveredOnce = false,
                            isDiscovering = false,
                        )
                    }
                } else if (firstLoad || connectionChanged) {
                    loadForUrl(settings.serverUrl, settings.authToken)
                } else {
                    updateState { current -> recompute(current) }
                }
            }
        }
        viewModelScope.launch {
            favoritesRepository.favorites.collect { favorites ->
                updateState { current -> recompute(current.copy(favorites = favorites)) }
            }
        }
    }

    /** Shows the cached library for this server straight away, then fetches fresh data. */
    private fun loadForUrl(url: String, token: String) {
        loadJob?.cancel()
        retryJob?.cancel()
        detailJob?.cancel()
        actionJob?.cancel()
        val cached = gameRepository.cachedLibrary(url)
        val cachedGames = cached?.games.orEmpty()
        val hasCache = cachedGames.isNotEmpty()
        updateState { current ->
            recompute(
                current.copy(
                    games = cachedGames,
                    isLoading = !hasCache,
                    isRefreshing = hasCache,
                    isUsingCache = hasCache,
                    lastUpdatedMillis = if (hasCache) cached?.savedAtMillis else null,
                    errorMessage = null,
                    gameDetail = GameDetailUiState.Idle,
                    actionState = GameActionState.Idle,
                )
            )
        }
        loadJob = viewModelScope.launch { fetchGames(url, token, showError = true) }
    }

    private suspend fun fetchGames(url: String, token: String, showError: Boolean) {
        val result = try {
            gameRepository.fetchGames(url, token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FetchResult.Failure(
                message = e.toUserMessage(),
                cached = gameRepository.cachedLibrary(url),
            )
        }
        if (_uiState.value.serverUrl != url || _uiState.value.authToken != token) return

        when (result) {
            is FetchResult.Success -> {
                retryJob?.cancel()
                updateState { current ->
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
            }

            is FetchResult.Failure -> {
                updateState { current ->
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
                if (showError && !result.unauthorized) {
                    scheduleRetry(url, token)
                }
            }
        }
    }

    /** Silent retry with exponential backoff while the screen stays on an error state. */
    private fun scheduleRetry(url: String, token: String) {
        retryJob?.cancel()
        retryJob = viewModelScope.launch {
            var delayMs = 3_000L
            while (true) {
                delay(delayMs)
                val current = _uiState.value
                if (current.serverUrl != url || current.authToken != token || !current.onboardingCompleted) break
                if (current.isWakingPc) {
                    delayMs = (delayMs * 2).coerceAtMost(30_000L)
                    continue
                }
                val result = try {
                    gameRepository.fetchGames(url, token)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FetchResult.Failure(e.toUserMessage(), gameRepository.cachedLibrary(url))
                }
                if (_uiState.value.serverUrl != url || _uiState.value.authToken != token) break
                if (result is FetchResult.Success) {
                    updateState { currentState ->
                        recompute(
                            currentState.copy(
                                games = result.games,
                                isLoading = false,
                                isRefreshing = false,
                                isUsingCache = false,
                                lastUpdatedMillis = result.savedAtMillis,
                                errorMessage = null,
                            )
                        )
                    }
                    break
                }
                if (result is FetchResult.Failure) {
                    updateState { it.copy(errorMessage = result.message) }
                    if (result.unauthorized) break
                }
                delayMs = (delayMs * 2).coerceAtMost(30_000L)
            }
        }
    }

    fun refresh() {
        val state = _uiState.value
        if (!state.onboardingCompleted) return
        val url = state.serverUrl
        val token = state.authToken
        loadJob?.cancel()
        retryJob?.cancel()
        updateState { current ->
            current.copy(
                isLoading = current.games.isEmpty(),
                isRefreshing = current.games.isNotEmpty(),
                errorMessage = null,
            )
        }
        loadJob = viewModelScope.launch { fetchGames(url, token, showError = true) }
    }

    fun dismissError() = updateState { it.copy(errorMessage = null) }

    fun setQuery(query: String) = updateFilter { it.copy(query = query) }

    fun toggleSource(source: String) = updateFilter { it.copy(sources = it.sources.toggle(source)) }

    fun togglePlatform(platform: String) = updateFilter { it.copy(platforms = it.platforms.toggle(platform)) }

    fun toggleGenre(genre: String) = updateFilter { it.copy(genres = it.genres.toggle(genre)) }

    fun toggleTag(tag: String) = updateFilter { it.copy(tags = it.tags.toggle(tag)) }

    fun setInstalledOnly(enabled: Boolean) = updateFilter { it.copy(installedOnly = enabled) }

    fun setPlayedOnly(enabled: Boolean) = updateFilter { it.copy(playedOnly = enabled, unplayedOnly = if (enabled) false else it.unplayedOnly) }

    fun setUnplayedOnly(enabled: Boolean) = updateFilter { it.copy(unplayedOnly = enabled, playedOnly = if (enabled) false else it.playedOnly) }

    fun setFavoritesOnly(enabled: Boolean) = updateFilter { it.copy(favoritesOnly = enabled) }

    fun setSortField(sortField: SortField) = updateFilter {
        it.copy(sortField = sortField, sortDirection = sortField.defaultDirection)
    }

    fun setSortDirection(direction: SortDirection) = updateFilter { it.copy(sortDirection = direction) }

    fun clearFilters() = updateFilter {
        LibraryFilter(sortField = it.sortField, sortDirection = it.sortDirection)
    }

    private fun updateFilter(transform: (LibraryFilter) -> LibraryFilter) {
        updateState { current -> recompute(current.copy(filter = transform(current.filter))) }
    }

    private fun Set<String>.toggle(value: String): Set<String> =
        if (value in this) this - value else this + value

    fun toggleFavorite(gameId: String) {
        viewModelScope.launch { favoritesRepository.toggleFavorite(gameId) }
    }

    fun toggleViewMode() {
        val newValue = !_uiState.value.gridView
        updateState { it.copy(gridView = newValue) }
        viewModelScope.launch { settingsRepository.setGridView(newValue) }
    }

    // ----- Detail & remote actions -----

    fun loadGameDetail(gameId: String) {
        val state = _uiState.value
        if (!state.onboardingCompleted) return
        detailJob?.cancel()
        actionJob?.cancel()
        updateState { it.copy(gameDetail = GameDetailUiState.Loading, actionState = GameActionState.Idle) }
        detailJob = viewModelScope.launch {
            val result = gameRepository.fetchGameDetail(state.serverUrl, state.authToken, gameId)
            result.fold(
                onSuccess = { detail ->
                    updateState { if (it.gameDetail is GameDetailUiState.Loading) it.copy(gameDetail = GameDetailUiState.Success(detail)) else it }
                },
                onFailure = { error ->
                    updateState { if (it.gameDetail is GameDetailUiState.Loading) it.copy(gameDetail = GameDetailUiState.Error(error.toUserMessage())) else it }
                },
            )
        }
    }

    fun clearGameDetail() {
        detailJob?.cancel()
        actionJob?.cancel()
        updateState { it.copy(gameDetail = GameDetailUiState.Idle, actionState = GameActionState.Idle) }
    }

    fun dismissAction() = updateState { it.copy(actionState = GameActionState.Idle) }

    fun launchGame(gameId: String) = runRemoteAction(
        progressMessage = "Launching on your PC...",
        successFallback = "Launch requested.",
    ) { state -> gameRepository.launchGame(state.serverUrl, state.authToken, gameId) }

    private fun runRemoteAction(
        progressMessage: String,
        successFallback: String,
        action: suspend (LibraryUiState) -> Result<ActionResponse>,
    ) {
        val snapshot = _uiState.value
        if (!snapshot.onboardingCompleted) return
        actionJob?.cancel()
        updateState { it.copy(actionState = GameActionState.InProgress(progressMessage)) }
        actionJob = viewModelScope.launch {
            var result = action(snapshot)
            if (result.isFailure && snapshot.pcMacAddress.isNotBlank() && isConnectionFailure(result.exceptionOrNull())) {
                updateState { it.copy(actionState = GameActionState.InProgress("Waking your PC...")) }
                if (wakeAndWaitForServer(snapshot.serverUrl, snapshot.pcMacAddress)) {
                    updateState { it.copy(actionState = GameActionState.InProgress(progressMessage)) }
                    result = action(snapshot)
                } else {
                    updateState {
                        it.copy(
                            actionState = GameActionState.Error(
                                "Could not wake your PC. Make sure Wake-on-LAN is enabled in your PC's BIOS and network adapter settings."
                            )
                        )
                    }
                    return@launch
                }
            }
            result.fold(
                onSuccess = { response ->
                    if (response.success) {
                        val message = response.message?.takeIf { it.isNotBlank() } ?: successFallback
                        updateState { it.copy(actionState = GameActionState.Success(message)) }
                    } else {
                        updateState {
                            it.copy(
                                actionState = GameActionState.Error(
                                    response.message?.takeIf { it.isNotBlank() } ?: "Your PC refused the request."
                                )
                            )
                        }
                    }
                },
                onFailure = { error ->
                    updateState { it.copy(actionState = GameActionState.Error(error.toUserMessage())) }
                },
            )
        }
    }

    private fun isConnectionFailure(error: Throwable?): Boolean {
        if (error == null) return false
        if (error is PlayniteApiException && error.isUnauthorized) return false
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is ConnectException || cause is SocketTimeoutException || cause is UnknownHostException ||
                cause is NoRouteToHostException || cause is HttpRequestTimeoutException
            ) {
                return true
            }
            cause = cause.cause
        }
        return false
    }

    private suspend fun wakeAndWaitForServer(serverUrl: String, macAddress: String): Boolean {
        if (!WakeOnLan.send(macAddress)) return false
        repeat(24) {
            delay(2_000)
            if (gameRepository.testConnection(serverUrl).isSuccess) return true
        }
        return false
    }

    /** Wakes the PC from the error state and refreshes once it answers again. */
    fun wakePc() {
        val state = _uiState.value
        if (state.pcMacAddress.isBlank() || state.isWakingPc) return
        retryJob?.cancel()
        wakeJob?.cancel()
        updateState { it.copy(isWakingPc = true, errorMessage = null) }
        wakeJob = viewModelScope.launch {
            val woke = wakeAndWaitForServer(state.serverUrl, state.pcMacAddress)
            updateState {
                it.copy(
                    isWakingPc = false,
                    errorMessage = if (woke) null else "Could not reach your PC after Wake-on-LAN. Make sure Wake-on-LAN is enabled in your PC's BIOS and network adapter settings.",
                )
            }
            if (woke) refresh() else scheduleRetry(state.serverUrl, state.authToken)
        }
    }

    // ----- Settings -----

    fun testConnection() {
        val url = _uiState.value.serverUrl
        testJob?.cancel()
        updateState { it.copy(connectionCheck = ConnectionCheck.Testing) }
        testJob = viewModelScope.launch {
            val result = gameRepository.testConnection(url)
            result.fold(
                onSuccess = { health ->
                    updateState {
                        it.copy(
                            connectionCheck = ConnectionCheck.Success(
                                serverName = health.name.ifBlank { _uiState.value.serverName },
                                version = health.version.takeIf { version -> version.isNotBlank() },
                            )
                        )
                    }
                },
                onFailure = { error ->
                    updateState { it.copy(connectionCheck = ConnectionCheck.Failure(error.toUserMessage())) }
                },
            )
        }
    }

    fun disconnect() {
        testJob?.cancel()
        pairJob?.cancel()
        viewModelScope.launch {
            settingsRepository.clearConnection()
            updateState {
                it.copy(connectionCheck = ConnectionCheck.Idle, actionState = GameActionState.Idle, gameDetail = GameDetailUiState.Idle)
            }
        }
    }

    // ----- Setup & pairing -----

    fun prepareSetup() {
        val currentUrl = _uiState.value.serverUrl.ifBlank { ServerUrl.DEFAULT }
        _setupState.update {
            it.copy(
                serverUrl = currentUrl,
                pairingCode = "",
                isPairing = false,
                isDiscovering = false,
                discoveredOnce = false,
                discoveredServers = emptyList(),
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun onSetupServerUrlChange(value: String) {
        _setupState.update { it.copy(serverUrl = value, errorMessage = null) }
    }

    fun onSetupPairingCodeChange(value: String) {
        _setupState.update { it.copy(pairingCode = value.filter(Char::isDigit).take(6), errorMessage = null) }
    }

    fun onSetupSelectServer(server: DiscoveredServer) {
        _setupState.update { it.copy(serverUrl = server.baseUrl, errorMessage = null) }
    }

    fun discoverServers() {
        discoveryJob?.cancel()
        _setupState.update { it.copy(isDiscovering = true, discoveredOnce = false, errorMessage = null, successMessage = null) }
        discoveryJob = viewModelScope.launch {
            val servers = serverDiscovery.discover()
            _setupState.update { state ->
                val autoFill = (state.serverUrl.isBlank() || state.serverUrl == ServerUrl.DEFAULT) && servers.isNotEmpty()
                state.copy(
                    isDiscovering = false,
                    discoveredServers = servers,
                    discoveredOnce = true,
                    serverUrl = if (autoFill) servers.first().baseUrl else state.serverUrl,
                    errorMessage = null,
                )
            }
        }
    }

    fun pairAndConnect() {
        val setup = _setupState.value
        val normalized = ServerUrl.normalize(setup.serverUrl)
        if (normalized == null) {
            _setupState.update { it.copy(errorMessage = "Enter a valid server address like http://192.168.1.222:9999.") }
            return
        }
        if (setup.pairingCode.isBlank()) {
            _setupState.update { it.copy(errorMessage = "Enter the 6-digit pairing code shown in Playnite.") }
            return
        }
        pairJob?.cancel()
        _setupState.update { it.copy(isPairing = true, errorMessage = null, successMessage = null) }
        pairJob = viewModelScope.launch {
            val deviceName = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android device"
            val result = gameRepository.pair(normalized, setup.pairingCode.trim(), deviceName)
            result.fold(
                onSuccess = { response ->
                    val saved = settingsRepository.completePairing(
                        serverUrl = normalized,
                        authToken = response.token,
                        pcMacAddress = response.macAddress.orEmpty(),
                        serverName = response.serverName.ifBlank { "Playnite PC" },
                    )
                    if (saved) {
                        _setupState.update {
                            it.copy(
                                isPairing = false,
                                pairingCode = "",
                                errorMessage = null,
                                successMessage = "Paired with ${response.serverName.ifBlank { "your PC" }}.",
                            )
                        }
                    } else {
                        _setupState.update { it.copy(isPairing = false, errorMessage = "Could not save the pairing details.") }
                    }
                },
                onFailure = { error ->
                    _setupState.update { it.copy(isPairing = false, errorMessage = error.toUserMessage()) }
                },
            )
        }
    }

    fun consumeSetupSuccess() {
        _setupState.update { it.copy(successMessage = null, errorMessage = null) }
    }

    // ----- Helpers -----

    fun coverUrlFor(gameId: String, width: Int? = null): String? {
        val state = _uiState.value
        if (state.serverUrl.isBlank()) return null
        return gameRepository.coverUrl(state.serverUrl, gameId, state.authToken, width).ifBlank { null }
    }

    fun randomGame(): Game? = _uiState.value.filteredGames.randomOrNull()

    private fun recompute(state: LibraryUiState): LibraryUiState {
        val games = state.games
        return state.copy(
            filteredGames = games.applyLibraryFilter(state.filter, state.favorites),
            availableSources = games.availableSources(),
            availablePlatforms = games.availablePlatforms(),
            availableGenres = games.availableGenres(),
            availableTags = games.availableTags(),
            stats = games.libraryStats(topGamesLimit = 10),
        )
    }

    private inline fun updateState(transform: (LibraryUiState) -> LibraryUiState) {
        _uiState.update(transform)
    }

    override fun onCleared() {
        loadJob?.cancel()
        retryJob?.cancel()
        testJob?.cancel()
        detailJob?.cancel()
        actionJob?.cancel()
        wakeJob?.cancel()
        discoveryJob?.cancel()
        pairJob?.cancel()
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
                            serverDiscovery = container.serverDiscovery,
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
