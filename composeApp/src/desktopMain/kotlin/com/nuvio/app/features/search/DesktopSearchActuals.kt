package com.nuvio.app.features.search

import com.nuvio.app.core.storage.DesktopStorageSupport

private const val DISCOVER_STORE = "nuvio_discover_selection"
private const val HISTORY_STORE = "nuvio_search_history"

internal actual object DiscoverSelectionStorage {
    actual fun loadCatalogKey(): String? = DesktopStorageSupport.getString(DISCOVER_STORE, "catalog_key")
    actual fun saveCatalogKey(catalogKey: String) = DesktopStorageSupport.putString(DISCOVER_STORE, "catalog_key", catalogKey)
}

internal actual object SearchHistoryStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload(HISTORY_STORE)
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload(HISTORY_STORE, payload)
    actual fun loadEnabled(): Boolean? = DesktopStorageSupport.getString(HISTORY_STORE, "enabled")?.toBooleanStrictOrNull()
    actual fun saveEnabled(enabled: Boolean) = DesktopStorageSupport.putBoolean(HISTORY_STORE, "enabled", enabled)
}
