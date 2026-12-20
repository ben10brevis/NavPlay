package com.nuvio.tv.core.streams

import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamBehaviorHints
import com.nuvio.tv.domain.model.StreamDebridCacheState
import com.nuvio.tv.domain.model.StreamDebridCacheStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamSourceSorterTest {

    private fun makeStream(
        name: String,
        url: String? = "https://example.com/video.mkv",
        infoHash: String? = null,
        sizeBytes: Long? = null,
        cacheState: StreamDebridCacheState? = null,
        addonName: String = "TestAddon"
    ): Stream = Stream(
        name = name,
        title = name,
        description = null,
        url = url,
        ytId = null,
        infoHash = infoHash,
        fileIdx = null,
        externalUrl = null,
        behaviorHints = StreamBehaviorHints(
            notWebReady = null,
            bingeGroup = null,
            countryWhitelist = null,
            proxyHeaders = null,
            videoSize = sizeBytes
        ),
        addonName = addonName,
        addonLogo = null,
        debridCacheStatus = cacheState?.let {
            StreamDebridCacheStatus(
                providerId = "rd",
                providerName = "Real-Debrid",
                state = it
            )
        }
    )

    @Test
    fun `smart sort prioritizes cached and higher resolution streams`() {
        val uncached4k = makeStream(
            name = "Movie.2160p.REMUX.DV",
            url = null,
            infoHash = "0123456789abcdef0123456789abcdef01234567",
            sizeBytes = 40_000_000_000L,
            cacheState = StreamDebridCacheState.NOT_CACHED
        )
        val cached1080 = makeStream(
            name = "Movie.1080p.WEB-DL",
            sizeBytes = 4_000_000_000L,
            cacheState = StreamDebridCacheState.CACHED
        )
        val cached4kDv = makeStream(
            name = "Movie.2160p.BluRay.DV.Atmos",
            sizeBytes = 25_000_000_000L,
            cacheState = StreamDebridCacheState.CACHED
        )

        val sorted = StreamSourceSorter.sortAndFilter(
            streams = listOf(uncached4k, cached1080, cached4kDv),
            sortMode = StreamSortMode.SMART,
            quickFilter = StreamQuickFilter.ALL
        )

        assertEquals(listOf(cached4kDv, cached1080, uncached4k), sorted)
    }

    @Test
    fun `quick filters isolate 4k, hdr, and cached streams`() {
        val cached4kDv = makeStream(
            name = "Show.2160p.WEB-DL.DV",
            sizeBytes = 8_000_000_000L,
            cacheState = StreamDebridCacheState.CACHED
        )
        val cached1080 = makeStream(
            name = "Show.1080p.WEB-DL",
            sizeBytes = 2_000_000_000L,
            cacheState = StreamDebridCacheState.CACHED
        )
        val uncached4k = makeStream(
            name = "Show.2160p.BluRay",
            url = null,
            infoHash = "0123456789abcdef0123456789abcdef01234567",
            cacheState = StreamDebridCacheState.NOT_CACHED
        )

        val all = listOf(cached4kDv, cached1080, uncached4k)

        assertEquals(
            listOf(cached4kDv, cached1080),
            StreamSourceSorter.sortAndFilter(all, StreamSortMode.SMART, StreamQuickFilter.CACHED_ONLY)
        )
        assertEquals(
            listOf(cached4kDv, uncached4k),
            StreamSourceSorter.sortAndFilter(all, StreamSortMode.SMART, StreamQuickFilter.UHD_4K)
        )
        assertEquals(
            listOf(cached4kDv),
            StreamSourceSorter.sortAndFilter(all, StreamSortMode.SMART, StreamQuickFilter.HDR_DV)
        )
    }
}
