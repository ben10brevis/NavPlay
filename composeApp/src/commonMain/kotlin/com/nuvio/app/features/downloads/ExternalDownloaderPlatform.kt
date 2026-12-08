package com.nuvio.app.features.downloads

internal expect object ExternalDownloaderPlatform {
    fun openInExternalDownloader(
        url: String,
        fileName: String,
        headers: Map<String, String> = emptyMap(),
    ): Boolean
}
