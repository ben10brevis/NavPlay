package com.nuvio.tv.core.streams

import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamDebridCacheState

enum class StreamSortMode(val label: String) {
    SMART("Best"),
    QUALITY("Quality"),
    FASTEST("Fastest"),
    SIZE_DESC("Largest"),
    SIZE_ASC("Smallest"),
    PROVIDER("Provider")
}

enum class StreamQuickFilter(val label: String) {
    ALL("All"),
    CACHED_ONLY("Instant"),
    UHD_4K("4K"),
    FHD_1080P("1080p"),
    HDR_DV("HDR / DV")
}

internal object StreamSourceSorter {

    private data class ScoredStream(
        val stream: Stream,
        val originalIndex: Int,
        val facts: StreamRankingFacts,
        val readinessRank: Int,
        val isInstantPlayable: Boolean,
        val qualityTierRank: Int,
        val visualBonus: Int,
        val audioBonus: Int,
        val sizeBytes: Long
    )

    fun sortAndFilter(
        streams: List<Stream>,
        sortMode: StreamSortMode,
        quickFilter: StreamQuickFilter
    ): List<Stream> {
        if (streams.isEmpty()) return streams

        val scored = streams.mapIndexed { index, stream -> scoreStream(stream, index) }

        val filtered = when (quickFilter) {
            StreamQuickFilter.ALL -> scored
            StreamQuickFilter.CACHED_ONLY -> scored.filter { it.isInstantPlayable }
            StreamQuickFilter.UHD_4K -> scored.filter { it.facts.resolution >= 2160 }
            StreamQuickFilter.FHD_1080P -> scored.filter { it.facts.resolution in 1080..1439 }
            StreamQuickFilter.HDR_DV -> scored.filter { it.visualBonus > 0 }
        }

        if (sortMode == StreamSortMode.PROVIDER) {
            return filtered.map { it.stream }
        }

        val comparator = when (sortMode) {
            StreamSortMode.SMART -> compareByDescending<ScoredStream> { it.readinessRank }
                .thenByDescending { it.facts.resolution }
                .thenByDescending { it.qualityTierRank }
                .thenByDescending { it.visualBonus + it.audioBonus }
                .thenByDescending { it.sizeBytes }
                .thenBy { it.originalIndex }

            StreamSortMode.QUALITY -> compareByDescending<ScoredStream> { it.facts.resolution }
                .thenByDescending { it.qualityTierRank }
                .thenByDescending { it.visualBonus + it.audioBonus }
                .thenByDescending { it.readinessRank }
                .thenByDescending { it.sizeBytes }
                .thenBy { it.originalIndex }

            StreamSortMode.FASTEST -> compareByDescending<ScoredStream> { it.readinessRank }
                .thenByDescending { if (it.facts.resolution >= 1080) 1 else 0 }
                .thenBy { if (it.sizeBytes > 0L) it.sizeBytes else Long.MAX_VALUE }
                .thenByDescending { it.facts.resolution }
                .thenBy { it.originalIndex }

            StreamSortMode.SIZE_DESC -> compareByDescending<ScoredStream> { it.sizeBytes }
                .thenByDescending { it.readinessRank }
                .thenByDescending { it.facts.resolution }
                .thenBy { it.originalIndex }

            StreamSortMode.SIZE_ASC -> compareBy<ScoredStream> { if (it.sizeBytes > 0L) it.sizeBytes else Long.MAX_VALUE }
                .thenByDescending { it.readinessRank }
                .thenByDescending { it.facts.resolution }
                .thenBy { it.originalIndex }

            StreamSortMode.PROVIDER -> compareBy { it.originalIndex }
        }

        return filtered.sortedWith(comparator).map { it.stream }
    }

    private fun scoreStream(stream: Stream, index: Int): ScoredStream {
        val rawTitle = buildString {
            stream.name?.let { append(it).append(' ') }
            stream.title?.let { append(it).append(' ') }
            stream.description?.let { append(it).append(' ') }
            stream.behaviorHints?.filename?.let { append(it).append(' ') }
            stream.quality?.let { append(it) }
        }
        val sizeBytes = stream.behaviorHints?.videoSize
            ?: stream.clientResolve?.stream?.raw?.size
            ?: stream.clientResolve?.stream?.raw?.folderSize
            ?: 0L

        val parsedFacts = StreamRankingFacts.parse(rawTitle)

        val effectiveResolution = if (parsedFacts.resolution > 0) {
            parsedFacts.resolution
        } else {
            parseQualityValueResolution(stream.qualityValue, stream.quality)
        }

        val facts = if (effectiveResolution != parsedFacts.resolution) {
            parsedFacts.copy(resolution = effectiveResolution)
        } else {
            parsedFacts
        }

        val cacheState = stream.debridCacheStatus?.state
        val hasDirectHttp = !stream.getStreamUrl().isNullOrBlank() && !stream.isTorrent() && !stream.isExternal()
        val badgeNames = stream.badges.map { it.name.uppercase() }
        val isExplicitlyCached = cacheState == StreamDebridCacheState.CACHED ||
            stream.isDirectDebrid() ||
            stream.debridResolved ||
            stream.serverTarget != null ||
            badgeNames.any { it.contains("CACHED") || it == "RD+" || it == "AD+" || it == "PM+" || it == "TB+" }

        val isNotCached = cacheState == StreamDebridCacheState.NOT_CACHED

        val isInstantPlayable = !isNotCached && (
            isExplicitlyCached ||
                hasDirectHttp ||
                stream.isUsenet()
            )

        val readinessRank = when {
            isNotCached -> 0
            stream.isExternal() -> 0
            isExplicitlyCached -> 4
            hasDirectHttp -> 3
            stream.isUsenet() -> 2
            stream.isTorrent() -> 1
            else -> 1
        }

        val qualityTierRank = when (facts.quality) {
            StreamReleaseQuality.REMUX -> 7
            StreamReleaseQuality.BLURAY -> 6
            StreamReleaseQuality.WEB_DL -> 5
            StreamReleaseQuality.WEBRIP -> 4
            StreamReleaseQuality.HDTV -> 3
            StreamReleaseQuality.DVD -> 2
            StreamReleaseQuality.UNKNOWN -> 1
            StreamReleaseQuality.CAM -> 0
        }

        val visualBonus = when {
            "DV" in facts.visual -> 4
            "HDR10+" in facts.visual -> 3
            "HDR10" in facts.visual || "HDR" in facts.visual -> 2
            badgeNames.any { it.contains("DV") || it.contains("DOLBY VISION") || it.contains("HDR") } -> 2
            else -> 0
        }

        val audioBonus = when {
            "ATMOS" in facts.audio || "TRUEHD" in facts.audio -> 2
            "DTS-HD" in facts.audio || "DD+" in facts.audio -> 1
            else -> 0
        }

        val effectiveSize = facts.sizeBytes ?: 0L
        return ScoredStream(
            stream = stream,
            originalIndex = index,
            facts = facts,
            readinessRank = readinessRank,
            isInstantPlayable = isInstantPlayable,
            qualityTierRank = qualityTierRank,
            visualBonus = visualBonus,
            audioBonus = audioBonus,
            sizeBytes = if (effectiveSize > 0L) effectiveSize else sizeBytes
        )
    }

    private fun parseQualityValueResolution(qualityValue: Int, qualityText: String?): Int {
        if (qualityValue >= 2160) return 2160
        if (qualityValue >= 1440) return 1440
        if (qualityValue >= 1080) return 1080
        if (qualityValue >= 720) return 720
        if (qualityValue >= 480) return 480
        val q = qualityText?.lowercase().orEmpty()
        return when {
            "2160" in q || "4k" in q || "uhd" in q -> 2160
            "1440" in q || "2k" in q -> 1440
            "1080" in q || "fhd" in q -> 1080
            "720" in q || "hd" in q -> 720
            "480" in q || "sd" in q -> 480
            else -> 0
        }
    }
}
