package com.nuvio.app.features.trakt

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val COMMENTS_STORE = "nuvio_trakt_comments"
private const val SETTINGS_STORE = "nuvio_trakt_settings"

internal actual object TraktAuthStorage {
    actual fun loadPayload(profileId: Int): String? = DesktopStorageSupport.loadPayload("nuvio_trakt_auth_p$profileId")
    actual fun savePayload(profileId: Int, payload: String) = DesktopStorageSupport.savePayload("nuvio_trakt_auth_p$profileId", payload)
    actual fun removeProfile(profileId: Int) = DesktopStorageSupport.savePayload("nuvio_trakt_auth_p$profileId", null)
}

internal actual object TraktCommentsStorage {
    actual fun loadEnabled(): Boolean? = DesktopStorageSupport.getString(COMMENTS_STORE, "enabled")?.toBooleanStrictOrNull()
    actual fun saveEnabled(enabled: Boolean) = DesktopStorageSupport.putBoolean(COMMENTS_STORE, "enabled", enabled)

    actual fun exportToSyncPayload(): JsonObject = buildJsonObject {
        loadEnabled()?.let { put("enabled", JsonPrimitive(it)) }
    }

    actual fun replaceFromSyncPayload(payload: JsonObject) {
        payload["enabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()?.let(::saveEnabled)
    }
}

internal actual object TraktLibraryStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_trakt_library")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_trakt_library", payload)
}

internal actual object TraktPlatformClock {
    actual fun nowEpochMs(): Long = System.currentTimeMillis()
    actual fun parseIsoDateTimeToEpochMs(value: String): Long? =
        runCatching { java.time.Instant.parse(value.trim()).toEpochMilli() }.getOrNull()
    actual fun availableProcessors(): Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
}

internal actual object TraktSettingsStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload(SETTINGS_STORE)
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload(SETTINGS_STORE, payload)
    actual fun loadPendingWatchProgressSourcePayload(profileId: Int): String? =
        DesktopStorageSupport.getString(SETTINGS_STORE, "pending_wp_p$profileId")
    actual fun savePendingWatchProgressSourcePayload(profileId: Int, payload: String) =
        DesktopStorageSupport.putString(SETTINGS_STORE, "pending_wp_p$profileId", payload)
    actual fun clearPendingWatchProgressSourcePayload(profileId: Int) =
        DesktopStorageSupport.putString(SETTINGS_STORE, "pending_wp_p$profileId", null)
}

@Composable
actual fun traktBrandPainter(asset: TraktBrandAsset): Painter =
    rememberVectorPainter(Icons.Rounded.MovieFilter)
