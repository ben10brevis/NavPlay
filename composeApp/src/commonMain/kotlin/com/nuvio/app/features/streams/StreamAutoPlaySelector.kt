package com.nuvio.app.features.streams

import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.usenet.UsenetPlayback
import com.nuvio.app.features.usenet.UsenetRepository

object StreamAutoPlaySelector {

    fun orderAddonStreams(
        groups: List<AddonStreamGroup>,
        installedOrder: List<String>,
        preferredGroupIds: Set<String> = emptySet(),
    ): List<AddonStreamGroup> {
        if (groups.isEmpty()) return groups
        if (preferredGroupIds.isNotEmpty()) {
            val (preferred, rest) = groups.partition { it.addonId in preferredGroupIds }
            return preferred + orderAddonStreams(rest, installedOrder)
        }

        val addonRankByName = HashMap<String, Int>(installedOrder.size)
        installedOrder.forEachIndexed { index, addonName ->
            if (addonName !in addonRankByName) {
                addonRankByName[addonName] = index
            }
        }

        val (directDebridEntries, remainingEntries) = groups.partition { group ->
            group.addonId.startsWith("debrid:") ||
                group.streams.any { stream -> stream.isAddonDebridCandidate && stream.isDirectDebridStream }
        }
        if (installedOrder.isEmpty()) return directDebridEntries + remainingEntries

        val (addonEntries, pluginEntries) = remainingEntries.partition { group ->
            group.addonName in addonRankByName
        }
        val orderedAddons = addonEntries.sortedBy { group ->
            addonRankByName.getValue(group.addonName)
        }
        return directDebridEntries + orderedAddons + pluginEntries
    }

    fun selectAutoPlayStream(
        streams: List<StreamItem>,
        mode: StreamAutoPlayMode,
        regexPattern: String,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>,
        preferredBingeGroup: String? = null,
        preferBingeGroupInSelection: Boolean = false,
        bingeGroupOnly: Boolean = false,
        debridEnabled: Boolean = true,
        activeResolverProviderId: String? = null,
        preferredLanguage: String = AudioLanguageOption.DEVICE,
        preferredQuality: StreamAutoPlayQuality = StreamAutoPlayQuality.AUTO,
    ): StreamItem? =
        evaluateAutoPlayStream(
            streams = streams,
            mode = mode,
            regexPattern = regexPattern,
            source = source,
            installedAddonNames = installedAddonNames,
            selectedAddons = selectedAddons,
            selectedPlugins = selectedPlugins,
            preferredBingeGroup = preferredBingeGroup,
            preferBingeGroupInSelection = preferBingeGroupInSelection,
            bingeGroupOnly = bingeGroupOnly,
            debridEnabled = debridEnabled,
            activeResolverProviderId = activeResolverProviderId,
            preferredLanguage = preferredLanguage,
            preferredQuality = preferredQuality,
        ).stream

    fun evaluateAutoPlayStream(
        streams: List<StreamItem>,
        mode: StreamAutoPlayMode,
        regexPattern: String,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>,
        preferredBingeGroup: String? = null,
        preferBingeGroupInSelection: Boolean = false,
        bingeGroupOnly: Boolean = false,
        debridEnabled: Boolean = true,
        activeResolverProviderId: String? = null,
        preferredLanguage: String = AudioLanguageOption.DEVICE,
        preferredQuality: StreamAutoPlayQuality = StreamAutoPlayQuality.AUTO,
    ): StreamAutoPlayEvaluation {
        if (streams.isEmpty()) return StreamAutoPlayEvaluation()

        val sourceScopedStreams = when (source) {
            StreamAutoPlaySource.ALL_SOURCES -> streams
            StreamAutoPlaySource.INSTALLED_ADDONS_ONLY -> streams.filter { it.serverTarget != null || it.addonName in installedAddonNames }
            StreamAutoPlaySource.ENABLED_PLUGINS_ONLY -> streams.filter { it.addonName !in installedAddonNames }
        }
        val candidateStreams = sourceScopedStreams.filter { stream ->
            val isAddonStream = stream.addonName in installedAddonNames
            if (stream.serverTarget != null) {
                true
            } else if (isAddonStream) {
                selectedAddons.isEmpty() || stream.addonName in selectedAddons
            } else {
                selectedPlugins.isEmpty() || stream.addonName in selectedPlugins
            }
        }
        if (candidateStreams.isEmpty()) return StreamAutoPlayEvaluation()
        if (mode == StreamAutoPlayMode.MANUAL && !bingeGroupOnly) {
            return StreamAutoPlayEvaluation()
        }

        val targetBingeGroup = preferredBingeGroup?.trim().orEmpty()
        val bingeGroupCandidates = if (preferBingeGroupInSelection && targetBingeGroup.isNotEmpty()) {
            candidateStreams.filter { stream -> stream.behaviorHints.bingeGroup == targetBingeGroup }
        } else {
            emptyList()
        }
        val preferredReadyStream = bingeGroupCandidates.firstOrNull { stream ->
            stream.isAutoPlayable(debridEnabled, activeResolverProviderId)
        }
        if (bingeGroupOnly) {
            val readyStreams = preferredReadyStream?.let(::listOf).orEmpty()
            return StreamAutoPlayEvaluation(
                stream = preferredReadyStream,
                readyStreams = readyStreams,
                hasPendingDebridCandidate = preferredReadyStream == null &&
                    bingeGroupCandidates.any {
                        it.isPendingDebridAutoPlay(debridEnabled, activeResolverProviderId)
                    },
            )
        }
        if (mode == StreamAutoPlayMode.MANUAL) {
            return StreamAutoPlayEvaluation()
        }
        val preferredStream = if (preferBingeGroupInSelection && targetBingeGroup.isNotEmpty()) {
            candidateStreams.firstOrNull { stream ->
                stream.behaviorHints.bingeGroup == targetBingeGroup &&
                    stream.isAutoPlayable(debridEnabled, activeResolverProviderId)
            }
        } else {
            null
        }
        val matchingStreams = when (mode) {
            StreamAutoPlayMode.MANUAL -> emptyList()
            StreamAutoPlayMode.FIRST_STREAM -> candidateStreams
            StreamAutoPlayMode.REGEX_MATCH -> {
                val pattern = regexPattern.trim()

                val userRegex = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull()
                    ?: return StreamAutoPlayEvaluation()

                val exclusionMatches = Regex("\\(\\?![^)]*?\\(([^)]+)\\)").findAll(pattern)

                val exclusionWords = exclusionMatches
                    .flatMap { match -> match.groupValues[1].split("|") }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toList()

                val excludeRegex = if (exclusionWords.isNotEmpty()) {
                    Regex(
                        "\\b(${exclusionWords.joinToString("|") { Regex.escape(it) }})\\b",
                        RegexOption.IGNORE_CASE,
                    )
                } else null

                candidateStreams.filter { stream ->
                    val url = stream.playableDirectUrl.orEmpty()

                    val searchableText = buildString {
                        append(stream.addonName).append(' ')
                        append(stream.name.orEmpty()).append(' ')
                        append(stream.streamLabel).append(' ')
                        append(stream.description.orEmpty()).append(' ')
                        append(url)
                    }

                    if (!userRegex.containsMatchIn(searchableText)) return@filter false

                    if (excludeRegex != null && excludeRegex.containsMatchIn(searchableText)) {
                        return@filter false
                    }

                    true
                }
            }
        }
        if (matchingStreams.isEmpty() && preferredStream == null) return StreamAutoPlayEvaluation()

        val rankedMatches = rankStreamsByLanguageAndQuality(
            streams = matchingStreams.filter { it.isAutoPlayable(debridEnabled, activeResolverProviderId) },
            preferredLanguage = preferredLanguage,
            preferredQuality = preferredQuality,
        )
        val readyStreams = buildList {
            preferredStream?.let(::add)
            rankedMatches
                .filterNot { it == preferredStream }
                .forEach(::add)
        }
        val selected = readyStreams.firstOrNull()
        if (selected != null) {
            return StreamAutoPlayEvaluation(
                stream = selected,
                readyStreams = readyStreams,
            )
        }

        return StreamAutoPlayEvaluation(
            readyStreams = readyStreams,
            hasPendingDebridCandidate = matchingStreams.any {
                it.isPendingDebridAutoPlay(debridEnabled, activeResolverProviderId)
            },
        )
    }

    private fun StreamItem.isAutoPlayable(
        debridEnabled: Boolean,
        activeResolverProviderId: String?,
    ): Boolean =
        playableDirectUrl != null ||
            serverTarget != null ||
            // A release already found unplayable with these providers is never chosen automatically.
            (isUsenet && UsenetRepository.isSupported && !UsenetPlayback.isMarkedUnavailable(this)) ||
            (
                AppFeaturePolicy.p2pEnabled &&
                    needsLocalDebridResolve &&
                    p2pInfoHash != null &&
                    !isPendingDebridAutoPlay(debridEnabled, activeResolverProviderId)
            ) ||
            (debridEnabled && isAddonDebridCandidate && isReadyDebridAutoPlay(activeResolverProviderId)) ||
            // nuvio:// links open a page inside Nuvio, unlike other external links.
            (shouldOpenExternally && externalOpenUrl?.startsWith("nuvio://", ignoreCase = true) == true)

    private fun StreamItem.isReadyDebridAutoPlay(activeResolverProviderId: String?): Boolean =
        when {
            isDirectDebridStream -> clientResolve?.service.matchesResolver(activeResolverProviderId)
            isCachedDebridTorrentStream -> debridCacheStatus?.providerId.matchesResolver(activeResolverProviderId)
            else -> false
        }

    private fun StreamItem.isPendingDebridAutoPlay(
        debridEnabled: Boolean,
        activeResolverProviderId: String?,
    ): Boolean {
        if (!debridEnabled || !isInstalledAddonStream || !needsLocalDebridResolve) return false
        if (!debridCacheStatus?.providerId.matchesResolver(activeResolverProviderId)) return false
        val state = debridCacheStatus?.state
        return state == null || state == StreamDebridCacheState.CHECKING
    }

    private fun String?.matchesResolver(activeResolverProviderId: String?): Boolean {
        val active = activeResolverProviderId?.trim().orEmpty()
        return active.isBlank() || this == null || equals(active, ignoreCase = true)
    }

    private fun rankStreamsByLanguageAndQuality(
        streams: List<StreamItem>,
        preferredLanguage: String,
        preferredQuality: StreamAutoPlayQuality,
    ): List<StreamItem> {
        if (streams.size <= 1) return streams
        val normalizedLang = preferredLanguage.trim().lowercase()
        val shouldScoreLanguage = normalizedLang.isNotBlank() &&
            normalizedLang != AudioLanguageOption.DEVICE &&
            normalizedLang != AudioLanguageOption.DEFAULT &&
            normalizedLang != AudioLanguageOption.ORIGINAL
        val shouldScoreQuality = preferredQuality != StreamAutoPlayQuality.AUTO

        if (!shouldScoreLanguage && !shouldScoreQuality) return streams

        return streams
            .mapIndexed { index, stream ->
                val text = stream.searchableMetadataText()
                val langScore = if (shouldScoreLanguage) languageMatchScore(text, normalizedLang) else 0
                val qualScore = qualityMatchScore(text, preferredQuality)
                IndexedValue(index, Triple(stream, langScore, qualScore))
            }
            .sortedWith(
                compareByDescending<IndexedValue<Triple<StreamItem, Int, Int>>> { it.value.second }
                    .thenByDescending { it.value.third }
                    .thenBy { it.index },
            )
            .map { it.value.first }
    }

    private fun StreamItem.searchableMetadataText(): String = buildString {
        append(addonName).append(' ')
        append(name.orEmpty()).append(' ')
        append(title.orEmpty()).append(' ')
        append(streamLabel).append(' ')
        append(description.orEmpty()).append(' ')
        append(behaviorHints.filename.orEmpty()).append(' ')
        badges.forEach { append(it.toString()).append(' ') }
    }.lowercase()

    private fun languageMatchScore(text: String, langCode: String): Int {
        val baseCode = langCode.substringBefore('-')
        val tokens = LANGUAGE_MATCH_TOKENS[langCode]
            ?: LANGUAGE_MATCH_TOKENS[baseCode]
            ?: listOf(baseCode)
        val exactMatch = tokens.any { token ->
            Regex("\\b${Regex.escape(token)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)
        }
        if (exactMatch) return 2
        if (text.contains("dual audio") || text.contains("dual-audio") || text.contains("multi")) {
            return 1
        }
        return 0
    }

    private fun qualityMatchScore(text: String, preferredQuality: StreamAutoPlayQuality): Int {
        val detected = when {
            text.contains("2160p") || Regex("\\b(4k|uhd)\\b").containsMatchIn(text) -> 4
            text.contains("1080p") || Regex("\\bfhd\\b").containsMatchIn(text) -> 3
            text.contains("720p") || Regex("\\bhd\\b").containsMatchIn(text) -> 2
            text.contains("480p") || Regex("\\bsd\\b").containsMatchIn(text) -> 1
            else -> 0
        }
        return when (preferredQuality) {
            StreamAutoPlayQuality.AUTO -> detected * 10
            StreamAutoPlayQuality.UHD_4K -> when (detected) { 4 -> 40; 3 -> 30; 2 -> 20; 1 -> 10; else -> 5 }
            StreamAutoPlayQuality.FHD_1080P -> when (detected) { 3 -> 40; 2 -> 25; 4 -> 20; 1 -> 15; else -> 5 }
            StreamAutoPlayQuality.HD_720P -> when (detected) { 2 -> 40; 3 -> 25; 1 -> 20; 4 -> 10; else -> 5 }
            StreamAutoPlayQuality.SD_480P -> when (detected) { 1 -> 40; 2 -> 25; 3 -> 15; 4 -> 5; else -> 5 }
        }
    }

    private val LANGUAGE_MATCH_TOKENS: Map<String, List<String>> = mapOf(
        "en" to listOf("en", "eng", "english"),
        "hi" to listOf("hi", "hin", "hindi"),
        "ta" to listOf("ta", "tam", "tamil"),
        "te" to listOf("te", "tel", "telugu"),
        "ml" to listOf("ml", "mal", "malayalam"),
        "kn" to listOf("kn", "kan", "kannada"),
        "bn" to listOf("bn", "ben", "bengali"),
        "mr" to listOf("mr", "mar", "marathi"),
        "pa" to listOf("pa", "pan", "punjabi"),
        "gu" to listOf("gu", "guj", "gujarati"),
        "es" to listOf("es", "spa", "spanish", "latino", "castellano"),
        "fr" to listOf("fr", "fra", "fre", "french", "vff", "vf"),
        "de" to listOf("de", "deu", "ger", "german"),
        "it" to listOf("it", "ita", "italian"),
        "pt" to listOf("pt", "por", "portuguese"),
        "ru" to listOf("ru", "rus", "russian"),
        "ja" to listOf("ja", "jpn", "japanese"),
        "ko" to listOf("ko", "kor", "korean"),
        "zh" to listOf("zh", "chi", "zho", "chinese", "mandarin"),
        "ar" to listOf("ar", "ara", "arabic"),
        "tr" to listOf("tr", "tur", "turkish"),
        "th" to listOf("th", "tha", "thai"),
        "vi" to listOf("vi", "vie", "vietnamese"),
        "id" to listOf("id", "ind", "indonesian"),
        "nl" to listOf("nl", "nld", "dut", "dutch"),
        "pl" to listOf("pl", "pol", "polish"),
        "uk" to listOf("uk", "ukr", "ukrainian"),
    )
}

data class StreamAutoPlayEvaluation(
    val stream: StreamItem? = null,
    val readyStreams: List<StreamItem> = emptyList(),
    val hasPendingDebridCandidate: Boolean = false,
)
