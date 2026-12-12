package com.nuvio.app.features.live

internal object LiveCategorizer {
    private val upcomingSignals = setOf(
        "upcoming", "scheduled", "schedule", "fixture", "fixtures", "starts in",
        "kickoff", "preview", "not started", "tomorrow", "pre-match", "prematch",
    )

    private val sportsEventSignals = setOf(
        " vs ", " v/s ", " vs. ", " @ ", "matchday", "ipl", "t20", "odi", "test match",
        "premier league", "champions league", "la liga", "bundesliga", "serie a", "ligue 1",
        "nba", "wnba", "nfl", "nhl", "mlb", "ufc", "mma", "boxing", "f1", "formula 1",
        "motogp", "atp", "wta", "grand slam", "wimbledon", "world cup", "asia cup",
        "bpl", "psl", "bbl", "cpl", "cricket", "football", "soccer", "basketball",
        "tennis", "badminton", "hockey", "kabaddi", "rugby", "golf", "wrestling", "wwe",
    )

    private val sportsChannelSignals = setOf(
        "sports", "sport", "espn", "sky sports", "star sports", "sony ten", "sony sports",
        "willow", "bein", "beinsports", "eurosport", "tnt sports", "bt sport", "dazn",
        "fox sports", "cbs sports", "nbc sports", "tsn", "sportsnet", "ten sports",
        "ptv sports", "geo super", "a sports", "ssc", "supersport", "arena sport",
        "fancode", "setanta", "premier sports", "viaplay sports",
    )

    private val newsAndOthersSignals = setOf(
        "news", "documentary", "music", "radio", "podcast", "kids", "cartoon",
        "business", "finance", "weather", "religion", "religious", "education",
        "bbc news", "cnn", "al jazeera", "sky news", "fox news", "cnbc", "bloomberg",
        "ndtv", "aaj tak", "republic", "wion", "france 24", "dw", "euronews", "rt",
        "msnbc", "news18", "tv9", "abp", "zee news",
    )

    private val countryPrefixRegex = Regex("""^\s*[\[\(]([A-Z]{2,3})[\]\)]\s*""")

    fun categorize(entry: LiveRawEntry): LiveCategory {
        val catalogSignals = listOf(
            entry.catalogType,
            entry.catalogId,
            entry.catalogName,
            entry.addonDescription,
        ).joinToString(" ").lowercase()

        val itemSignals = listOf(
            entry.title,
            entry.description.orEmpty(),
            entry.releaseInfo.orEmpty(),
            entry.genres.joinToString(" "),
            entry.source.contentId,
        ).joinToString(" ").lowercase()

        val combined = "$catalogSignals $itemSignals"

        // 1. Explicit upcoming / scheduled events
        if (entry.isUpcomingHint ||
            upcomingSignals.any { combined.contains(it) } ||
            entry.source.contentId.lowercase().let { it.startsWith("upcoming:") || it.startsWith("fixture:") }
        ) {
            return LiveCategory.UPCOMING
        }

        // 2. Dedicated sports channels (network/channel names without a team/player matchup)
        val hasDirectMatchup = itemSignals.contains(" vs ") ||
            itemSignals.contains(" v/s ") ||
            itemSignals.contains(" vs. ") ||
            itemSignals.contains(" @ ")
        val isSportsNetwork = sportsChannelSignals.any { itemSignals.contains(it) }
        if (isSportsNetwork && !hasDirectMatchup) {
            return LiveCategory.SPORTS_CHANNELS
        }

        // 3. Sports events (matches, fixtures, tournaments with team/player matchups)
        val hasMatchup = hasDirectMatchup || sportsEventSignals.any { itemSignals.contains(it) }
        val isSportsCatalog = catalogSignals.contains("sport") ||
            catalogSignals.contains("match") ||
            catalogSignals.contains("event") ||
            catalogSignals.contains("cricket") ||
            catalogSignals.contains("football")
        val hasSportsGenre = entry.genres.any { g ->
            g.equals("sports", ignoreCase = true) ||
                g.equals("sport", ignoreCase = true) ||
                g.equals("live sports", ignoreCase = true)
        }

        if (hasMatchup) {
            return LiveCategory.LIVE_SPORTS
        }

        // 4. Sports catalogs without matchup -> Sports Channels (unless explicitly an events/matches catalog)
        if (isSportsCatalog || hasSportsGenre) {
            if (catalogSignals.contains("event") || catalogSignals.contains("match") || catalogSignals.contains("live sport")) {
                return LiveCategory.LIVE_SPORTS
            }
            return LiveCategory.SPORTS_CHANNELS
        }

        // 4. News, documentary, music, kids & other specialized live streams
        if (newsAndOthersSignals.any { combined.contains(it) } ||
            entry.genres.any { g ->
                val lower = g.lowercase()
                lower.contains("news") || lower.contains("music") || lower.contains("radio") ||
                    lower.contains("doc") || lower.contains("kids") || lower.contains("religious")
            }
        ) {
            return LiveCategory.NEWS_AND_OTHERS
        }

        // 5. Default live TV / IPTV channels
        return LiveCategory.IPTV
    }

    fun inferCountry(entry: LiveRawEntry): String? {
        entry.country?.trim()?.takeIf { it.isNotBlank() }?.let { return it.uppercase() }
        entry.source.country?.trim()?.takeIf { it.isNotBlank() }?.let { return it.uppercase() }
        val match = countryPrefixRegex.find(entry.title)
        if (match != null) return match.groupValues[1].uppercase()
        return null
    }

    fun inferLanguage(entry: LiveRawEntry): String? {
        entry.language?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        entry.source.language?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        return null
    }
}
