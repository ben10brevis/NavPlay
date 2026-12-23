package com.nuvio.app.features.streams

internal expect object StreamPreconnect {
    fun preconnect(urls: List<String>)
}
