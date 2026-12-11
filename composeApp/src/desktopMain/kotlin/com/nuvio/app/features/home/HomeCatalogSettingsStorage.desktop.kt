package com.nuvio.app.features.home

import com.nuvio.app.core.storage.DesktopStorageSupport

internal actual object HomeCatalogSettingsStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_home_catalog_settings")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_home_catalog_settings", payload)
}
