package com.nuvio.app.features.downloads

internal expect object DownloadsLiveStatusPlatform {
    fun onItemsChanged(items: List<DownloadItem>)
    fun canPostPromotedNotifications(): Boolean
    fun openPromotedNotificationSettings()
}
