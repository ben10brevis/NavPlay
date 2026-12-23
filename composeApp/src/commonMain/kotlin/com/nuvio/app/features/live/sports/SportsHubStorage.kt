package com.nuvio.app.features.live.sports

internal expect object SportsHubStorage {
    fun loadCachedCatalogJson(): String?
    fun saveCachedCatalogJson(json: String)

    fun loadFavouriteIds(): Set<String>
    fun saveFavouriteIds(ids: Set<String>)

    fun loadRecentlyWatchedIds(): List<String>
    fun saveRecentlyWatchedIds(ids: List<String>)

    fun loadLastPlayedChannelId(): String?
    fun saveLastPlayedChannelId(channelId: String?)
}
