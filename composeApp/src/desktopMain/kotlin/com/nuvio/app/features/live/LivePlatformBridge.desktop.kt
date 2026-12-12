package com.nuvio.app.features.live

import com.nuvio.app.features.streams.StreamItem

internal actual object LivePlatformBridge {
    actual suspend fun collectPluginLiveEntries(): List<LiveRawEntry> = emptyList()
    actual suspend fun resolvePluginLiveStreams(source: LiveSourceRef): List<StreamItem> = emptyList()
}
