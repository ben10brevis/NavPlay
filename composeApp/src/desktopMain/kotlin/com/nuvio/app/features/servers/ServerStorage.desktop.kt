package com.nuvio.app.features.servers

import com.nuvio.app.core.storage.DesktopStorageSupport

private const val STORE = "nuvio_servers"

internal actual object ServerStorage {
    actual fun read(key: String): String? = DesktopStorageSupport.getString(STORE, key)
    actual fun write(key: String, value: String?) = DesktopStorageSupport.putString(STORE, key, value)
    actual fun clear() {
        DesktopStorageSupport.updateProperties(STORE) { it.clear() }
    }
}
