package com.nuvio.app.features.live

import com.lagradost.cloudstream3.LiveSearchResponse
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.plugins.PluginScraper
import com.nuvio.app.features.plugins.cloudstream.CloudStreamExtensionLoader
import com.nuvio.app.features.streams.StreamBehaviorHints
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamProxyHeaders
import com.nuvio.app.features.streams.StreamSubtitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Collections

internal object CloudStreamLiveBridge {
    private val liveTypeStrings = setOf("live", "iptv", "tv", "channel", "channels", "sports", "sport")

    private fun PluginScraper.isLiveCs3Candidate(): Boolean =
        isCompatible &&
            enabled &&
            isCs3Plugin &&
            (
                supportedTypes.any { it.trim().lowercase() in liveTypeStrings } ||
                    name.contains("iptv", ignoreCase = true) ||
                    name.contains("live", ignoreCase = true) ||
                    name.contains("sport", ignoreCase = true) ||
                    description.contains("iptv", ignoreCase = true) ||
                    description.contains("live tv", ignoreCase = true)
                )

    suspend fun collectCs3LiveEntries(): List<LiveRawEntry> = withContext(Dispatchers.IO) {
        val state = PluginRepository.uiState.value
        if (!state.pluginsEnabled) return@withContext emptyList()

        val candidates = state.scrapers.filter { it.isLiveCs3Candidate() }
        if (candidates.isEmpty()) return@withContext emptyList()

        coroutineScope {
            candidates.map { scraper ->
                async {
                    withTimeoutOrNull(15_000L) {
                        fetchScraperLiveEntries(scraper)
                    }.orEmpty()
                }
            }.awaitAll().flatten()
        }
    }

    private suspend fun fetchScraperLiveEntries(scraper: PluginScraper): List<LiveRawEntry> {
        if (!CloudStreamExtensionLoader.hasExtension(scraper.id)) {
            val sourceUrl = scraper.sourceUrl ?: return emptyList()
            if (!CloudStreamExtensionLoader.downloadExtension(scraper.id, sourceUrl)) return emptyList()
        }
        CloudStreamExtensionLoader.ensureExtractorsLoaded(scraper.id)
        val api: MainAPI = CloudStreamExtensionLoader.getApi(scraper.id) ?: return emptyList()

        val supportsLive = TvType.Live in api.supportedTypes ||
            scraper.supportedTypes.any { it.trim().lowercase() in liveTypeStrings }
        if (!supportsLive) return emptyList()

        val mainPages = api.mainPage
        val collected = mutableListOf<LiveRawEntry>()

        if (mainPages.isNotEmpty()) {
            for (page in mainPages.take(6)) {
                val response = runCatching {
                    api.getMainPage(
                        1,
                        MainPageRequest(
                            name = page.name,
                            data = page.data,
                            horizontalImages = page.horizontalImages,
                        ),
                    )
                }.getOrNull() ?: continue

                response.items.forEach { homeList ->
                    homeList.list.forEach { item ->
                        val itemType = item.type
                        val isLiveItem = itemType == TvType.Live ||
                            item is LiveSearchResponse ||
                            homeList.name.contains("live", ignoreCase = true) ||
                            homeList.name.contains("iptv", ignoreCase = true) ||
                            homeList.name.contains("sport", ignoreCase = true) ||
                            homeList.name.contains("channel", ignoreCase = true) ||
                            homeList.name.contains("match", ignoreCase = true) ||
                            TvType.Live in api.supportedTypes

                        if (isLiveItem && item.name.isNotBlank() && item.url.isNotBlank()) {
                            collected += LiveRawEntry(
                                title = item.name.trim(),
                                description = homeList.name.takeIf { it.isNotBlank() },
                                logoUrl = item.posterUrl,
                                posterUrl = item.posterUrl,
                                genres = listOfNotNull(itemType?.name, homeList.name.takeIf { it.isNotBlank() }),
                                catalogType = itemType?.name?.lowercase() ?: "live",
                                catalogId = page.data,
                                catalogName = homeList.name.ifBlank { page.name },
                                addonDescription = scraper.description,
                                language = api.lang.takeIf { it.isNotBlank() } ?: scraper.contentLanguage.firstOrNull(),
                                source = LiveSourceRef(
                                    id = "${scraper.id}:${item.url}",
                                    addonId = "plugin:${scraper.id}",
                                    addonName = scraper.name,
                                    sourceKind = LiveSourceKind.CLOUDSTREAM,
                                    scraperId = scraper.id,
                                    contentType = "live",
                                    contentId = item.url,
                                    language = api.lang.takeIf { it.isNotBlank() } ?: scraper.contentLanguage.firstOrNull(),
                                ),
                            )
                        }
                    }
                }
            }
        }
        return collected
    }

    suspend fun resolveLiveStreams(source: LiveSourceRef): List<StreamItem> = withContext(Dispatchers.IO) {
        val scraperId = source.scraperId ?: return@withContext emptyList()
        CloudStreamExtensionLoader.ensureExtractorsLoaded(scraperId)
        val api = CloudStreamExtensionLoader.getApi(scraperId) ?: return@withContext emptyList()

        val loadResponse = runCatching { api.load(source.contentId) }.getOrNull()
        val data = when (loadResponse) {
            is LiveStreamLoadResponse -> loadResponse.dataUrl
            is MovieLoadResponse -> loadResponse.dataUrl
            is TvSeriesLoadResponse -> loadResponse.episodes.firstOrNull()?.data
            else -> source.contentId
        } ?: source.contentId

        val links = Collections.synchronizedList(mutableListOf<ExtractorLink>())
        val subtitles = Collections.synchronizedList(mutableListOf<SubtitleFile>())

        withTimeoutOrNull(30_000L) {
            runCatching {
                api.loadLinks(
                    data = data,
                    isCasting = false,
                    subtitleCallback = { subtitles.add(it) },
                    callback = { links.add(it) },
                )
            }
        }

        val mappedSubtitles = subtitles.mapNotNull { sub ->
            val subUrl = sub.url.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val lang = sub.lang.takeIf { it.isNotBlank() } ?: "Unknown"
            StreamSubtitle(
                url = subUrl,
                language = lang,
                name = lang,
            )
        }

        links.filter { it.url.startsWith("http://") || it.url.startsWith("https://") }
            .map { link ->
                val allHeaders = buildMap {
                    putAll(link.headers)
                    if (link.referer.isNotBlank()) put("Referer", link.referer)
                }
                val streamType = when (link.type) {
                    ExtractorLinkType.M3U8 -> "hls"
                    ExtractorLinkType.DASH -> "dash"
                    else -> null
                }
                StreamItem(
                    addonId = source.addonId,
                    addonName = source.addonName,
                    title = link.name.ifBlank { source.contentId },
                    name = link.source.ifBlank { api.name },
                    url = link.url,
                    streamType = streamType,
                    behaviorHints = StreamBehaviorHints(
                        proxyHeaders = allHeaders.takeIf { it.isNotEmpty() }?.let {
                            StreamProxyHeaders(request = it)
                        },
                    ),
                    externalSubtitles = mappedSubtitles,
                )
            }
    }
}
