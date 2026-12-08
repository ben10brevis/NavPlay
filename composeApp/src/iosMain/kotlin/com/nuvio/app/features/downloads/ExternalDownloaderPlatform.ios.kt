package com.nuvio.app.features.downloads

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

internal actual object ExternalDownloaderPlatform {
    actual fun openInExternalDownloader(
        url: String,
        fileName: String,
        headers: Map<String, String>,
    ): Boolean {
        val nsUrl = NSURL.URLWithString(url) ?: return false
        return UIApplication.sharedApplication.openURL(nsUrl)
    }
}
