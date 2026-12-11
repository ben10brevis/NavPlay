package com.nuvio.app.features.library

import com.nuvio.app.core.storage.DesktopStorageSupport

actual object LibraryClock {
    actual fun nowEpochMs(): Long = System.currentTimeMillis()
}

internal actual object LibraryDisplaySettingsStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_library_display_settings")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_library_display_settings", payload)
}

internal actual object LibraryStorage {
    actual fun loadPayload(profileId: Int): String? = DesktopStorageSupport.loadPayload("nuvio_library_p$profileId")
    actual fun savePayload(profileId: Int, payload: String) = DesktopStorageSupport.savePayload("nuvio_library_p$profileId", payload)
}
