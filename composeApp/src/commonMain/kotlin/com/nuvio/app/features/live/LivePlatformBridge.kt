package com.nuvio.app.features.live

import com.nuvio.app.features.streams.StreamItem

internal expect object LivePlatformBridge {
    suspend fun collectPluginLiveEntries(): List<LiveRawEntry>
    suspend fun resolvePluginLiveStreams(source: LiveSourceRef): List<StreamItem>
}
