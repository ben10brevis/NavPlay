package com.nuvio.app.features.collection

import com.nuvio.app.core.storage.DesktopStorageSupport

internal actual object CollectionMobileSettingsStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_collection_mobile_settings")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_collection_mobile_settings", payload)
}

internal actual object CollectionStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_collections")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_collections", payload)
}
