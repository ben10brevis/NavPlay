package com.nuvio.app.features.streams

import com.nuvio.app.features.player.PlayerPlaybackNetworking

internal actual object StreamPreconnect {
    actual fun preconnect(urls: List<String>) {
        PlayerPlaybackNetworking.preconnectUrls(urls)
    }
}
