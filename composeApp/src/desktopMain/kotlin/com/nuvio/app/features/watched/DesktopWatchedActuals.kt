package com.nuvio.app.features.watched

import com.nuvio.app.core.storage.DesktopStorageSupport

actual object WatchedClock {
    actual fun nowEpochMs(): Long = System.currentTimeMillis()
}

actual object WatchedStorage {
    actual fun loadPayload(profileId: Int): String? = DesktopStorageSupport.loadPayload("nuvio_watched_p$profileId")
    actual fun savePayload(profileId: Int, payload: String) = DesktopStorageSupport.savePayload("nuvio_watched_p$profileId", payload)
}
