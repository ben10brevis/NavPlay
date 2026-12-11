package com.nuvio.app.core.poster

import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val STORE = "nuvio_custom_poster_url"
private val json = Json { ignoreUnknownKeys = true }

internal actual object CustomPosterUrlStorage {
    actual fun loadPattern(): String? = DesktopStorageSupport.getString(STORE, "pattern")

    actual fun savePattern(pattern: String?) {
        DesktopStorageSupport.putString(STORE, "pattern", pattern)
    }

    actual fun loadEnabledScreens(): Set<String>? {
        val raw = DesktopStorageSupport.getString(STORE, "enabled_screens") ?: return null
        return runCatching { json.decodeFromString<Set<String>>(raw) }.getOrNull()
    }

    actual fun saveEnabledScreens(keys: Set<String>?) {
        val encoded = keys?.let { json.encodeToString(it) }
        DesktopStorageSupport.putString(STORE, "enabled_screens", encoded)
    }
}
