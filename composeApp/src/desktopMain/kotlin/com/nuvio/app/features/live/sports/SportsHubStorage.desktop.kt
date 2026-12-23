package com.nuvio.app.features.live.sports

import java.util.prefs.Preferences

internal actual object SportsHubStorage {
    private const val KEY_CACHED_CATALOG = "cached_catalog_json"
    private const val KEY_FAVOURITES = "favourite_channel_ids"
    private const val KEY_RECENTLY_WATCHED = "recently_watched_ids"
    private const val KEY_LAST_PLAYED = "last_played_channel_id"

    private val prefs: Preferences
        get() = Preferences.userRoot().node("com/nuvio/app/sports_hub")

    actual fun loadCachedCatalogJson(): String? =
        prefs.get(KEY_CACHED_CATALOG, null)

    actual fun saveCachedCatalogJson(json: String) {
        prefs.put(KEY_CACHED_CATALOG, json)
    }

    actual fun loadFavouriteIds(): Set<String> {
        val raw = prefs.get(KEY_FAVOURITES, "").orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split('|').mapNotNull { it.trim().takeIf(String::isNotEmpty) }.toSet()
    }

    actual fun saveFavouriteIds(ids: Set<String>) {
        prefs.put(KEY_FAVOURITES, ids.joinToString("|"))
    }

    actual fun loadRecentlyWatchedIds(): List<String> {
        val raw = prefs.get(KEY_RECENTLY_WATCHED, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('|').mapNotNull { it.trim().takeIf(String::isNotEmpty) }
    }

    actual fun saveRecentlyWatchedIds(ids: List<String>) {
        prefs.put(KEY_RECENTLY_WATCHED, ids.joinToString("|"))
    }

    actual fun loadLastPlayedChannelId(): String? =
        prefs.get(KEY_LAST_PLAYED, null)?.takeIf { it.isNotBlank() }

    actual fun saveLastPlayedChannelId(channelId: String?) {
        if (channelId.isNullOrBlank()) prefs.remove(KEY_LAST_PLAYED)
        else prefs.put(KEY_LAST_PLAYED, channelId)
    }
}
