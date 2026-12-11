package com.nuvio.app.features.streams

import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val BADGE_STORE = "nuvio_stream_badge_settings"

internal actual fun epochMs(): Long = System.currentTimeMillis()

internal actual object BingeGroupCacheStorage {
    actual fun load(hashedKey: String): String? =
        DesktopStorageSupport.loadPayload("nuvio_binge_$hashedKey")

    actual fun save(hashedKey: String, value: String) =
        DesktopStorageSupport.savePayload("nuvio_binge_$hashedKey", value)

    actual fun remove(hashedKey: String) =
        DesktopStorageSupport.savePayload("nuvio_binge_$hashedKey", null)
}

internal actual object StreamLinkCacheStorage {
    actual fun loadEntry(hashedKey: String): String? =
        DesktopStorageSupport.loadPayload("nuvio_stream_link_$hashedKey")

    actual fun saveEntry(hashedKey: String, payload: String) =
        DesktopStorageSupport.savePayload("nuvio_stream_link_$hashedKey", payload)

    actual fun removeEntry(hashedKey: String) =
        DesktopStorageSupport.savePayload("nuvio_stream_link_$hashedKey", null)
}

internal actual object StreamBadgeSettingsStorage {
    actual fun loadStreamBadgeRules(): String? = DesktopStorageSupport.getString(BADGE_STORE, "rules")
    actual fun saveStreamBadgeRules(rules: String) = DesktopStorageSupport.putString(BADGE_STORE, "rules", rules)
    actual fun loadShowFileSizeBadges(): Boolean? = DesktopStorageSupport.getString(BADGE_STORE, "show_size")?.toBooleanStrictOrNull()
    actual fun saveShowFileSizeBadges(enabled: Boolean) = DesktopStorageSupport.putBoolean(BADGE_STORE, "show_size", enabled)
    actual fun loadShowAddonLogo(): Boolean? = DesktopStorageSupport.getString(BADGE_STORE, "show_logo")?.toBooleanStrictOrNull()
    actual fun saveShowAddonLogo(enabled: Boolean) = DesktopStorageSupport.putBoolean(BADGE_STORE, "show_logo", enabled)
    actual fun loadShowInPlayer(): Boolean? = DesktopStorageSupport.getString(BADGE_STORE, "show_player")?.toBooleanStrictOrNull()
    actual fun saveShowInPlayer(enabled: Boolean) = DesktopStorageSupport.putBoolean(BADGE_STORE, "show_player", enabled)
    actual fun loadPlayerBadgeSource(): String? = DesktopStorageSupport.getString(BADGE_STORE, "player_source")
    actual fun savePlayerBadgeSource(source: String) = DesktopStorageSupport.putString(BADGE_STORE, "player_source", source)
    actual fun loadStreamBackgroundMode(): String? = DesktopStorageSupport.getString(BADGE_STORE, "bg_mode")
    actual fun saveStreamBackgroundMode(mode: String) = DesktopStorageSupport.putString(BADGE_STORE, "bg_mode", mode)
    actual fun loadStreamBadgePlacement(): String? = DesktopStorageSupport.getString(BADGE_STORE, "placement")
    actual fun saveStreamBadgePlacement(placement: String) = DesktopStorageSupport.putString(BADGE_STORE, "placement", placement)
    actual fun loadLegacyDebridStreamBadgeRules(): String? = DesktopStorageSupport.getString(BADGE_STORE, "legacy_rules")
    actual fun clearLegacyDebridStreamBadgeRules() = DesktopStorageSupport.putString(BADGE_STORE, "legacy_rules", null)

    actual fun exportToSyncPayload(): JsonObject = buildJsonObject {
        DesktopStorageSupport.loadProperties(BADGE_STORE).forEach { (k, v) ->
            put(k.toString(), JsonPrimitive(v.toString()))
        }
    }

    actual fun replaceFromSyncPayload(payload: JsonObject) {
        DesktopStorageSupport.updateProperties(BADGE_STORE) { props ->
            props.clear()
            payload.forEach { (k, v) -> props.setProperty(k, v.jsonPrimitive.content) }
        }
    }
}
