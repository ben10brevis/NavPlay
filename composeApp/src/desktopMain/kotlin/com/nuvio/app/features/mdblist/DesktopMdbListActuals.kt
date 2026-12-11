package com.nuvio.app.features.mdblist

import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val STORE = "nuvio_mdblist_settings"
private const val AUTH_STORE = "nuvio_mdblist_auth"

internal actual object PlatformMdbListAuthPersistence : MdbListAuthPersistence {
    actual override fun read(profileId: Int): String? = DesktopStorageSupport.getString(AUTH_STORE, "p$profileId")
    actual override fun write(profileId: Int, value: String?) = DesktopStorageSupport.putString(AUTH_STORE, "p$profileId", value)
    actual override fun clear() {
        DesktopStorageSupport.updateProperties(AUTH_STORE) { it.clear() }
    }
}

internal actual object PlatformMdbListSyncStorage : MdbListSyncStorage {
    actual override suspend fun load(profileId: Int): String? =
        DesktopStorageSupport.loadPayload("nuvio_mdblist_sync_p$profileId")

    actual override suspend fun save(profileId: Int, payload: String, checkScope: () -> Unit) {
        checkScope()
        DesktopStorageSupport.savePayload("nuvio_mdblist_sync_p$profileId", payload)
    }

    actual override suspend fun remove(profileId: Int, checkScope: () -> Unit) {
        checkScope()
        DesktopStorageSupport.savePayload("nuvio_mdblist_sync_p$profileId", null)
    }

    actual fun clearAll() {
        for (i in 1..6) {
            DesktopStorageSupport.savePayload("nuvio_mdblist_sync_p$i", null)
        }
    }
}

internal actual object MdbListSettingsStorage {
    actual fun loadEnabled(): Boolean? = DesktopStorageSupport.getString(STORE, "enabled")?.toBooleanStrictOrNull()
    actual fun saveEnabled(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "enabled", enabled)
    actual fun loadApiKey(): String? = DesktopStorageSupport.getString(STORE, "api_key")
    actual fun saveApiKey(apiKey: String) = DesktopStorageSupport.putString(STORE, "api_key", apiKey)
    actual fun loadUseImdb(): Boolean? = DesktopStorageSupport.getString(STORE, "use_imdb")?.toBooleanStrictOrNull()
    actual fun saveUseImdb(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_imdb", enabled)
    actual fun loadUseTmdb(): Boolean? = DesktopStorageSupport.getString(STORE, "use_tmdb")?.toBooleanStrictOrNull()
    actual fun saveUseTmdb(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_tmdb", enabled)
    actual fun loadUseTomatoes(): Boolean? = DesktopStorageSupport.getString(STORE, "use_tomatoes")?.toBooleanStrictOrNull()
    actual fun saveUseTomatoes(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_tomatoes", enabled)
    actual fun loadUseMetacritic(): Boolean? = DesktopStorageSupport.getString(STORE, "use_metacritic")?.toBooleanStrictOrNull()
    actual fun saveUseMetacritic(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_metacritic", enabled)
    actual fun loadUseTrakt(): Boolean? = DesktopStorageSupport.getString(STORE, "use_trakt")?.toBooleanStrictOrNull()
    actual fun saveUseTrakt(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_trakt", enabled)
    actual fun loadUseLetterboxd(): Boolean? = DesktopStorageSupport.getString(STORE, "use_letterboxd")?.toBooleanStrictOrNull()
    actual fun saveUseLetterboxd(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_letterboxd", enabled)
    actual fun loadUseAudience(): Boolean? = DesktopStorageSupport.getString(STORE, "use_audience")?.toBooleanStrictOrNull()
    actual fun saveUseAudience(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_audience", enabled)
    actual fun loadUseMal(): Boolean? = DesktopStorageSupport.getString(STORE, "use_mal")?.toBooleanStrictOrNull()
    actual fun saveUseMal(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "use_mal", enabled)
    actual fun loadShowOnHero(): Boolean? = DesktopStorageSupport.getString(STORE, "show_on_hero")?.toBooleanStrictOrNull()
    actual fun saveShowOnHero(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "show_on_hero", enabled)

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
