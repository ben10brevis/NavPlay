package com.nuvio.app.features.notifications

import com.nuvio.app.core.storage.DesktopStorageSupport

internal actual object EpisodeReleaseNotificationPlatform {
    actual suspend fun notificationsAuthorized(): Boolean = false
    actual suspend fun requestAuthorization(): Boolean = false
    actual suspend fun scheduleEpisodeReleaseNotifications(requests: List<EpisodeReleaseNotificationRequest>) = Unit
    actual suspend fun clearScheduledEpisodeReleaseNotifications() = Unit
}

internal actual object EpisodeReleaseNotificationsStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_ep_notif_payload")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_ep_notif_payload", payload)
}
