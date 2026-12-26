package com.nuvio.app.features.live.sports

import kotlinx.serialization.Serializable

enum class SportsNetworkGroup(val displayName: String) {
    SONY_SPORTS("Sony Sports"),
    STAR_SPORTS("Star Sports"),
    OTHER("More Sports"),
}

enum class SportsQualityBadge {
    HD,
    SD,
}

enum class SportsLanguageFilter(val displayName: String) {
    TELUGU("Telugu"),
    TAMIL("Tamil"),
    HINDI("Hindi"),
    ENGLISH("English"),
    KANNADA("Kannada"),
}

/**
 * Protected playback authorization and DRM metadata parsed from the remote catalogue.
 * Never logged, serialized to public config, or displayed in UI.
 */
class SportsChannelAuthConfig(
    val cookie: String? = null,
    val cookieExpireEpochSeconds: Long? = null,
    val cookieExpireDisplay: String? = null,
    val clearKeyPairs: String? = null,
    val customHeaderToken: String? = null,
    val referer: String? = null,
    val origin: String? = null,
    val extraHeaders: Map<String, String> = emptyMap(),
) {
    val hasClearKey: Boolean
        get() = !clearKeyPairs.isNullOrBlank()

    val hasCookie: Boolean
        get() = !cookie.isNullOrBlank()

    fun isSessionLikelyExpired(nowEpochSeconds: Long): Boolean {
        val expire = cookieExpireEpochSeconds ?: return false
        return expire > 0L && nowEpochSeconds >= expire
    }

    override fun toString(): String = "SportsChannelAuthConfig([REDACTED])"
}

data class SportsChannel(
    val id: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val category: String? = null,
    val language: String? = null,
    val qualityBadge: SportsQualityBadge? = null,
    val networkGroup: SportsNetworkGroup = SportsNetworkGroup.OTHER,
    val streamTypeHint: String? = null,
    val authConfig: SportsChannelAuthConfig = SportsChannelAuthConfig(),
) {
    val initials: String
        get() = name
            .split(' ', '-', '_')
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "TV" }

    override fun toString(): String =
        "SportsChannel(id=$id, name=$name, networkGroup=$networkGroup, language=$language, quality=$qualityBadge)"
}

data class SportsCatalogPayload(
    val lastUpdated: String? = null,
    val announcement: String? = null,
    val channels: List<SportsChannel> = emptyList(),
    val fetchedAtEpochMs: Long = 0L,
)

@Serializable
internal data class CachedSportsChannelDto(
    val id: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val category: String? = null,
    val language: String? = null,
    val quality: String? = null,
)

@Serializable
internal data class CachedSportsCatalogDto(
    val lastUpdated: String? = null,
    val announcement: String? = null,
    val cachedAtEpochMs: Long = 0L,
    val channels: List<CachedSportsChannelDto> = emptyList(),
)

data class SportsHubUiState(
    val channels: List<SportsChannel> = emptyList(),
    val announcement: String? = null,
    val lastUpdatedText: String? = null,
    val lastSyncedEpochMs: Long = 0L,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val isShowingCachedData: Boolean = false,
    val favouriteChannelIds: Set<String> = emptySet(),
    val recentlyWatchedIds: List<String> = emptyList(),
    val lastPlayedChannelId: String? = null,
)
