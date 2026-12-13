package com.nuvio.app.core.ui.appearance

import com.nuvio.app.core.storage.DesktopStorageSupport

internal actual object AppearanceSettingsStorage {
    actual fun loadPayload(profileId: Int): String? =
        DesktopStorageSupport.loadPayload("nuvio_appearance_p$profileId")

    actual fun savePayload(payload: String, profileId: Int) {
        DesktopStorageSupport.savePayload("nuvio_appearance_p$profileId", payload)
    }

    actual fun clearPayload(profileId: Int) {
        DesktopStorageSupport.savePayload("nuvio_appearance_p$profileId", null)
    }
}
