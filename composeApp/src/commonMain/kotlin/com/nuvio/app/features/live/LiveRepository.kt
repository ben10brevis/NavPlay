package com.nuvio.app.features.live

import com.nuvio.app.features.addons.AddonCatalog
import com.nuvio.app.features.addons.AddonManifest
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.addons.buildAddonResourceUrl
import com.nuvio.app.features.addons.fetchAddonResponseText
import com.nuvio.app.features.catalog.fetchCatalogPage
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

object LiveRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val fetchSemaphore = Semaphore(6)

    private val _uiState = MutableStateFlow(LiveUiState())
    val uiState: StateFlow<LiveUiState> = _uiState.asStateFlow()

    private var observerStarted = false
    private var activeRefreshJob: Job? = null

    private val directLiveCatalogTypes = setOf(
        "tv", "live", "channel", "channels", "iptv", "sports", "sport", "event", "events",
    )

    private val liveCatalogKeywordSignals = setOf(
        "iptv", "live tv", "live-tv", "livetv", "tv channels", "channels",
        "live sports", "sports", "cricket", "football", "soccer", "nba", "nfl",
        "upcoming", "matches", "fixtures", "news", "ppv",
    )

    fun initialize() {
        AddonRepository.initialize()
        if (!observerStarted) {
            observerStarted = true
            scope.launch {
                AddonRepository.uiState
                    .map { state ->
                        state.addons
                            .filter { it.enabled && it.manifest != null }
                            .map { "${it.manifestUrl}:${it.manifest?.version}" }
                    }
                    .distinctUntilChanged()
                    .collectLatest {
                        refresh(forceRefresh = false)
                    }
            }
        }
    }

    fun refresh(forceRefresh: Boolean = true) {
        initialize()
        if (!forceRefresh && activeRefreshJob?.isActive == true) return
        activeRefreshJob?.cancel()
        activeRefreshJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, errors = emptyList()) }

            val addonsState = AddonRepository.uiState.value
            val enabledAddons = addonsState.addons.filter { it.enabled && it.manifest != null }
            val errors = mutableListOf<String>()

            val stremioEntriesDeferred = async {
                collectStremioLiveEntries(
                    addons = enabledAddons,
                    forceRefresh = forceRefresh,
                    errors = errors,
                )
            }
            val pluginEntriesDeferred = async {
                runCatching { LivePlatformBridge.collectPluginLiveEntries() }
                    .onFailure { err ->
                        errors += "Plugins: ${err.message ?: "failed"}"
                    }
                    .getOrDefault(emptyList())
            }

            val allEntries = stremioEntriesDeferred.await() + pluginEntriesDeferred.await()
            val aggregated = LiveDeduplicator.aggregate(allEntries)

            val languages = aggregated.mapNotNull { it.language }.distinct().sorted()
            val countries = aggregated.mapNotNull { it.country }.distinct().sorted()
            val addonNames = aggregated.flatMap { item -> item.sources.map { it.addonName } }.distinct().sorted()

            _uiState.value = LiveUiState(
                items = aggregated,
                isLoading = false,
                lastUpdatedEpochMs = 0L,
                activeAddonCount = enabledAddons.size,
                availableLanguages = languages,
                availableCountries = countries,
                availableAddons = addonNames,
                errors = errors.distinct(),
            )
        }
    }

    private suspend fun collectStremioLiveEntries(
        addons: List<ManagedAddon>,
        forceRefresh: Boolean,
        errors: MutableList<String>,
    ): List<LiveRawEntry> = coroutineScope {
        val targets = addons.flatMap { addon ->
            val manifest = addon.manifest ?: return@flatMap emptyList()
            manifest.liveCatalogs().map { catalog -> Triple(addon, manifest, catalog) }
        }

        targets.map { (addon, manifest, catalog) ->
            async {
                fetchSemaphore.withPermit {
                    runCatching {
                        withTimeoutOrNull(12_000L) {
                            val page = fetchCatalogPage(
                                manifestUrl = addon.manifestUrl,
                                type = catalog.type,
                                catalogId = catalog.id,
                                maxItems = 100,
                                forceRefresh = forceRefresh,
                            )
                            page.items.map { item ->
                                item.toLiveRawEntry(
                                    addon = addon,
                                    manifest = manifest,
                                    catalog = catalog,
                                )
                            }
                        }.orEmpty()
                    }.getOrElse { error ->
                        errors += "${addon.displayTitle} (${catalog.name}): ${error.message ?: "failed"}"
                        emptyList()
                    }
                }
            }
        }.awaitAll().flatten()
    }

    private fun AddonManifest.liveCatalogs(): List<AddonCatalog> {
        val manifestTypesLower = types.map { it.trim().lowercase() }.toSet()
        val hasManifestLiveType = manifestTypesLower.any { it in directLiveCatalogTypes }
        val manifestSignals = "${name.lowercase()} ${description.lowercase()}"
        val manifestIndicatesLive = liveCatalogKeywordSignals.any { manifestSignals.contains(it) }

        return catalogs.filter { catalog ->
            val typeLower = catalog.type.trim().lowercase()
            val catalogSignals = "${catalog.id.lowercase()} ${catalog.name.lowercase()}"
            typeLower in directLiveCatalogTypes ||
                liveCatalogKeywordSignals.any { catalogSignals.contains(it) } ||
                ((hasManifestLiveType || manifestIndicatesLive) && typeLower != "movie" && typeLower != "series")
        }
    }

    private fun MetaPreview.toLiveRawEntry(
        addon: ManagedAddon,
        manifest: AddonManifest,
        catalog: AddonCatalog,
    ): LiveRawEntry {
        val extraGenreOptions = catalog.extra
            .firstOrNull { it.name.equals("genre", ignoreCase = true) || it.name.equals("country", ignoreCase = true) }
            ?.options
            .orEmpty()

        val inferredCountry = extraGenreOptions.firstOrNull { opt ->
            opt.length in 2..3 && opt.all(Char::isUpperCase)
        }

        return LiveRawEntry(
            title = name,
            description = description,
            logoUrl = logo ?: poster,
            posterUrl = poster ?: banner ?: logo,
            genres = genres,
            releaseInfo = releaseInfo,
            catalogType = catalog.type,
            catalogId = catalog.id,
            catalogName = catalog.name,
            addonDescription = manifest.description,
            country = inferredCountry,
            isUpcomingHint = releaseInfo?.contains("upcoming", ignoreCase = true) == true ||
                releaseInfo?.contains("scheduled", ignoreCase = true) == true,
            startTimeLabel = releaseInfo?.takeIf { it.isNotBlank() },
            source = LiveSourceRef(
                id = "${addon.manifestUrl}:${catalog.type}:${catalog.id}:$id",
                addonId = manifest.id,
                addonName = addon.displayTitle,
                sourceKind = LiveSourceKind.STREMIO,
                manifestUrl = addon.manifestUrl,
                contentType = type.ifBlank { catalog.type },
                contentId = id,
            ),
        )
    }

    suspend fun resolveStreamsForItem(
        item: LiveChannelItem,
        preferredSource: LiveSourceRef? = null,
    ): List<StreamItem> = coroutineScope {
        val orderedSources = if (preferredSource != null) {
            listOf(preferredSource) + item.sources.filter { it.id != preferredSource.id }
        } else {
            item.sources
        }

        val results = orderedSources.map { source ->
            async {
                runCatching {
                    when (source.sourceKind) {
                        LiveSourceKind.STREMIO -> resolveStremioStreams(source)
                        LiveSourceKind.JAVASCRIPT,
                        LiveSourceKind.CLOUDSTREAM -> LivePlatformBridge.resolvePluginLiveStreams(source)
                    }
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()

        results.filter { !it.url.isNullOrBlank() || !it.externalUrl.isNullOrBlank() }
    }

    private suspend fun resolveStremioStreams(source: LiveSourceRef): List<StreamItem> {
        val manifestUrl = source.manifestUrl ?: return emptyList()
        val url = buildAddonResourceUrl(
            manifestUrl = manifestUrl,
            resource = "stream",
            type = source.contentType,
            id = source.contentId,
        )
        val payload = withTimeoutOrNull(12_000L) {
            fetchAddonResponseText(url = url, forceRefresh = true)
        } ?: return emptyList()
        return StreamParser.parse(
            payload = payload,
            addonName = source.addonName,
            addonId = source.addonId,
        )
    }
}
