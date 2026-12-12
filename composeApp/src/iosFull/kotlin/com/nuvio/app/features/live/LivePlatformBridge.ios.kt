package com.nuvio.app.features.live

import com.nuvio.app.features.streams.StreamItem

internal actual object LivePlatformBridge {
    actual suspend fun collectPluginLiveEntries(): List<LiveRawEntry> =
        FullPluginLiveBridge.collectJsLiveEntries()

    actual suspend fun resolvePluginLiveStreams(source: LiveSourceRef): List<StreamItem> =
        when (source.sourceKind) {
            LiveSourceKind.JAVASCRIPT -> FullPluginLiveBridge.resolveJsLiveStreams(source)
            LiveSourceKind.CLOUDSTREAM, LiveSourceKind.STREMIO -> emptyList()
        }
}
