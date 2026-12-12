package com.nuvio.app.features.live

internal object LiveDeduplicator {
    private val bracketPrefixRegex = Regex("""^\s*[\[\(][^\]\)]{1,12}[\]\)]\s*""")
    private val qualitySuffixRegex = Regex(
        """\b(4k|uhd|fhd|hd|sd|1080p|720p|480p|hevc|h\.?265|h\.?264|60fps|50fps|vip|backup|server\s*\d+)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val nonAlnumRegex = Regex("""[^a-z0-9]+""")

    fun normalizeKey(title: String, category: LiveCategory): String {
        val cleaned = title
            .replace(bracketPrefixRegex, " ")
            .replace(qualitySuffixRegex, " ")
            .lowercase()
            .replace(nonAlnumRegex, " ")
            .trim()
        val base = cleaned.ifBlank { title.lowercase().trim() }
        return "${category.name}:$base"
    }

    fun aggregate(entries: List<LiveRawEntry>): List<LiveChannelItem> {
        val grouped = LinkedHashMap<String, MutableList<Pair<LiveRawEntry, LiveCategory>>>()

        entries.forEach { entry ->
            if (entry.title.isBlank()) return@forEach
            val category = LiveCategorizer.categorize(entry)
            val key = normalizeKey(entry.title, category)
            grouped.getOrPut(key) { mutableListOf() }.add(entry to category)
        }

        return grouped.map { (key, bucket) ->
            val primary = bucket.first().first
            val category = bucket.first().second
            val allSources = bucket
                .map { it.first.source }
                .distinctBy { "${it.sourceKind}:${it.addonId}:${it.contentId}:${it.streamUrl.orEmpty()}" }

            val bestTitle = bucket
                .map { it.first.title.trim() }
                .firstOrNull { it.isNotBlank() }
                ?: primary.title

            val bestLogo = bucket.firstNotNullOfOrNull { it.first.logoUrl?.takeIf(String::isNotBlank) }
            val bestPoster = bucket.firstNotNullOfOrNull { it.first.posterUrl?.takeIf(String::isNotBlank) }
            val bestDesc = bucket.firstNotNullOfOrNull { it.first.description?.takeIf(String::isNotBlank) }
            val bestLang = bucket.firstNotNullOfOrNull { LiveCategorizer.inferLanguage(it.first) }
            val bestCountry = bucket.firstNotNullOfOrNull { LiveCategorizer.inferCountry(it.first) }
            val bestStartTime = bucket.firstNotNullOfOrNull { it.first.startTimeLabel?.takeIf(String::isNotBlank) }
            val allGenres = bucket.flatMap { it.first.genres }.map(String::trim).filter(String::isNotBlank).distinct()

            LiveChannelItem(
                normalizedKey = key,
                title = bestTitle,
                description = bestDesc,
                logoUrl = bestLogo,
                posterUrl = bestPoster,
                category = category,
                language = bestLang,
                country = bestCountry,
                isUpcoming = category == LiveCategory.UPCOMING || bucket.any { it.first.isUpcomingHint },
                startTimeLabel = bestStartTime,
                genres = allGenres,
                sources = allSources,
            )
        }
    }
}
