package com.nuvio.app.features.details

import com.nuvio.app.core.storage.DesktopStorageSupport

internal actual object MetaScreenSettingsStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_meta_screen_settings")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_meta_screen_settings", payload)
}

internal actual object SeasonViewModeStorage {
    actual fun load(): SeasonViewMode? {
        val raw = DesktopStorageSupport.loadPayload("nuvio_season_view_mode") ?: return null
        return runCatching { SeasonViewMode.valueOf(raw.trim()) }.getOrNull()
    }

    actual fun save(mode: SeasonViewMode) =
        DesktopStorageSupport.savePayload("nuvio_season_view_mode", mode.name)
}
