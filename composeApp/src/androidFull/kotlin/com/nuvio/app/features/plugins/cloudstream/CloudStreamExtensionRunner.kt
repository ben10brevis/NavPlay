package com.nuvio.app.features.plugins.cloudstream

import android.util.Log
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvSeriesSearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.metaproviders.TmdbLink
import com.lagradost.cloudstream3.metaproviders.TmdbProvider
import com.lagradost.cloudstream3.utils.AppUtils.toJson
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.plugins.PluginRuntimeResult
import com.nuvio.app.features.plugins.PluginSubtitleResult
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.buildTmdbUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.UnknownHostException
import java.util.Collections

private const val TAG = "CS3ExtensionRunner"
private const val EXECUTION_TIMEOUT_MS = 120_000L
private const val LOADLINKS_TIMEOUT_MS = 60_000L
private const val MIN_TITLE_SIMILARITY = 0.5
private const val MAX_ALT_TITLES = 8

@Serializable
private data class TmdbDetailsLookup(
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("alternative_titles") val alternativeTitles: TmdbAlternativeTitlesWrapper? = null,
)

@Serializable
private data class TmdbAlternativeTitlesWrapper(
    val titles: List<TmdbAlternativeTitleItem> = emptyList(),
    val results: List<TmdbAlternativeTitleItem> = emptyList(),
)

@Serializable
private data class TmdbAlternativeTitleItem(
    val title: String? = null,
)

private data class TmdbTitleInfo(
    val title: String,
    val originalTitle: String?,
    val year: Int?,
    val alternativeTitles: List<String>,
)

internal object CloudStreamExtensionRunner {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun execute(
        scraperId: String,
        tmdbId: String,
        mediaType: String,
        season: Int?,
        episode: Int?,
    ): List<PluginRuntimeResult> = withContext(Dispatchers.IO) {
        CloudStreamExtensionLoader.ensureExtractorsLoaded(scraperId)

        val api = CloudStreamExtensionLoader.getApi(scraperId)
        if (api == null) {
            Log.e(TAG, "No MainAPI loaded for scraper: $scraperId")
            return@withContext emptyList()
        }

        withTimeoutOrNull(EXECUTION_TIMEOUT_MS) {
            try {
                if (api is TmdbProvider) {
                    executeTmdbProvider(api, tmdbId, mediaType, season, episode)
                } else {
                    executeSearchBased(api, tmdbId, mediaType, season, episode)
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Extension ${api.name} failed: ${e.javaClass.simpleName}: ${e.message}", e)
                emptyList()
            }
        } ?: emptyList()
    }

    private suspend fun fetchTmdbTitleInfo(tmdbId: String, mediaType: String): TmdbTitleInfo? {
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        val isMovie = TmdbService.normalizeMediaType(mediaType) == "movie"
        val endpoint = if (isMovie) "movie/$tmdbId" else "tv/$tmdbId"
        val url = buildTmdbUrl(
            endpoint = endpoint,
            apiKey = apiKey,
            query = mapOf("append_to_response" to "alternative_titles"),
        )
        val details = runCatching {
            json.decodeFromString<TmdbDetailsLookup>(httpGetText(url))
        }.getOrNull() ?: return null

        val primaryTitle = (if (isMovie) details.title else details.name)?.takeIf { it.isNotBlank() }
            ?: (if (isMovie) details.name else details.title)?.takeIf { it.isNotBlank() }
            ?: return null
        val originalTitle = (if (isMovie) details.originalTitle else details.originalName)?.takeIf { it.isNotBlank() }
        val year = (if (isMovie) details.releaseDate else details.firstAirDate)?.take(4)?.toIntOrNull()
        val alts = buildList {
            details.alternativeTitles?.titles?.mapNotNull { it.title?.takeIf(String::isNotBlank) }?.let(::addAll)
            details.alternativeTitles?.results?.mapNotNull { it.title?.takeIf(String::isNotBlank) }?.let(::addAll)
        }
        return TmdbTitleInfo(
            title = primaryTitle,
            originalTitle = originalTitle,
            year = year,
            alternativeTitles = alts,
        )
    }

    private suspend fun executeTmdbProvider(
        api: MainAPI,
        tmdbId: String,
        mediaType: String,
        season: Int?,
        episode: Int?,
    ): List<PluginRuntimeResult> {
        val tmdbIdInt = tmdbId.toIntOrNull()
        val info = fetchTmdbTitleInfo(tmdbId, mediaType)
        val imdbId = if (tmdbIdInt != null) TmdbService.tmdbToImdb(tmdbIdInt, mediaType) else null

        val tmdbLink = TmdbLink(
            imdbID = imdbId,
            tmdbID = tmdbIdInt,
            episode = episode,
            season = season,
            movieName = info?.title,
        )
        val data = tmdbLink.toJson()

        val links = Collections.synchronizedList(mutableListOf<ExtractorLink>())
        val subtitles = Collections.synchronizedList(mutableListOf<SubtitleFile>())

        withTimeoutOrNull(LOADLINKS_TIMEOUT_MS) {
            runCatching {
                api.loadLinks(
                    data = data,
                    isCasting = false,
                    subtitleCallback = { subtitles.add(it) },
                    callback = { links.add(it) },
                )
            }
        }

        val domainSubtitles = subtitles.toDomainSubtitles()
        return links.filterValid().map { it.toPluginRuntimeResult(api.name, domainSubtitles) }
    }

    private suspend fun executeSearchBased(
        api: MainAPI,
        tmdbId: String,
        mediaType: String,
        season: Int?,
        episode: Int?,
    ): List<PluginRuntimeResult> {
        val info = fetchTmdbTitleInfo(tmdbId, mediaType) ?: return emptyList()
        val title = info.title
        val year = info.year

        val candidateTitles = buildList {
            add(title)
            info.originalTitle?.takeIf { !it.equals(title, ignoreCase = true) }?.let(::add)
            info.alternativeTitles
                .asSequence()
                .filter { it.isNotBlank() && isLatinScript(it) }
                .distinctBy { it.lowercase() }
                .filter { alt -> none { it.equals(alt, ignoreCase = true) } }
                .take(MAX_ALT_TITLES)
                .forEach(::add)
        }

        var outcome = trySearch(api, title)
        var searchResults = outcome.items
        var hostDead = outcome.hostUnreachable
        var unsupported = outcome.unsupported

        if (searchResults.isNullOrEmpty() && !hostDead && !unsupported && title.contains(Regex("[:\\-–—]"))) {
            val simplified = title.replace(Regex("[:\\-–—]"), " ").replace(Regex("\\s+"), " ").trim()
            outcome = trySearch(api, simplified)
            searchResults = outcome.items
            if (outcome.hostUnreachable) hostDead = true
            if (outcome.unsupported) unsupported = true
        }

        if (searchResults.isNullOrEmpty() && !hostDead && !unsupported) {
            val alts = candidateTitles.drop(1)
            if (alts.isNotEmpty()) {
                val altOutcomes = coroutineScope {
                    alts.map { alt -> async { alt to trySearch(api, alt) } }.awaitAll()
                }
                if (altOutcomes.any { it.second.hostUnreachable }) hostDead = true
                if (altOutcomes.any { it.second.unsupported }) unsupported = true
                if (!hostDead && !unsupported) {
                    altOutcomes.firstOrNull { !it.second.items.isNullOrEmpty() }?.let { (_, o) ->
                        searchResults = o.items
                    }
                }
            }
        }

        if (searchResults.isNullOrEmpty()) return emptyList()

        val bestMatch = findBestMatch(searchResults, candidateTitles, year, mediaType) ?: return emptyList()
        val loadResponse = runCatching { api.load(bestMatch.url) }.getOrNull() ?: return emptyList()
        val data = extractData(loadResponse, season, episode) ?: return emptyList()

        val links = Collections.synchronizedList(mutableListOf<ExtractorLink>())
        val subtitles = Collections.synchronizedList(mutableListOf<SubtitleFile>())

        withTimeoutOrNull(LOADLINKS_TIMEOUT_MS) {
            runCatching {
                api.loadLinks(
                    data = data,
                    isCasting = false,
                    subtitleCallback = { subtitles.add(it) },
                    callback = { links.add(it) },
                )
            }
        }

        val domainSubtitles = subtitles.toDomainSubtitles()
        return links.filterValid().map { it.toPluginRuntimeResult(api.name, domainSubtitles) }
    }

    private data class SearchOutcome(
        val items: List<SearchResponse>?,
        val hostUnreachable: Boolean = false,
        val unsupported: Boolean = false,
    )

    private suspend fun trySearch(api: MainAPI, query: String): SearchOutcome = try {
        SearchOutcome(api.search(query, 1)?.items)
    } catch (_: UnknownHostException) {
        SearchOutcome(null, hostUnreachable = true)
    } catch (_: NotImplementedError) {
        SearchOutcome(null, unsupported = true)
    } catch (_: Throwable) {
        SearchOutcome(null)
    }

    private fun getSearchResponseYear(result: SearchResponse): Int? = when (result) {
        is MovieSearchResponse -> result.year
        is TvSeriesSearchResponse -> result.year
        is AnimeSearchResponse -> result.year
        else -> null
    }

    private fun findBestMatch(
        results: List<SearchResponse>,
        candidateTitles: List<String>,
        targetYear: Int?,
        mediaType: String,
    ): SearchResponse? {
        val isMovie = TmdbService.normalizeMediaType(mediaType) == "movie"
        val movieTypes = setOf(TvType.Movie, TvType.AnimeMovie, TvType.Documentary)
        val tvTypes = setOf(TvType.TvSeries, TvType.Anime, TvType.OVA, TvType.Cartoon, TvType.AsianDrama)
        val catchAllTvTypes = setOf(TvType.Anime, TvType.OVA, TvType.AsianDrama)

        return results
            .mapNotNull { result ->
                val resultType = result.type
                val resultYear = getSearchResponseYear(result)
                val titleSimilarity = candidateTitles.maxOf { calculateSimilarity(result.name, it) }
                val isExactTitle = titleSimilarity >= 0.95

                if (resultType != null && !isExactTitle) {
                    val typeOk = if (isMovie) resultType in movieTypes else resultType in tvTypes
                    if (!typeOk) return@mapNotNull null
                }
                if (!isMovie && resultType in catchAllTvTypes && titleSimilarity < 0.9) {
                    return@mapNotNull null
                }
                if (targetYear != null && resultYear != null && kotlin.math.abs(targetYear - resultYear) > 1) {
                    return@mapNotNull null
                }

                val yearBonus = if (targetYear != null && resultYear == targetYear) 0.15 else 0.0
                val typeBonus = when {
                    resultType == null -> 0.0
                    isMovie && resultType in movieTypes -> 0.05
                    !isMovie && resultType in tvTypes -> 0.05
                    else -> 0.0
                }
                result to (titleSimilarity + yearBonus + typeBonus)
            }
            .filter { it.second >= MIN_TITLE_SIMILARITY }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun extractData(
        response: LoadResponse,
        season: Int?,
        episode: Int?,
    ): String? = when (response) {
        is MovieLoadResponse -> response.dataUrl
        is LiveStreamLoadResponse -> response.dataUrl
        is TvSeriesLoadResponse -> findEpisode(response.episodes, season, episode)?.data
        is AnimeLoadResponse -> findEpisode(response.episodes.values.flatten(), season, episode)?.data
        else -> null
    }

    private fun findEpisode(episodes: List<Episode>, season: Int?, episode: Int?): Episode? {
        if (episodes.isEmpty()) return null
        if (episode == null) return episodes.firstOrNull()
        if (season != null) {
            episodes.firstOrNull { it.season == season && it.episode == episode }?.let { return it }
            return null
        }
        return episodes.firstOrNull { it.episode == episode && it.season == null }
            ?: episodes.firstOrNull { it.episode == episode }
    }

    private fun isLatinScript(s: String): Boolean {
        val letters = s.filter(Char::isLetter)
        if (letters.isEmpty()) return true
        val latinCount = letters.count { c ->
            when (Character.UnicodeBlock.of(c)) {
                Character.UnicodeBlock.BASIC_LATIN,
                Character.UnicodeBlock.LATIN_1_SUPPLEMENT,
                Character.UnicodeBlock.LATIN_EXTENDED_A,
                Character.UnicodeBlock.LATIN_EXTENDED_B,
                Character.UnicodeBlock.LATIN_EXTENDED_ADDITIONAL -> true
                else -> false
            }
        }
        return latinCount.toDouble() / letters.length >= 0.7
    }

    private fun calculateSimilarity(s1: String, s2: String): Double {
        val a = s1.lowercase().trim()
        val b = s2.lowercase().trim()
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0

        val aNorm = normalizeTitleForMatch(a)
        val bNorm = normalizeTitleForMatch(b)
        if (aNorm == bNorm) return 0.95
        if (aNorm.isEmpty() || bNorm.isEmpty()) return 0.0

        if (aNorm.contains(bNorm) || bNorm.contains(aNorm)) {
            val shortLen = minOf(aNorm.length, bNorm.length).toDouble()
            val longLen = maxOf(aNorm.length, bNorm.length).toDouble()
            if (shortLen / longLen >= 0.8) return 0.85
        }

        val distance = levenshteinDistance(aNorm, bNorm)
        val maxLen = maxOf(aNorm.length, bNorm.length)
        return 1.0 - (distance.toDouble() / maxLen)
    }

    private fun normalizeTitleForMatch(lowered: String): String = lowered
        .replace(Regex("\\(\\d{4}\\)"), " ")
        .replace(Regex("\\b\\d{4}\\b"), " ")
        .replace(Regex("\\b(temporada|season)\\s*\\d+\\b"), " ")
        .replace(Regex("\\b[st]\\d{1,2}\\b"), " ")
        .replace(Regex("\\b(part|parte)\\s*\\d+\\b"), " ")
        .replace(Regex("\\b(latino|castellano|subtitulado|sub\\s*espa(ñ|n)ol|espa(ñ|n)ol|dual|vose|vostfr|subbed|dubbed)\\b"), " ")
        .replace(Regex("[:\\-–—]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val m = s1.length
        val n = s2.length
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[m][n]
    }

    private fun List<ExtractorLink>.filterValid(): List<ExtractorLink> = filter { link ->
        val url = link.url
        url.isNotBlank() &&
            url != "error" &&
            url != "null" &&
            (url.startsWith("http://") || url.startsWith("https://"))
    }

    private fun List<SubtitleFile>.toDomainSubtitles(): List<PluginSubtitleResult> = mapNotNull { file ->
        val subUrl = file.url.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val lang = file.lang.takeIf { it.isNotBlank() } ?: "Unknown"
        val fileHeaders = runCatching {
            val prop = file.javaClass.methods.find { it.name == "getHeaders" }
            @Suppress("UNCHECKED_CAST")
            prop?.invoke(file) as? Map<String, String>
        }.getOrNull()?.ifEmpty { null }

        PluginSubtitleResult(
            url = subUrl,
            language = lang,
            name = lang,
            headers = fileHeaders,
        )
    }

    private fun ExtractorLink.toPluginRuntimeResult(
        providerName: String,
        subtitles: List<PluginSubtitleResult>,
    ): PluginRuntimeResult {
        val qualityStr = Qualities.getStringByInt(quality).ifEmpty { null }
        val streamType = when (type) {
            ExtractorLinkType.M3U8 -> "hls"
            ExtractorLinkType.DASH -> "dash"
            else -> null
        }
        val allHeaders = buildMap {
            putAll(headers)
            if (referer.isNotBlank()) put("Referer", referer)
        }
        return PluginRuntimeResult(
            title = name,
            name = source,
            url = url,
            quality = qualityStr,
            type = streamType,
            headers = allHeaders.ifEmpty { null },
            provider = providerName,
            subtitles = subtitles.ifEmpty { null },
        )
    }
}
