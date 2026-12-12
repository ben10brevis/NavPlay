package com.nuvio.app.features.live

enum class LiveCategory(val label: String) {
    IPTV("IPTV"),
    LIVE_SPORTS("Live Sports"),
    SPORTS_CHANNELS("Sports Channels"),
    UPCOMING("Upcoming"),
    NEWS_AND_OTHERS("News & Others"),
}

enum class LiveSourceKind(val label: String) {
    STREMIO("Stremio"),
    JAVASCRIPT("JS Plugin"),
    CLOUDSTREAM("CloudStream"),
}

data class LiveSourceRef(
    val id: String,
    val addonId: String,
    val addonName: String,
    val sourceKind: LiveSourceKind,
    val manifestUrl: String? = null,
    val scraperId: String? = null,
    val contentType: String,
    val contentId: String,
    val streamUrl: String? = null,
    val headers: Map<String, String>? = null,
    val language: String? = null,
    val country: String? = null,
)

data class LiveChannelItem(
    val normalizedKey: String,
    val title: String,
    val description: String? = null,
    val logoUrl: String? = null,
    val posterUrl: String? = null,
    val category: LiveCategory,
    val language: String? = null,
    val country: String? = null,
    val isUpcoming: Boolean = false,
    val startTimeLabel: String? = null,
    val genres: List<String> = emptyList(),
    val sources: List<LiveSourceRef>,
) {
    val primaryArtworkUrl: String?
        get() = logoUrl?.takeIf { it.isNotBlank() } ?: posterUrl?.takeIf { it.isNotBlank() }

    val sourceNamesSummary: String
        get() = sources.map { it.addonName }.distinct().joinToString(" • ")
}

data class LiveRawEntry(
    val title: String,
    val description: String? = null,
    val logoUrl: String? = null,
    val posterUrl: String? = null,
    val genres: List<String> = emptyList(),
    val releaseInfo: String? = null,
    val catalogType: String = "tv",
    val catalogId: String = "",
    val catalogName: String = "",
    val addonDescription: String = "",
    val language: String? = null,
    val country: String? = null,
    val isUpcomingHint: Boolean = false,
    val startTimeLabel: String? = null,
    val source: LiveSourceRef,
)

data class LiveUiState(
    val items: List<LiveChannelItem> = emptyList(),
    val isLoading: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L,
    val activeAddonCount: Int = 0,
    val availableLanguages: List<String> = emptyList(),
    val availableCountries: List<String> = emptyList(),
    val availableAddons: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
)
