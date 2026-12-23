package com.nuvio.app.features.live.sports

import com.nuvio.app.core.network.createApiHttpClient
import com.nuvio.app.core.network.readBoundedResponseBody
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlin.time.Clock

internal object SportsHubRepository {
    private const val SPORTS_CATALOG_URL = "https://sonujson-v7.pages.dev/Data/sports.json"
    private const val REQUEST_TIMEOUT_MS = 15_000L
    private const val MAX_RECENTLY_WATCHED = 12

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val httpClient by lazy { createApiHttpClient() }
    private val cacheJson = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(SportsHubUiState())
    val uiState: StateFlow<SportsHubUiState> = _uiState.asStateFlow()

    private var initialized = false
    private var activeRefreshJob: Job? = null

    fun initialize() {
        if (initialized) return
        initialized = true
        loadPersistedState()
        refresh(isPullToRefresh = false)
    }

    fun refresh(isPullToRefresh: Boolean = true) {
        if (!initialized) {
            initialized = true
            loadPersistedState()
        }
        if (!isPullToRefresh && activeRefreshJob?.isActive == true) return
        activeRefreshJob?.cancel()
        activeRefreshJob = scope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = state.channels.isEmpty(),
                    isRefreshing = isPullToRefresh || state.channels.isNotEmpty(),
                    errorMessage = null,
                )
            }

            val result = runCatching {
                withTimeout(REQUEST_TIMEOUT_MS) {
                    val response = httpClient.get(SPORTS_CATALOG_URL) {
                        header(HttpHeaders.CacheControl, "no-cache")
                    }
                    if (!response.status.isSuccess()) {
                        error("Unable to load sports channels (HTTP ${response.status.value})")
                    }
                    val body = readBoundedResponseBody(
                        channel = response.bodyAsChannel(),
                        contentLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull(),
                    )
                    val nowMs = Clock.System.now().toEpochMilliseconds()
                    SportsJsonParser.parseCatalog(body, fetchedAtEpochMs = nowMs).getOrThrow()
                }
            }

            result.onSuccess { payload ->
                persistNonCredentialCatalog(payload)
                _uiState.update { state ->
                    state.copy(
                        channels = payload.channels,
                        announcement = payload.announcement,
                        lastUpdatedText = payload.lastUpdated,
                        lastSyncedEpochMs = payload.fetchedAtEpochMs,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null,
                        isShowingCachedData = false,
                    )
                }
            }.onFailure { error ->
                val message = error.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to reach sports channel feed. Check your connection."
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = message,
                        isShowingCachedData = state.channels.isNotEmpty(),
                    )
                }
            }
        }
    }

    suspend fun refreshAndAwait(): Result<SportsCatalogPayload> = withContext(Dispatchers.Default) {
        runCatching {
            withTimeout(REQUEST_TIMEOUT_MS) {
                val response = httpClient.get(SPORTS_CATALOG_URL) {
                    header(HttpHeaders.CacheControl, "no-cache")
                }
                if (!response.status.isSuccess()) {
                    error("Unable to load sports channels (HTTP ${response.status.value})")
                }
                val body = readBoundedResponseBody(
                    channel = response.bodyAsChannel(),
                    contentLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull(),
                )
                val nowMs = Clock.System.now().toEpochMilliseconds()
                val payload = SportsJsonParser.parseCatalog(body, fetchedAtEpochMs = nowMs).getOrThrow()
                persistNonCredentialCatalog(payload)
                _uiState.update { state ->
                    state.copy(
                        channels = payload.channels,
                        announcement = payload.announcement,
                        lastUpdatedText = payload.lastUpdated,
                        lastSyncedEpochMs = payload.fetchedAtEpochMs,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null,
                        isShowingCachedData = false,
                    )
                }
                payload
            }
        }
    }

    fun findChannelById(channelId: String): SportsChannel? =
        _uiState.value.channels.firstOrNull { it.id == channelId }

    fun toggleFavourite(channelId: String) {
        val current = _uiState.value.favouriteChannelIds
        val updated = if (channelId in current) current - channelId else current + channelId
        SportsHubStorage.saveFavouriteIds(updated)
        _uiState.update { it.copy(favouriteChannelIds = updated) }
    }

    fun recordWatched(channelId: String) {
        val currentRecent = _uiState.value.recentlyWatchedIds
        val updatedRecent = (listOf(channelId) + currentRecent.filterNot { it == channelId })
            .take(MAX_RECENTLY_WATCHED)
        SportsHubStorage.saveRecentlyWatchedIds(updatedRecent)
        SportsHubStorage.saveLastPlayedChannelId(channelId)
        _uiState.update {
            it.copy(
                recentlyWatchedIds = updatedRecent,
                lastPlayedChannelId = channelId,
            )
        }
    }

    private fun loadPersistedState() {
        val favourites = SportsHubStorage.loadFavouriteIds()
        val recent = SportsHubStorage.loadRecentlyWatchedIds()
        val lastPlayed = SportsHubStorage.loadLastPlayedChannelId()
        val cached = SportsHubStorage.loadCachedCatalogJson()?.let { raw ->
            runCatching { cacheJson.decodeFromString<CachedSportsCatalogDto>(raw) }.getOrNull()
        }

        val cachedChannels = cached?.channels.orEmpty().map { dto ->
            SportsChannel(
                id = dto.id,
                name = dto.name,
                streamUrl = dto.streamUrl,
                logoUrl = dto.logoUrl,
                category = dto.category,
                language = dto.language,
                qualityBadge = SportsJsonParser.resolveQualityBadge(dto.quality, dto.name),
                networkGroup = SportsJsonParser.resolveNetworkGroup(dto.name, dto.category),
                streamTypeHint = SportsJsonParser.inferStreamType(dto.streamUrl),
            )
        }

        _uiState.update {
            it.copy(
                channels = cachedChannels,
                announcement = cached?.announcement,
                lastUpdatedText = cached?.lastUpdated,
                lastSyncedEpochMs = cached?.cachedAtEpochMs ?: 0L,
                isShowingCachedData = cachedChannels.isNotEmpty(),
                favouriteChannelIds = favourites,
                recentlyWatchedIds = recent,
                lastPlayedChannelId = lastPlayed,
            )
        }
    }

    private fun persistNonCredentialCatalog(payload: SportsCatalogPayload) {
        val dto = CachedSportsCatalogDto(
            lastUpdated = payload.lastUpdated,
            announcement = payload.announcement,
            cachedAtEpochMs = payload.fetchedAtEpochMs,
            channels = payload.channels.map { channel ->
                CachedSportsChannelDto(
                    id = channel.id,
                    name = channel.name,
                    streamUrl = channel.streamUrl,
                    logoUrl = channel.logoUrl,
                    category = channel.category,
                    language = channel.language,
                    quality = channel.qualityBadge?.name,
                )
            },
        )
        runCatching {
            SportsHubStorage.saveCachedCatalogJson(cacheJson.encodeToString(dto))
        }
    }
}
