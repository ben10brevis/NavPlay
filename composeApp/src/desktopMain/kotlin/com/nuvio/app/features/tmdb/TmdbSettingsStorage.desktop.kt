package com.nuvio.app.features.tmdb

import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val STORE = "nuvio_tmdb_settings"

internal actual object TmdbSettingsStorage {
    actual fun loadEnabled(): Boolean? = DesktopStorageSupport.getString(STORE, "enabled")?.toBooleanStrictOrNull()
    actual fun saveEnabled(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "enabled", enabled)
    actual fun loadApiKey(): String? = DesktopStorageSupport.getString(STORE, "api_key")
    actual fun saveApiKey(apiKey: String) = DesktopStorageSupport.putString(STORE, "api_key", apiKey)
    actual fun loadLanguage(): String? = DesktopStorageSupport.getString(STORE, "language")
    actual fun saveLanguage(language: String) = DesktopStorageSupport.putString(STORE, "language", language)
    actual fun loadUseTrailers(): Boolean? = DesktopStorageSupport.getString(STORE, "use_trailers")?.toBooleanStrictOrNull()
    actual fun saveUseTrailers(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_trailers", enabled)
    actual fun loadUseArtwork(): Boolean? = DesktopStorageSupport.getString(STORE, "use_artwork")?.toBooleanStrictOrNull()
    actual fun saveUseArtwork(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_artwork", enabled)
    actual fun loadUseBasicInfo(): Boolean? = DesktopStorageSupport.getString(STORE, "use_basic_info")?.toBooleanStrictOrNull()
    actual fun saveUseBasicInfo(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_basic_info", enabled)
    actual fun loadUseDetails(): Boolean? = DesktopStorageSupport.getString(STORE, "use_details")?.toBooleanStrictOrNull()
    actual fun saveUseDetails(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_details", enabled)
    actual fun loadUseCredits(): Boolean? = DesktopStorageSupport.getString(STORE, "use_credits")?.toBooleanStrictOrNull()
    actual fun saveUseCredits(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_credits", enabled)
    actual fun loadUseProductions(): Boolean? = DesktopStorageSupport.getString(STORE, "use_productions")?.toBooleanStrictOrNull()
    actual fun saveUseProductions(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_productions", enabled)
    actual fun loadUseNetworks(): Boolean? = DesktopStorageSupport.getString(STORE, "use_networks")?.toBooleanStrictOrNull()
    actual fun saveUseNetworks(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_networks", enabled)
    actual fun loadUseEpisodes(): Boolean? = DesktopStorageSupport.getString(STORE, "use_episodes")?.toBooleanStrictOrNull()
    actual fun saveUseEpisodes(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_episodes", enabled)
    actual fun loadUseSeasonPosters(): Boolean? = DesktopStorageSupport.getString(STORE, "use_season_posters")?.toBooleanStrictOrNull()
    actual fun saveUseSeasonPosters(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_season_posters", enabled)
    actual fun loadUseMoreLikeThis(): Boolean? = DesktopStorageSupport.getString(STORE, "use_more_like_this")?.toBooleanStrictOrNull()
    actual fun saveUseMoreLikeThis(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_more_like_this", enabled)
    actual fun loadUseCollections(): Boolean? = DesktopStorageSupport.getString(STORE, "use_collections")?.toBooleanStrictOrNull()
    actual fun saveUseCollections(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_collections", enabled)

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
