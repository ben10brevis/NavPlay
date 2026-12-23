package com.nuvio.app.features.live.sports

import platform.Foundation.NSUserDefaults

internal actual object SportsHubStorage {
    private const val KEY_CACHED_CATALOG = "navplay_sports_cached_catalog_json"
    private const val KEY_FAVOURITES = "navplay_sports_favourite_ids"
    private const val KEY_RECENTLY_WATCHED = "navplay_sports_recently_watched"
    private const val KEY_LAST_PLAYED = "navplay_sports_last_played"

    private val defaults: NSUserDefaults
        get() = NSUserDefaults.standardUserDefaults

    actual fun loadCachedCatalogJson(): String? =
        defaults.stringForKey(KEY_CACHED_CATALOG)

    actual fun saveCachedCatalogJson(json: String) {
        defaults.setObject(json, forKey = KEY_CACHED_CATALOG)
    }

    actual fun loadFavouriteIds(): Set<String> {
        val raw = defaults.stringForKey(KEY_FAVOURITES).orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split('|').mapNotNull { it.trim().takeIf(String::isNotEmpty) }.toSet()
    }

    actual fun saveFavouriteIds(ids: Set<String>) {
        defaults.setObject(ids.joinToString("|"), forKey = KEY_FAVOURITES)
    }

    actual fun loadRecentlyWatchedIds(): List<String> {
        val raw = defaults.stringForKey(KEY_RECENTLY_WATCHED).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('|').mapNotNull { it.trim().takeIf(String::isNotEmpty) }
    }

    actual fun saveRecentlyWatchedIds(ids: List<String>) {
        defaults.setObject(ids.joinToString("|"), forKey = KEY_RECENTLY_WATCHED)
    }

    actual fun loadLastPlayedChannelId(): String? =
        defaults.stringForKey(KEY_LAST_PLAYED)?.takeIf { it.isNotBlank() }

    actual fun saveLastPlayedChannelId(channelId: String?) {
        if (channelId.isNullOrBlank()) defaults.removeObjectForKey(KEY_LAST_PLAYED)
        else defaults.setObject(channelId, forKey = KEY_LAST_PLAYED)
    }
}
