package com.nuvio.app.features.debrid

import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val STORE = "nuvio_debrid_settings"

internal actual object DebridSettingsStorage {
    actual fun loadEnabled(): Boolean? = DesktopStorageSupport.getString(STORE, "enabled")?.toBooleanStrictOrNull()
    actual fun saveEnabled(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "enabled", enabled)
    actual fun loadCloudLibraryEnabled(): Boolean? = DesktopStorageSupport.getString(STORE, "cloud_library")?.toBooleanStrictOrNull()
    actual fun saveCloudLibraryEnabled(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "cloud_library", enabled)
    actual fun loadPreferredResolverProviderId(): String? = DesktopStorageSupport.getString(STORE, "preferred_provider")
    actual fun savePreferredResolverProviderId(providerId: String) = DesktopStorageSupport.putString(STORE, "preferred_provider", providerId)
    actual fun loadProviderApiKey(providerId: String): String? = DesktopStorageSupport.getString(STORE, "api_key_$providerId")
    actual fun saveProviderApiKey(providerId: String, apiKey: String) = DesktopStorageSupport.putString(STORE, "api_key_$providerId", apiKey)
    actual fun loadTorboxApiKey(): String? = DesktopStorageSupport.getString(STORE, "torbox_api_key")
    actual fun saveTorboxApiKey(apiKey: String) = DesktopStorageSupport.putString(STORE, "torbox_api_key", apiKey)
    actual fun loadRealDebridApiKey(): String? = DesktopStorageSupport.getString(STORE, "rd_api_key")
    actual fun saveRealDebridApiKey(apiKey: String) = DesktopStorageSupport.putString(STORE, "rd_api_key", apiKey)
    actual fun loadInstantPlaybackPreparationLimit(): Int? = DesktopStorageSupport.getString(STORE, "instant_prep_limit")?.toIntOrNull()
    actual fun saveInstantPlaybackPreparationLimit(limit: Int) = DesktopStorageSupport.putString(STORE, "instant_prep_limit", limit.toString())
    actual fun loadStreamMaxResults(): Int? = DesktopStorageSupport.getString(STORE, "stream_max_results")?.toIntOrNull()
    actual fun saveStreamMaxResults(maxResults: Int) = DesktopStorageSupport.putString(STORE, "stream_max_results", maxResults.toString())
    actual fun loadStreamSortMode(): String? = DesktopStorageSupport.getString(STORE, "stream_sort_mode")
    actual fun saveStreamSortMode(mode: String) = DesktopStorageSupport.putString(STORE, "stream_sort_mode", mode)
    actual fun loadStreamMinimumQuality(): String? = DesktopStorageSupport.getString(STORE, "stream_min_quality")
    actual fun saveStreamMinimumQuality(quality: String) = DesktopStorageSupport.putString(STORE, "stream_min_quality", quality)
    actual fun loadStreamDolbyVisionFilter(): String? = DesktopStorageSupport.getString(STORE, "stream_dv_filter")
    actual fun saveStreamDolbyVisionFilter(filter: String) = DesktopStorageSupport.putString(STORE, "stream_dv_filter", filter)
    actual fun loadStreamHdrFilter(): String? = DesktopStorageSupport.getString(STORE, "stream_hdr_filter")
    actual fun saveStreamHdrFilter(filter: String) = DesktopStorageSupport.putString(STORE, "stream_hdr_filter", filter)
    actual fun loadStreamCodecFilter(): String? = DesktopStorageSupport.getString(STORE, "stream_codec_filter")
    actual fun saveStreamCodecFilter(filter: String) = DesktopStorageSupport.putString(STORE, "stream_codec_filter", filter)
    actual fun loadStreamPreferences(): String? = DesktopStorageSupport.getString(STORE, "stream_preferences")
    actual fun saveStreamPreferences(preferences: String) = DesktopStorageSupport.putString(STORE, "stream_preferences", preferences)
    actual fun loadStreamNameTemplate(): String? = DesktopStorageSupport.getString(STORE, "stream_name_template")
    actual fun saveStreamNameTemplate(template: String) = DesktopStorageSupport.putString(STORE, "stream_name_template", template)
    actual fun loadStreamDescriptionTemplate(): String? = DesktopStorageSupport.getString(STORE, "stream_desc_template")
    actual fun saveStreamDescriptionTemplate(template: String) = DesktopStorageSupport.putString(STORE, "stream_desc_template", template)
    actual fun loadPendingDeviceAuthorization(providerId: String): String? = DesktopStorageSupport.getString(STORE, "pending_auth_$providerId")
    actual fun savePendingDeviceAuthorization(providerId: String, payload: String) = DesktopStorageSupport.putString(STORE, "pending_auth_$providerId", payload)
    actual fun clearPendingDeviceAuthorization(providerId: String) = DesktopStorageSupport.putString(STORE, "pending_auth_$providerId", null)

    actual fun exportToSyncPayload(): JsonObject = buildJsonObject {
        DesktopStorageSupport.loadProperties(STORE).forEach { (k, v) ->
            put(k.toString(), JsonPrimitive(v.toString()))
        }
    }

    actual fun replaceFromSyncPayload(payload: JsonObject) {
        DesktopStorageSupport.updateProperties(STORE) { props ->
            props.clear()
            payload.forEach { (k, v) -> props.setProperty(k, v.jsonPrimitive.content) }
        }
    }
}
