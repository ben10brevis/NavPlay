package com.nuvio.app.features.live

import com.nuvio.app.features.streams.StreamItem

internal actual object LivePlatformBridge {
    actual suspend fun collectPluginLiveEntries(): List<LiveRawEntry> =
        FullPluginLiveBridge.collectJsLiveEntries() + CloudStreamLiveBridge.collectCs3LiveEntries()

    actual suspend fun resolvePluginLiveStreams(source: LiveSourceRef): List<StreamItem> =
        when (source.sourceKind) {
            LiveSourceKind.CLOUDSTREAM -> CloudStreamLiveBridge.resolveLiveStreams(source)
            LiveSourceKind.JAVASCRIPT -> FullPluginLiveBridge.resolveJsLiveStreams(source)
            LiveSourceKind.STREMIO -> emptyList()
        }
}
