package com.nuvio.app.features.plugins

import co.touchlab.kermit.Logger
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.profiles.NuvioProfile
import com.nuvio.app.features.profiles.ProfilePreload
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.plugins.runtime.PluginRuntime
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.plugins_error_enter_repo_url
import nuvio.composeapp.generated.resources.plugins_error_enter_valid_url
import nuvio.composeapp.generated.resources.plugins_error_provider_not_found
import nuvio.composeapp.generated.resources.plugins_repository_already_installed
import nuvio.composeapp.generated.resources.plugins_repository_install_failed
import nuvio.composeapp.generated.resources.plugins_repository_refresh_failed
import org.jetbrains.compose.resources.getString

@Serializable
private data class PluginRow(
    val url: String,
    val name: String? = null,
    val enabled: Boolean = true,
    @SerialName("sort_order") val sortOrder: Int = 0,
)

@Serializable
private data class PluginPushItem(
    val url: String,
    val name: String = "",
    val enabled: Boolean = true,
    @SerialName("sort_order") val sortOrder: Int = 0,
)

private data class PluginPersistenceSnapshot(
    val profileId: Int,
    val generation: Long,
    val revision: Long,
    val state: PluginsUiState,
)

private data class LoadedPluginState(
    val state: PluginsUiState,
    val requiresMigration: Boolean,
)

actual object PluginRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val log = Logger.withTag("PluginRepository")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _uiState = MutableStateFlow(PluginsUiState())
    actual val uiState: StateFlow<PluginsUiState> = _uiState.asStateFlow()

    private var initialized = false
    private var currentProfileId = 1
    private val statePreload = ProfilePreload<LoadedPluginState>()
    private var preloadedState: LoadedPluginState? = null
    private val activeRefreshJobs = mutableMapOf<String, Job>()
    private val persistenceGeneration = atomic(0L)
    private val persistenceRevision = atomic(0L)
    private val persistenceLock = SynchronizedObject()
    private val persistedRevisionByProfile = mutableMapOf<Int, Long>()

    actual fun initialize() {
        val effectiveProfileId = resolveEffectiveProfileId(ProfileRepository.activeProfileId)
        val shouldRefreshStoredRepos = !initialized || currentProfileId != effectiveProfileId
        ensureStateLoadedForProfile(effectiveProfileId)
        if (!shouldRefreshStoredRepos) return

        val state = _uiState.value
        val nowEpochMs = currentEpochMillis()
        state.repositories.filter { repo ->
            shouldRefreshRepository(repo, state.scrapers, nowEpochMs)
        }.forEach { repo ->
            refreshRepositoryInternal(repo.manifestUrl, pushAfterRefresh = false, ensureInitialized = false)
        }
    }

    actual suspend fun preload(profileId: Int) {
        val profile = ProfileRepository.state.value.profiles.firstOrNull { it.profileIndex == profileId }
        val effectiveProfileId = effectiveProfileId(profile, profileId)
        val loadedState = withContext(Dispatchers.Default) { loadStateAsUiState(effectiveProfileId) }
        statePreload.put(effectiveProfileId, loadedState)
    }

    actual fun onProfileChanged(profileId: Int) {
        val effectiveProfileId = resolveEffectiveProfileId(profileId)
        val preloaded = statePreload.take(effectiveProfileId)
        if (effectiveProfileId == currentProfileId && initialized) return

        cancelActiveRefreshes()
        currentProfileId = effectiveProfileId
        initialized = false
        preloadedState = preloaded
        _uiState.value = PluginsUiState()
    }

    actual fun clearLocalState() {
        cancelActiveRefreshes()
        persistenceGeneration.incrementAndGet()
        currentProfileId = 1
        initialized = false
        preloadedState = null
        _uiState.value = PluginsUiState()
    }

    actual suspend fun pullFromServer(profileId: Int) {
        val effectiveProfileId = resolveEffectiveProfileId(profileId)
        ensureStateLoadedForProfile(effectiveProfileId)
        runCatching {
            val rows = runCatching {
                SupabaseProvider.client.postgrest
                    .from("plugins")
                    .select {
                        filter { eq("profile_id", currentProfileId) }
                        order("sort_order", Order.ASCENDING)
                    }
                    .decodeList<PluginRow>()
            }.getOrElse { error ->
                restorePluginsFromAuthMetadata(currentProfileId)
                    .takeIf { it.isNotEmpty() }
                    ?: throw error
            }

            val existingState = _uiState.value
            if (rows.isEmpty() && existingState.repositories.isNotEmpty()) {
                persist()
                pushToServer()
                initialized = true
                return@runCatching
            }

            val urls = dedupeManifestUrls(rows.map { it.url })
            val existingReposByUrl = existingState.repositories.associateBy { it.manifestUrl }
            val nowEpochMs = currentEpochMillis()
            val nextRepos = urls.map { url ->
                val existing = existingReposByUrl[url]
                if (existing == null) {
                    PluginRepositoryItem(
                        manifestUrl = url,
                        name = url.substringBefore("?").substringAfterLast('/'),
                        isRefreshing = true,
                    )
                } else {
                    val shouldRefresh = shouldRefreshRepository(
                        repository = existing,
                        scrapers = existingState.scrapers,
                        nowEpochMs = nowEpochMs,
                    )
                    existing.copy(
                        isRefreshing = shouldRefresh,
                        errorMessage = if (shouldRefresh) null else existing.errorMessage,
                    )
                }
            }
            val nextScrapers = existingState.scrapers.filter { scraper ->
                urls.contains(scraper.repositoryUrl)
            }

            _uiState.value = PluginsUiState(
                pluginsEnabled = _uiState.value.pluginsEnabled,
                groupStreamsByRepository = _uiState.value.groupStreamsByRepository,
                repositories = nextRepos,
                scrapers = nextScrapers,
            )
            persist()

            nextRepos.filter(PluginRepositoryItem::isRefreshing).forEach { repository ->
                refreshRepository(repository.manifestUrl, pushAfterRefresh = false)
            }

            initialized = true
        }.onFailure { error ->
            log.e(error) { "pullFromServer failed" }
        }
    }

    actual suspend fun addRepository(rawUrl: String): AddPluginRepositoryResult {
        initialize()
        val primaryUrl = try {
            normalizeManifestUrl(rawUrl)
        } catch (error: IllegalArgumentException) {
            return AddPluginRepositoryResult.Error(error.message ?: getString(Res.string.plugins_error_enter_valid_url))
        }
        val fallbackUrl = PluginUrlNormalizer.manifestFallbackUrl(primaryUrl)

        if (_uiState.value.repositories.any { it.manifestUrl == primaryUrl || (fallbackUrl != null && it.manifestUrl == fallbackUrl) }) {
            return AddPluginRepositoryResult.Error(getString(Res.string.plugins_repository_already_installed))
        }

        return try {
            val previousById = _uiState.value.scrapers.associateBy { it.id }
            val (resolvedUrl, fetched) = try {
                primaryUrl to fetchRepositoryData(
                    manifestUrl = primaryUrl,
                    previousScrapers = previousById,
                )
            } catch (primaryError: Throwable) {
                if (fallbackUrl == null) throw primaryError
                try {
                    fallbackUrl to fetchRepositoryData(
                        manifestUrl = fallbackUrl,
                        previousScrapers = previousById,
                    )
                } catch (_: Throwable) {
                    throw primaryError
                }
            }
            val (repo, scrapers) = fetched
            _uiState.update { state ->
                state.copy(
                    repositories = state.repositories + repo,
                    scrapers = state.scrapers.filterNot { it.repositoryUrl == resolvedUrl } + scrapers,
                )
            }
            persist()
            pushToServer()
            AddPluginRepositoryResult.Success(repo)
        } catch (error: Throwable) {
            AddPluginRepositoryResult.Error(error.message ?: getString(Res.string.plugins_repository_install_failed))
        }
    }

    actual fun removeRepository(manifestUrl: String) {
        initialize()
        _uiState.update { state ->
            state.copy(
                repositories = state.repositories.filterNot { it.manifestUrl == manifestUrl },
                scrapers = state.scrapers.filterNot { it.repositoryUrl == manifestUrl },
            )
        }
        persist()
        pushToServer()
    }

    actual fun refreshAll() {
        initialize()
        _uiState.value.repositories.forEach { repo ->
            refreshRepositoryInternal(repo.manifestUrl, pushAfterRefresh = false, ensureInitialized = false)
        }
    }

    actual fun refreshRepository(manifestUrl: String, pushAfterRefresh: Boolean) {
        refreshRepositoryInternal(manifestUrl, pushAfterRefresh, ensureInitialized = true)
    }

    private fun refreshRepositoryInternal(
        manifestUrl: String,
        pushAfterRefresh: Boolean,
        ensureInitialized: Boolean,
    ) {
        if (ensureInitialized) {
            initialize()
        }
        val existingJob = activeRefreshJobs[manifestUrl]
        if (existingJob?.isActive == true) return

        markRefreshing(manifestUrl)
        var refreshJob: Job? = null
        refreshJob = scope.launch {
            try {
                val result = runCatching {
                    val previous = _uiState.value.scrapers.associateBy { it.id }
                    fetchRepositoryData(manifestUrl, previous)
                }

                _uiState.update { state ->
                    if (state.repositories.none { it.manifestUrl == manifestUrl }) return@update state
                    result.fold(
                        onSuccess = { (repo, scrapers) ->
                            val updatedRepos = state.repositories.map { existing ->
                                if (existing.manifestUrl == manifestUrl) repo else existing
                            }
                            state.copy(
                                repositories = updatedRepos,
                                scrapers = state.scrapers.filterNot { it.repositoryUrl == manifestUrl } + scrapers,
                            )
                        },
                        onFailure = { error ->
                            state.copy(
                                repositories = state.repositories.map { existing ->
                                    if (existing.manifestUrl == manifestUrl) {
                                        existing.copy(
                                            isRefreshing = false,
                                            errorMessage = error.message ?: runBlocking { getString(Res.string.plugins_repository_refresh_failed) },
                                        )
                                    } else {
                                        existing
                                    }
                                },
                            )
                        },
                    )
                }
                persist()
                if (pushAfterRefresh) {
                    pushToServer()
                }
            } finally {
                if (activeRefreshJobs[manifestUrl] === refreshJob) {
                    activeRefreshJobs.remove(manifestUrl)
                }
            }
        }
        activeRefreshJobs[manifestUrl] = refreshJob
    }

    actual fun toggleScraper(scraperId: String, enabled: Boolean) {
        initialize()
        _uiState.update { state ->
            state.copy(
                scrapers = state.scrapers.map { scraper ->
                    if (scraper.id == scraperId) {
                        scraper.copy(enabled = if (scraper.isCompatible && scraper.manifestEnabled) enabled else false)
                    } else {
                        scraper
                    }
                },
            )
        }
        persist()
    }

    actual fun setPluginsEnabled(enabled: Boolean) {
        initialize()
        _uiState.update { it.copy(pluginsEnabled = enabled) }
        persist()
    }

    actual fun setGroupStreamsByRepository(enabled: Boolean) {
        initialize()
        _uiState.update { it.copy(groupStreamsByRepository = enabled) }
        persist()
    }

    actual fun setLocalPluginSearchPaused(paused: Boolean) {
        PluginRuntime.setSearchPaused(paused)
    }

    actual fun getEnabledScrapersForType(type: String): List<PluginScraper> {
        initialize()
        if (!_uiState.value.pluginsEnabled) return emptyList()
        return _uiState.value.scrapers.filter { scraper ->
            scraper.isCompatible && scraper.enabled && scraper.supportsType(type)
        }
    }

    actual suspend fun testScraper(scraperId: String): Result<List<PluginRuntimeResult>> {
        initialize()
        val scraper = _uiState.value.scrapers.find { it.id == scraperId }
            ?: return Result.failure(IllegalArgumentException(getString(Res.string.plugins_error_provider_not_found)))
        if (!scraper.isCompatible) {
            return Result.failure(
                IllegalStateException(
                    scraper.unsupportedReason
                        ?: "This provider format is incompatible with NavPlay's QuickJS/WASM runtime.",
                ),
            )
        }

        val mediaType = if (scraper.supportsType("movie")) "movie" else "tv"
        val season = if (mediaType == "tv") 1 else null
        val episode = if (mediaType == "tv") 1 else null
        return executeScraperInternal(
            scraper = scraper,
            tmdbId = "603",
            mediaType = mediaType,
            season = season,
            episode = episode,
            respectSearchPause = false,
        )
    }

    actual suspend fun executeScraper(
        scraper: PluginScraper,
        tmdbId: String,
        mediaType: String,
        season: Int?,
        episode: Int?,
    ): Result<List<PluginRuntimeResult>> = executeScraperInternal(
        scraper = scraper,
        tmdbId = tmdbId,
        mediaType = mediaType,
        season = season,
        episode = episode,
        respectSearchPause = true,
    )

    private suspend fun executeScraperInternal(
        scraper: PluginScraper,
        tmdbId: String,
        mediaType: String,
        season: Int?,
        episode: Int?,
        respectSearchPause: Boolean,
    ): Result<List<PluginRuntimeResult>> {
        val resolvedTmdbId = resolvePluginTmdbId(
            tmdbId = tmdbId,
            mediaType = mediaType,
        )

        return runCatching {
            if (scraper.isCs3Plugin) {
                if (!supportsCs3Plugins()) {
                    throw IllegalStateException("CloudStream (.cs3) bytecode plugin — only supported on Android")
                }
                if (!hasCs3Plugin(scraper.id)) {
                    val sourceUrl = scraper.sourceUrl
                        ?: throw IllegalStateException("CloudStream (.cs3) plugin source URL is missing")
                    val downloaded = downloadCs3Plugin(scraper.id, sourceUrl)
                    if (!downloaded) {
                        throw IllegalStateException("CloudStream (.cs3) plugin could not be downloaded")
                    }
                }
                executeCs3Plugin(
                    scraperId = scraper.id,
                    tmdbId = resolvedTmdbId,
                    mediaType = mediaType,
                    season = season,
                    episode = episode,
                )
            } else {
                PluginRuntime.executePlugin(
                    code = scraper.code,
                    tmdbId = resolvedTmdbId,
                    mediaType = jsPluginMediaType(normalizePluginType(mediaType), scraper.supportedTypes, season, episode),
                    season = season,
                    episode = episode,
                    scraperId = scraper.id,
                    respectSearchPause = respectSearchPause,
                )
            }
        }
    }

    private suspend fun resolvePluginTmdbId(
        tmdbId: String,
        mediaType: String,
    ): String {
        val trimmed = tmdbId.trim()
        if (trimmed.isBlank()) return tmdbId

        return TmdbService.ensureTmdbId(
            videoId = trimmed,
            mediaType = mediaType,
        ) ?: trimmed
    }

    private suspend fun fetchRepositoryData(
        manifestUrl: String,
        previousScrapers: Map<String, PluginScraper>,
    ): Pair<PluginRepositoryItem, List<PluginScraper>> {
        val storageProfileId = currentProfileId
        return withContext(Dispatchers.Default) {
            val payload = try {
                httpGetText(manifestUrl)
            } catch (error: Throwable) {
                throw PluginRepositoryException(
                    stage = PluginRepositoryStage.MANIFEST,
                    failedUrl = manifestUrl,
                    httpStatusCode = PluginUrlNormalizer.extractHttpStatusCode(error.message),
                    reason = error.message ?: "Failed to fetch repository manifest",
                    cause = error,
                )
            }

            when (val parsed = PluginFormatDetector.parseManifest(payload, manifestUrl)) {
                is ParsedRepositoryManifest.Nuvio -> fetchNuvioRepository(
                    manifestUrl = manifestUrl,
                    manifest = parsed.manifest,
                    previousScrapers = previousScrapers,
                    storageProfileId = storageProfileId,
                )
                is ParsedRepositoryManifest.CncVerse -> fetchCncVerseRepository(
                    manifestUrl = manifestUrl,
                    manifest = parsed.manifest,
                    previousScrapers = previousScrapers,
                    storageProfileId = storageProfileId,
                )
                is ParsedRepositoryManifest.DirectCncVerseList -> buildCncVerseRepositoryResult(
                    manifestUrl = manifestUrl,
                    name = parsed.name,
                    description = null,
                    version = "v1",
                    iconUrl = null,
                    listEntries = listOf(manifestUrl to parsed.entries),
                    listErrors = emptyList(),
                    previousScrapers = previousScrapers,
                    storageProfileId = storageProfileId,
                )
            }
        }
    }

    private suspend fun fetchNuvioRepository(
        manifestUrl: String,
        manifest: PluginManifest,
        previousScrapers: Map<String, PluginScraper>,
        storageProfileId: Int,
    ): Pair<PluginRepositoryItem, List<PluginScraper>> {
        val platformSupported = manifest.scrapers.filter { it.isSupportedOnCurrentPlatform() }
        val providerErrors = mutableListOf<String>()
        val scrapers = platformSupported.mapNotNull { info ->
            val codeUrl = PluginUrlNormalizer.resolveUrl(manifestUrl, info.filename)
            try {
                val code = httpGetText(codeUrl)
                val scraperId = "${manifestUrl.lowercase()}:${info.id}"
                val cached = PluginStorage.saveScraperCode(
                    profileId = storageProfileId,
                    scraperId = scraperId,
                    code = code,
                    overwrite = true,
                )
                if (!cached) {
                    log.w { "Failed to cache plugin scraper $scraperId" }
                }
                val previous = previousScrapers[scraperId]
                val enabled = when {
                    !info.enabled -> false
                    previous != null -> previous.enabled
                    else -> info.enabled
                }

                PluginScraper(
                    id = scraperId,
                    repositoryUrl = manifestUrl,
                    name = info.name,
                    description = info.description.orEmpty(),
                    version = info.version,
                    filename = info.filename,
                    supportedTypes = info.supportedTypes,
                    enabled = enabled,
                    manifestEnabled = info.enabled,
                    hasSettings = info.hasSettings,
                    logo = info.logo,
                    contentLanguage = info.contentLanguage ?: emptyList(),
                    formats = info.formats ?: info.supportedFormats,
                    code = code,
                    compatibility = PluginProviderCompatibility.COMPATIBLE,
                    sourceUrl = codeUrl,
                )
            } catch (error: Throwable) {
                val status = PluginUrlNormalizer.extractHttpStatusCode(error.message)
                val msg = buildString {
                    append(info.name)
                    if (status != null) append(" (HTTP $status)")
                    append(": ${error.message ?: "download failed"} [$codeUrl]")
                }
                providerErrors += msg
                log.w(error) { "Provider download failed: $msg" }
                null
            }
        }

        if (platformSupported.isNotEmpty() && scrapers.isEmpty() && providerErrors.isNotEmpty()) {
            throw PluginRepositoryException(
                stage = PluginRepositoryStage.PROVIDER_DOWNLOAD,
                failedUrl = manifestUrl,
                reason = providerErrors.first(),
            )
        }

        val partialWarning = if (providerErrors.isNotEmpty()) {
            "${providerErrors.size} provider(s) failed to download: ${providerErrors.first()}"
        } else {
            null
        }

        val repo = PluginRepositoryItem(
            manifestUrl = manifestUrl,
            name = manifest.name,
            description = manifest.description,
            version = manifest.version,
            iconUrl = null,
            format = PluginRepositoryFormat.NUVIO_JS,
            scraperCount = scrapers.size,
            totalProviderCount = scrapers.size,
            compatibleProviderCount = scrapers.size,
            unsupportedProviderCount = 0,
            lastUpdated = currentEpochMillis(),
            isRefreshing = false,
            errorMessage = partialWarning,
        )
        return repo to scrapers
    }

    private suspend fun fetchCncVerseRepository(
        manifestUrl: String,
        manifest: CncVerseManifest,
        previousScrapers: Map<String, PluginScraper>,
        storageProfileId: Int,
    ): Pair<PluginRepositoryItem, List<PluginScraper>> {
        val listErrors = mutableListOf<String>()
        val listEntries = mutableListOf<Pair<String, List<CncVerseProviderEntry>>>()

        manifest.pluginLists.forEach { rawListUrl ->
            val listUrl = PluginUrlNormalizer.resolveUrl(manifestUrl, rawListUrl)
            val listPayload = try {
                httpGetText(listUrl)
            } catch (error: Throwable) {
                val status = PluginUrlNormalizer.extractHttpStatusCode(error.message)
                val ex = PluginRepositoryException(
                    stage = PluginRepositoryStage.PLUGIN_LIST,
                    failedUrl = listUrl,
                    httpStatusCode = status,
                    reason = error.message ?: "Failed to fetch plugin list",
                    cause = error,
                )
                listErrors += ex.message ?: "Failed to fetch $listUrl"
                log.w(ex) { "CNCVerse plugin list fetch failed" }
                return@forEach
            }

            val entries = PluginFormatDetector.parseCncVersePluginList(listPayload, listUrl)
            listEntries += listUrl to entries
        }

        return buildCncVerseRepositoryResult(
            manifestUrl = manifestUrl,
            name = manifest.name,
            description = manifest.description,
            version = "v${manifest.manifestVersion}",
            iconUrl = manifest.iconUrl?.takeIf { it.isNotBlank() }?.let {
                PluginUrlNormalizer.resolveUrl(manifestUrl, it)
            },
            listEntries = listEntries,
            listErrors = listErrors,
            previousScrapers = previousScrapers,
            storageProfileId = storageProfileId,
        )
    }

    private suspend fun buildCncVerseRepositoryResult(
        manifestUrl: String,
        name: String,
        description: String?,
        version: String,
        iconUrl: String?,
        listEntries: List<Pair<String, List<CncVerseProviderEntry>>>,
        listErrors: List<String>,
        previousScrapers: Map<String, PluginScraper>,
        storageProfileId: Int,
    ): Pair<PluginRepositoryItem, List<PluginScraper>> {
        val providerErrors = mutableListOf<String>()
        val adaptedScrapers = LinkedHashMap<String, PluginScraper>()
        val cs3Supported = supportsCs3Plugins()

        listEntries.forEach { (listUrl, entries) ->
            entries.forEach { entry ->
                val resolvedDownloadUrl = if (entry.url.isNotBlank()) {
                    PluginUrlNormalizer.resolveUrl(listUrl, entry.url)
                } else {
                    ""
                }
                val ext = resolvedDownloadUrl.substringBefore("?").substringAfterLast('.', "").lowercase()
                val cleanName = entry.name.ifBlank { entry.internalName ?: "Unnamed Provider" }
                val cleanId = (entry.internalName ?: cleanName)
                    .lowercase()
                    .replace(Regex("[^a-z0-9_-]"), "_")
                val scraperId = "${manifestUrl.lowercase()}:cnc:$cleanId"

                var fetchedJsCode: String? = null
                var cs3Downloaded = false
                if ((ext == "js" || ext == "mjs") && resolvedDownloadUrl.isNotBlank()) {
                    try {
                        fetchedJsCode = httpGetText(resolvedDownloadUrl)
                    } catch (error: Throwable) {
                        val status = PluginUrlNormalizer.extractHttpStatusCode(error.message)
                        providerErrors += "$cleanName (HTTP ${status ?: "?"}): ${error.message}"
                    }
                } else if (ext == "cs3" && cs3Supported && resolvedDownloadUrl.isNotBlank()) {
                    cs3Downloaded = downloadCs3Plugin(scraperId, resolvedDownloadUrl) || hasCs3Plugin(scraperId)
                    if (!cs3Downloaded) {
                        providerErrors += "$cleanName: Failed to download .cs3 plugin"
                    }
                }

                val adapted = CncVerseProviderAdapter.adapt(
                    entry = entry,
                    repositoryUrl = manifestUrl,
                    resolvedDownloadUrl = resolvedDownloadUrl,
                    fetchedJsCode = fetchedJsCode,
                    previousScraper = previousScrapers[scraperId],
                    cs3Supported = cs3Supported,
                    cs3Downloaded = cs3Downloaded,
                )
                if (adapted.isCompatible && !adapted.isCs3Plugin && adapted.code.isNotBlank()) {
                    PluginStorage.saveScraperCode(
                        profileId = storageProfileId,
                        scraperId = adapted.id,
                        code = adapted.code,
                        overwrite = true,
                    )
                }
                adaptedScrapers[adapted.id] = adapted
            }
        }

        if (adaptedScrapers.isEmpty() && listErrors.isNotEmpty()) {
            throw PluginRepositoryException(
                stage = PluginRepositoryStage.PLUGIN_LIST,
                failedUrl = manifestUrl,
                reason = listErrors.first(),
            )
        }

        val allScrapers = adaptedScrapers.values.toList()
        val compatibleCount = allScrapers.count { it.isCompatible }
        val unsupportedCount = allScrapers.count { !it.isCompatible }
        val summaryErrors = (listErrors + providerErrors).takeIf { it.isNotEmpty() }?.joinToString("\n")

        val repo = PluginRepositoryItem(
            manifestUrl = manifestUrl,
            name = name,
            description = description,
            version = version,
            iconUrl = iconUrl,
            format = PluginRepositoryFormat.CNCVERSE,
            scraperCount = allScrapers.size,
            totalProviderCount = allScrapers.size,
            compatibleProviderCount = compatibleCount,
            unsupportedProviderCount = unsupportedCount,
            lastUpdated = currentEpochMillis(),
            isRefreshing = false,
            errorMessage = summaryErrors,
        )
        return repo to allScrapers
    }

    private fun PluginManifestScraper.isSupportedOnCurrentPlatform(): Boolean {
        val platform = currentPluginPlatform().lowercase()
        val supported = supportedPlatforms?.map { it.lowercase() }?.toSet().orEmpty()
        val disabled = disabledPlatforms?.map { it.lowercase() }?.toSet().orEmpty()
        if (supported.isNotEmpty() && platform !in supported) return false
        if (platform in disabled) return false
        return true
    }

    private fun shouldRefreshRepository(
        repository: PluginRepositoryItem,
        scrapers: List<PluginScraper>,
        nowEpochMs: Long,
    ): Boolean {
        if (isPluginRepositoryRefreshDue(repository.lastUpdated, nowEpochMs)) return true
        val repoScrapers = scrapers.filter { it.repositoryUrl == repository.manifestUrl }
        if (repoScrapers.size < repository.scraperCount) return true
        if (supportsCs3Plugins() && repoScrapers.any { it.isCs3Plugin && !it.isCompatible }) return true
        return false
    }

    private fun markRefreshing(manifestUrl: String) {
        _uiState.update { state ->
            state.copy(
                repositories = state.repositories.map { repo ->
                    if (repo.manifestUrl == manifestUrl) {
                        repo.copy(isRefreshing = true, errorMessage = null)
                    } else {
                        repo
                    }
                },
            )
        }
    }

    private fun pushToServer() {
        val authState = AuthRepository.state.value
        val profileId = currentProfileId
        val repos = _uiState.value.repositories.mapIndexed { index, repo ->
            PluginPushItem(
                url = repo.manifestUrl,
                name = repo.name,
                enabled = true,
                sortOrder = index,
            )
        }
        scope.launch {
            if (authState is AuthState.Authenticated && !authState.isAnonymous) {
                savePluginsToAuthMetadata(profileId, repos)
            }
            runCatching {
                val params = buildJsonObject {
                    put("p_profile_id", profileId)
                    put("p_plugins", json.encodeToJsonElement(repos))
                }
                SupabaseProvider.client.postgrest.rpc("sync_push_plugins", params)
            }.onFailure { error ->
                log.w(error) { "pushToServer remote RPC unavailable" }
            }
        }
    }

    private suspend fun savePluginsToAuthMetadata(profileId: Int, plugins: List<PluginPushItem>) {
        runCatching {
            val rows = plugins.map { PluginRow(url = it.url, name = it.name, enabled = it.enabled, sortOrder = it.sortOrder) }
            val encoded = json.encodeToString(rows)
            SupabaseProvider.client.auth.updateUser {
                data {
                    put("navplay_plugins_p$profileId", encoded)
                }
            }
        }.onFailure { error ->
            log.w(error) { "Unable to save plugins backup to userMetadata" }
        }
    }

    private suspend fun restorePluginsFromAuthMetadata(profileId: Int): List<PluginRow> = runCatching {
        val user = runCatching {
            SupabaseProvider.client.auth.retrieveUserForCurrentSession(false)
        }.getOrNull() ?: SupabaseProvider.client.auth.currentUserOrNull() ?: return emptyList()
        val raw = user.userMetadata?.get("navplay_plugins_p$profileId")?.jsonPrimitive?.content ?: return emptyList()
        json.decodeFromString<List<PluginRow>>(raw)
    }.getOrDefault(emptyList())

    private fun persist() {
        val snapshot = PluginPersistenceSnapshot(
            profileId = currentProfileId,
            generation = persistenceGeneration.value,
            revision = persistenceRevision.incrementAndGet(),
            state = _uiState.value,
        )
        val requiresCodeWrite = snapshot.state.scrapers.any { scraper ->
            scraper.isCompatible && !scraper.isCs3Plugin && !PluginStorage.hasScraperCode(snapshot.profileId, scraper.id)
        }
        if (requiresCodeWrite) {
            scope.launch { persist(snapshot) }
        } else {
            persist(snapshot)
        }
    }

    private fun persist(snapshot: PluginPersistenceSnapshot) {
        if (snapshot.generation != persistenceGeneration.value) return
        var cached = true
        snapshot.state.scrapers.filter { it.isCompatible && !it.isCs3Plugin }.forEach { scraper ->
            val scraperCached = PluginStorage.saveScraperCode(
                profileId = snapshot.profileId,
                scraperId = scraper.id,
                code = scraper.code,
                overwrite = false,
            )
            cached = scraperCached && cached
        }
        if (!cached || snapshot.generation != persistenceGeneration.value) {
            if (!cached) {
                log.w { "Failed to persist plugin scraper cache for profile ${snapshot.profileId}" }
            }
            return
        }

        synchronized(persistenceLock) {
            if (snapshot.generation != persistenceGeneration.value) return@synchronized
            val persistedRevision = persistedRevisionByProfile[snapshot.profileId] ?: Long.MIN_VALUE
            if (snapshot.revision < persistedRevision) return@synchronized
            val payload = snapshot.state.toStoredPluginsState()
            PluginStorage.saveState(snapshot.profileId, json.encodeToString(payload))
            persistedRevisionByProfile[snapshot.profileId] = snapshot.revision
        }
    }

    private fun loadStoredState(profileId: Int): StoredPluginsState? {
        val raw = PluginStorage.loadState(profileId)?.trim().orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            json.decodeFromString<StoredPluginsState>(raw)
        }.getOrNull()
    }

    private fun cancelActiveRefreshes() {
        activeRefreshJobs.values.forEach(Job::cancel)
        activeRefreshJobs.clear()
    }

    private fun ensureStateLoadedForProfile(profileId: Int) {
        if (initialized && currentProfileId == profileId) return

        if (currentProfileId != profileId) {
            cancelActiveRefreshes()
        }

        val preloaded = preloadedState.takeIf { currentProfileId == profileId }
        preloadedState = null
        currentProfileId = profileId
        val loadedState = preloaded ?: loadStateAsUiState(profileId)
        _uiState.value = loadedState.state
        initialized = true
        if (loadedState.requiresMigration) persist()
    }

    private fun loadStateAsUiState(profileId: Int): LoadedPluginState {
        val stored = loadStoredState(profileId)
        var requiresMigration = false
        val scrapers = stored?.scrapers
            ?.mapNotNull { storedScraper ->
                storedScraper.restorePluginScraper { scraperId ->
                    PluginStorage.loadScraperCode(profileId, scraperId)
                }?.also { restored ->
                    requiresMigration = requiresMigration || restored.requiresMigration
                }?.scraper
            }
            ?: emptyList()
        return LoadedPluginState(
            state = PluginsUiState(
                pluginsEnabled = stored?.pluginsEnabled ?: true,
                groupStreamsByRepository = stored?.groupStreamsByRepository ?: false,
                repositories = stored?.repositories
                    ?.map {
                        PluginRepositoryItem(
                            manifestUrl = it.manifestUrl,
                            name = it.name,
                            description = it.description,
                            version = it.version,
                            iconUrl = it.iconUrl,
                            format = it.format,
                            scraperCount = it.scraperCount,
                            totalProviderCount = it.totalProviderCount ?: it.scraperCount,
                            compatibleProviderCount = it.compatibleProviderCount ?: it.scraperCount,
                            unsupportedProviderCount = it.unsupportedProviderCount,
                            lastUpdated = it.lastUpdated,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                    ?: emptyList(),
                scrapers = scrapers,
            ),
            requiresMigration = requiresMigration,
        )
    }

    private fun dedupeManifestUrls(urls: List<String>): List<String> =
        urls.map(PluginUrlNormalizer::ensureNormalizedForDedupe).distinct()

    private fun normalizeManifestUrl(rawUrl: String): String =
        PluginUrlNormalizer.normalizeManifestUrl(rawUrl)

    private fun resolveEffectiveProfileId(profileId: Int): Int =
        effectiveProfileId(ProfileRepository.state.value.activeProfile, profileId)

    private fun effectiveProfileId(profile: NuvioProfile?, profileId: Int): Int =
        if (profile != null && !profile.id.isBlank() && profile.usesPrimaryPlugins) 1 else profileId
}
