package com.nuvio.app.features.live.sports

import android.content.Context
import android.content.SharedPreferences
import com.nuvio.app.features.player.PlayerSettingsStorage

internal actual object SportsHubStorage {
    private const val PREFS_NAME = "navplay_sports_hub"
    private const val KEY_CACHED_CATALOG = "cached_catalog_json"
    private const val KEY_FAVOURITES = "favourite_channel_ids"
    private const val KEY_RECENTLY_WATCHED = "recently_watched_ids"
    private const val KEY_LAST_PLAYED = "last_played_channel_id"

    private fun prefs(): SharedPreferences? {
        val context = PlayerSettingsStorage.applicationContext() ?: return null
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    actual fun loadCachedCatalogJson(): String? =
        prefs()?.getString(KEY_CACHED_CATALOG, null)

    actual fun saveCachedCatalogJson(json: String) {
        prefs()?.edit()?.putString(KEY_CACHED_CATALOG, json)?.apply()
    }

    actual fun loadFavouriteIds(): Set<String> =
        prefs()?.getStringSet(KEY_FAVOURITES, emptySet())?.toSet().orEmpty()

    actual fun saveFavouriteIds(ids: Set<String>) {
        prefs()?.edit()?.putStringSet(KEY_FAVOURITES, ids.toSet())?.apply()
    }

    actual fun loadRecentlyWatchedIds(): List<String> {
        val raw = prefs()?.getString(KEY_RECENTLY_WATCHED, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('|').mapNotNull { it.trim().takeIf(String::isNotEmpty) }
    }

    actual fun saveRecentlyWatchedIds(ids: List<String>) {
        prefs()?.edit()?.putString(KEY_RECENTLY_WATCHED, ids.joinToString("|"))?.apply()
    }

    actual fun loadLastPlayedChannelId(): String? =
        prefs()?.getString(KEY_LAST_PLAYED, null)?.takeIf { it.isNotBlank() }

    actual fun saveLastPlayedChannelId(channelId: String?) {
        prefs()?.edit()?.apply {
            if (channelId.isNullOrBlank()) remove(KEY_LAST_PLAYED)
            else putString(KEY_LAST_PLAYED, channelId)
        }?.apply()
    }
}
