package com.nuvio.app.features.live

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiveAggregationTest {
    private fun source(
        addonName: String,
        kind: LiveSourceKind = LiveSourceKind.STREMIO,
        contentId: String = "id1",
        language: String? = null,
        country: String? = null,
    ) = LiveSourceRef(
        id = "$addonName:$contentId",
        addonId = addonName.lowercase(),
        addonName = addonName,
        sourceKind = kind,
        contentType = "tv",
        contentId = contentId,
        language = language,
        country = country,
    )

    @Test
    fun categorizerSeparatesIptvSportsChannelsLiveEventsUpcomingAndNews() {
        val iptv = LiveRawEntry(
            title = "[IN] Star Plus HD",
            catalogType = "tv",
            catalogName = "Indian Channels",
            source = source("Addon A"),
        )
        assertEquals(LiveCategory.IPTV, LiveCategorizer.categorize(iptv))
        assertEquals("IN", LiveCategorizer.inferCountry(iptv))

        val sportsChannel = LiveRawEntry(
            title = "Sky Sports Premier League FHD",
            catalogType = "tv",
            catalogName = "UK Sports",
            source = source("Addon A"),
        )
        assertEquals(LiveCategory.SPORTS_CHANNELS, LiveCategorizer.categorize(sportsChannel))

        val liveEvent = LiveRawEntry(
            title = "India vs Australia - 1st T20",
            catalogType = "sports",
            catalogName = "Live Cricket",
            source = source("Addon B", LiveSourceKind.JAVASCRIPT),
        )
        assertEquals(LiveCategory.LIVE_SPORTS, LiveCategorizer.categorize(liveEvent))

        val upcoming = LiveRawEntry(
            title = "Real Madrid vs Barcelona",
            releaseInfo = "Upcoming • Tomorrow 20:00",
            catalogType = "sports",
            catalogName = "Football Fixtures",
            isUpcomingHint = true,
            source = source("Addon C", LiveSourceKind.CLOUDSTREAM),
        )
        assertEquals(LiveCategory.UPCOMING, LiveCategorizer.categorize(upcoming))

        val news = LiveRawEntry(
            title = "BBC World News",
            catalogType = "tv",
            catalogName = "News",
            source = source("Addon A"),
        )
        assertEquals(LiveCategory.NEWS_AND_OTHERS, LiveCategorizer.categorize(news))
    }

    @Test
    fun deduplicatorCombinesDuplicateChannelsAcrossAddonsAndPreservesSources() {
        val entries = listOf(
            LiveRawEntry(
                title = "[UK] Sky Sports Main Event HD",
                logoUrl = "https://example.com/sky.png",
                catalogType = "tv",
                source = source("IPTV Addon 1", LiveSourceKind.STREMIO, "ch1", language = "en", country = "UK"),
            ),
            LiveRawEntry(
                title = "Sky Sports Main Event FHD 1080p",
                catalogType = "tv",
                source = source("JS Sports", LiveSourceKind.JAVASCRIPT, "ch2", language = "en"),
            ),
        )

        val aggregated = LiveDeduplicator.aggregate(entries)
        assertEquals(1, aggregated.size)
        val item = aggregated.first()
        assertEquals(LiveCategory.SPORTS_CHANNELS, item.category)
        assertEquals(2, item.sources.size)
        assertTrue(item.sources.any { it.addonName == "IPTV Addon 1" })
        assertTrue(item.sources.any { it.addonName == "JS Sports" })
        assertEquals("https://example.com/sky.png", item.logoUrl)
        assertEquals("UK", item.country)
    }
}
