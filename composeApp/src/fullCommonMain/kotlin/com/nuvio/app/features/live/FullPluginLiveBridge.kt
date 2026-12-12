package com.nuvio.app.features.live

import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.plugins.PluginRuntimeResult
import com.nuvio.app.features.plugins.PluginScraper
import com.nuvio.app.features.streams.StreamBehaviorHints
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamProxyHeaders
import com.nuvio.app.features.streams.toStreamItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

internal object FullPluginLiveBridge {
    private val liveTypes = setOf("live", "iptv", "tv", "channel", "channels", "sports", "sport")

    private fun PluginScraper.supportsLiveContent(): Boolean =
        isCompatible &&
            enabled &&
            !isCs3Plugin &&
            supportedTypes.any { it.trim().lowercase() in liveTypes }

    suspend fun collectJsLiveEntries(): List<LiveRawEntry> = coroutineScope {
        PluginRepository.initialize()
        val state = PluginRepository.uiState.value
        if (!state.pluginsEnabled) return@coroutineScope emptyList()

        val liveScrapers = state.scrapers.filter { it.supportsLiveContent() }
        if (liveScrapers.isEmpty()) return@coroutineScope emptyList()

        liveScrapers.map { scraper ->
            async {
                val results = withTimeoutOrNull(12_000L) {
                    PluginRepository.executeScraper(
                        scraper = scraper,
                        tmdbId = "live",
                        mediaType = scraper.supportedTypes.firstOrNull { it.lowercase() in liveTypes } ?: "live",
                        season = null,
                        episode = null,
                    ).getOrNull()
                }.orEmpty()

                results.mapNotNull { result ->
                    result.toLiveRawEntry(scraper)
                }
            }
        }.awaitAll().flatten()
    }

    suspend fun resolveJsLiveStreams(source: LiveSourceRef): List<StreamItem> {
        val scraperId = source.scraperId ?: return emptyList()
        val scraper = PluginRepository.uiState.value.scrapers.firstOrNull { it.id == scraperId }
            ?: return emptyList()

        if (!source.streamUrl.isNullOrBlank()) {
            return listOf(
                StreamItem(
                    addonId = "plugin:${scraper.id}",
                    addonName = scraper.name,
                    title = source.contentId,
                    name = scraper.name,
                    url = source.streamUrl,
                    behaviorHints = StreamBehaviorHints(
                        proxyHeaders = source.headers?.takeIf { it.isNotEmpty() }?.let {
                            StreamProxyHeaders(request = it)
                        },
                    ),
                ),
            )
        }

        val results = withTimeoutOrNull(20_000L) {
            PluginRepository.executeScraper(
                scraper = scraper,
                tmdbId = source.contentId,
                mediaType = source.contentType,
                season = null,
                episode = null,
            ).getOrNull()
        }.orEmpty()

        return results.map { it.toStreamItem(scraper = scraper) }
    }

    private fun PluginRuntimeResult.toLiveRawEntry(scraper: PluginScraper): LiveRawEntry? {
        val cleanUrl = url.trim().takeIf { it.isNotBlank() } ?: return null
        val displayTitle = (name?.takeIf { it.isNotBlank() } ?: title).trim()
        if (displayTitle.isBlank()) return null

        return LiveRawEntry(
            title = displayTitle,
            description = provider ?: scraper.description,
            logoUrl = scraper.logo,
            posterUrl = scraper.logo,
            genres = scraper.supportedTypes,
            catalogType = scraper.supportedTypes.firstOrNull() ?: "live",
            catalogId = scraper.id,
            catalogName = scraper.name,
            addonDescription = scraper.description,
            language = language ?: scraper.contentLanguage.firstOrNull(),
            source = LiveSourceRef(
                id = "${scraper.id}:$cleanUrl",
                addonId = "plugin:${scraper.id}",
                addonName = scraper.name,
                sourceKind = LiveSourceKind.JAVASCRIPT,
                scraperId = scraper.id,
                contentType = scraper.supportedTypes.firstOrNull() ?: "live",
                contentId = displayTitle,
                streamUrl = cleanUrl,
                headers = headers,
                language = language ?: scraper.contentLanguage.firstOrNull(),
            ),
        )
    }
}
