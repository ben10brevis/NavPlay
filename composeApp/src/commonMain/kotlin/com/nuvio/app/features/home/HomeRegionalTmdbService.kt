package com.nuvio.app.features.home

import co.touchlab.kermit.Logger
import com.nuvio.app.core.ui.appearance.NavPlayContentRegion
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.buildTmdbUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

internal data class HomeRegionalContent(
    val region: NavPlayContentRegion,
    val heroItems: List<MetaPreview> = emptyList(),
    val sections: List<HomeCatalogSection> = emptyList(),
)

internal object HomeRegionalTmdbService {
    private val log = Logger.withTag("HomeRegionalTmdb")
    private val json = Json { ignoreUnknownKeys = true }
    private val cacheMutex = Mutex()
    private val cache = mutableMapOf<NavPlayContentRegion, HomeRegionalContent>()

    suspend fun loadRegionalContent(region: NavPlayContentRegion): HomeRegionalContent? {
        if (region == NavPlayContentRegion.DEFAULT) return null
        cacheMutex.withLock {
            cache[region]?.let { return it }
        }
        val apiKey = TmdbSettingsRepository.effectiveApiKey()
        if (apiKey.isBlank()) return null

        return withContext(Dispatchers.Default) {
            val queries = queriesForRegion(region)
            val sections = coroutineScope {
                queries.map { spec ->
                    async {
                        val items = fetchDiscoverItems(
                            apiKey = apiKey,
                            endpoint = spec.endpoint,
                            mediaType = spec.mediaType,
                            query = spec.query,
                        )
                        if (items.isEmpty()) {
                            null
                        } else {
                            HomeCatalogSection(
                                key = "navplay_region_${region.name.lowercase()}_${spec.id}",
                                title = spec.title,
                                subtitle = region.displayName,
                                addonName = "TMDB",
                                target = CatalogTarget.Addon(
                                    manifestUrl = "tmdb://navplay-region",
                                    contentType = if (spec.mediaType == "tv") "series" else "movie",
                                    catalogId = "navplay_${region.name.lowercase()}_${spec.id}",
                                ),
                                items = items,
                                availableItemCount = items.size,
                                hasMore = false,
                            )
                        }
                    }
                }.mapNotNull { it.await() }
            }

            val heroCandidates = sections
                .asSequence()
                .flatMap { it.items.asSequence() }
                .filter { !it.banner.isNullOrBlank() && !it.poster.isNullOrBlank() }
                .distinctBy { it.stableKey() }
                .take(8)
                .toList()

            val result = HomeRegionalContent(
                region = region,
                heroItems = heroCandidates,
                sections = sections,
            )
            if (sections.isNotEmpty()) {
                cacheMutex.withLock {
                    cache[region] = result
                }
            }
            result
        }
    }

    fun prioritizeAddonItemsForRegion(
        items: List<MetaPreview>,
        region: NavPlayContentRegion,
    ): List<MetaPreview> {
        if (region == NavPlayContentRegion.DEFAULT || items.size <= 1) return items
        val preferredCodes = region.preferredLanguageCodes()
        if (preferredCodes.isEmpty()) return items
        return items.sortedByDescending { item ->
            val lang = item.language?.trim()?.lowercase().orEmpty()
            if (preferredCodes.any { code -> lang == code || lang.startsWith("$code-") }) 1 else 0
        }
    }

    private suspend fun fetchDiscoverItems(
        apiKey: String,
        endpoint: String,
        mediaType: String,
        query: Map<String, String>,
    ): List<MetaPreview> = runCatching {
        val url = buildTmdbUrl(endpoint = endpoint, apiKey = apiKey, query = query)
        val raw = httpGetText(url)
        val response = json.decodeFromString<TmdbDiscoverResponse>(raw)
        response.results.mapNotNull { item ->
            item.toMetaPreview(mediaType = mediaType)
        }
    }.onFailure { error ->
        log.w(error) { "Failed TMDB discover query: $endpoint" }
    }.getOrDefault(emptyList())

    private fun queriesForRegion(region: NavPlayContentRegion): List<RegionalQuerySpec> = when (region) {
        NavPlayContentRegion.DEFAULT -> emptyList()

        NavPlayContentRegion.PAN_INDIAN -> listOf(
            RegionalQuerySpec(
                id = "pan_indian_movies",
                title = "Pan-Indian Blockbusters",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_original_language" to "hi|te|ta|kn|ml",
                    "with_origin_country" to "IN",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "10",
                ),
            ),
            RegionalQuerySpec(
                id = "pan_indian_trending",
                title = "New & Popular in India",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_origin_country" to "IN",
                    "sort_by" to "primary_release_date.desc",
                    "vote_count.gte" to "5",
                ),
            ),
            RegionalQuerySpec(
                id = "pan_indian_series",
                title = "Indian Web Series",
                endpoint = "discover/tv",
                mediaType = "tv",
                query = mapOf(
                    "with_origin_country" to "IN",
                    "sort_by" to "popularity.desc",
                ),
            ),
        )

        NavPlayContentRegion.SOUTH_INDIAN -> listOf(
            RegionalQuerySpec(
                id = "south_indian_movies",
                title = "South Indian Cinema (TE · TA · ML · KN)",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_original_language" to "te|ta|ml|kn",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "5",
                ),
            ),
            RegionalQuerySpec(
                id = "south_indian_top_rated",
                title = "Top Rated South Indian",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_original_language" to "te|ta|ml|kn",
                    "sort_by" to "vote_average.desc",
                    "vote_count.gte" to "40",
                ),
            ),
            RegionalQuerySpec(
                id = "south_indian_series",
                title = "South Indian Series",
                endpoint = "discover/tv",
                mediaType = "tv",
                query = mapOf(
                    "with_original_language" to "te|ta|ml|kn",
                    "sort_by" to "popularity.desc",
                ),
            ),
        )

        NavPlayContentRegion.TELUGU -> listOf(
            RegionalQuerySpec(
                id = "telugu_originals",
                title = "Telugu Cinema",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_original_language" to "te",
                    "sort_by" to "popularity.desc",
                ),
            ),
            RegionalQuerySpec(
                id = "telugu_dubbed_pan_india",
                title = "Telugu Dubbed & Pan-Indian Hits",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_origin_country" to "IN",
                    "with_original_language" to "ta|hi|kn|ml",
                    "language" to "te-IN",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "15",
                ),
            ),
            RegionalQuerySpec(
                id = "telugu_dubbed_global",
                title = "Global Blockbusters (Telugu Info & Dubs)",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "language" to "te-IN",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "500",
                ),
            ),
            RegionalQuerySpec(
                id = "telugu_series",
                title = "Telugu & Dubbed Series",
                endpoint = "discover/tv",
                mediaType = "tv",
                query = mapOf(
                    "with_original_language" to "te|ta|hi|ml|kn",
                    "language" to "te-IN",
                    "sort_by" to "popularity.desc",
                ),
            ),
        )

        NavPlayContentRegion.TAMIL -> listOf(
            RegionalQuerySpec(
                id = "tamil_originals",
                title = "Tamil Cinema",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_original_language" to "ta",
                    "sort_by" to "popularity.desc",
                ),
            ),
            RegionalQuerySpec(
                id = "tamil_dubbed_hits",
                title = "Tamil Dubbed & Pan-Indian Hits",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_origin_country" to "IN",
                    "with_original_language" to "te|hi|ml|kn",
                    "language" to "ta-IN",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "15",
                ),
            ),
            RegionalQuerySpec(
                id = "tamil_series",
                title = "Tamil & Dubbed Series",
                endpoint = "discover/tv",
                mediaType = "tv",
                query = mapOf(
                    "with_original_language" to "ta|te|hi|ml",
                    "language" to "ta-IN",
                    "sort_by" to "popularity.desc",
                ),
            ),
        )

        NavPlayContentRegion.HINDI -> listOf(
            RegionalQuerySpec(
                id = "hindi_originals",
                title = "Hindi Cinema",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_original_language" to "hi",
                    "sort_by" to "popularity.desc",
                ),
            ),
            RegionalQuerySpec(
                id = "hindi_dubbed_south",
                title = "Hindi Dubbed South & Pan-Indian Hits",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf(
                    "with_origin_country" to "IN",
                    "with_original_language" to "te|ta|kn|ml",
                    "language" to "hi-IN",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "20",
                ),
            ),
            RegionalQuerySpec(
                id = "hindi_series",
                title = "Hindi & Dubbed Series",
                endpoint = "discover/tv",
                mediaType = "tv",
                query = mapOf(
                    "with_original_language" to "hi|te|ta",
                    "language" to "hi-IN",
                    "sort_by" to "popularity.desc",
                ),
            ),
        )

        NavPlayContentRegion.MALAYALAM -> listOf(
            RegionalQuerySpec(
                id = "malayalam_movies",
                title = "Malayalam Cinema",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf("with_original_language" to "ml", "sort_by" to "popularity.desc"),
            ),
            RegionalQuerySpec(
                id = "malayalam_top_rated",
                title = "Top Rated Malayalam",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf("with_original_language" to "ml", "sort_by" to "vote_average.desc", "vote_count.gte" to "25"),
            ),
        )

        NavPlayContentRegion.KANNADA -> listOf(
            RegionalQuerySpec(
                id = "kannada_movies",
                title = "Kannada Cinema",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf("with_original_language" to "kn", "sort_by" to "popularity.desc"),
            ),
            RegionalQuerySpec(
                id = "kannada_top_rated",
                title = "Top Rated Kannada",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf("with_original_language" to "kn", "sort_by" to "vote_average.desc", "vote_count.gte" to "20"),
            ),
        )

        NavPlayContentRegion.ANIME -> listOf(
            RegionalQuerySpec(
                id = "anime_series",
                title = "Popular Anime Series",
                endpoint = "discover/tv",
                mediaType = "tv",
                query = mapOf("with_original_language" to "ja", "with_genres" to "16", "sort_by" to "popularity.desc"),
            ),
            RegionalQuerySpec(
                id = "anime_movies",
                title = "Anime Movies",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf("with_original_language" to "ja", "with_genres" to "16", "sort_by" to "popularity.desc"),
            ),
        )

        NavPlayContentRegion.HOLLYWOOD_EN -> listOf(
            RegionalQuerySpec(
                id = "hollywood_movies",
                title = "Popular Hollywood Movies",
                endpoint = "discover/movie",
                mediaType = "movie",
                query = mapOf("with_original_language" to "en", "sort_by" to "popularity.desc", "vote_count.gte" to "100"),
            ),
            RegionalQuerySpec(
                id = "hollywood_series",
                title = "Popular English Series",
                endpoint = "discover/tv",
                mediaType = "tv",
                query = mapOf("with_original_language" to "en", "sort_by" to "popularity.desc", "vote_count.gte" to "50"),
            ),
        )
    }

    private fun NavPlayContentRegion.preferredLanguageCodes(): Set<String> = when (this) {
        NavPlayContentRegion.DEFAULT -> emptySet()
        NavPlayContentRegion.PAN_INDIAN -> setOf("hi", "te", "ta", "kn", "ml")
        NavPlayContentRegion.SOUTH_INDIAN -> setOf("te", "ta", "ml", "kn")
        NavPlayContentRegion.TELUGU -> setOf("te", "ta", "hi", "kn", "ml")
        NavPlayContentRegion.TAMIL -> setOf("ta", "te", "ml", "hi")
        NavPlayContentRegion.HINDI -> setOf("hi", "te", "ta")
        NavPlayContentRegion.MALAYALAM -> setOf("ml")
        NavPlayContentRegion.KANNADA -> setOf("kn")
        NavPlayContentRegion.ANIME -> setOf("ja")
        NavPlayContentRegion.HOLLYWOOD_EN -> setOf("en")
    }

    private data class RegionalQuerySpec(
        val id: String,
        val title: String,
        val endpoint: String,
        val mediaType: String,
        val query: Map<String, String>,
    )

    @Serializable
    private data class TmdbDiscoverResponse(
        val results: List<TmdbDiscoverItem> = emptyList(),
    )

    @Serializable
    private data class TmdbDiscoverItem(
        val id: Int,
        val title: String? = null,
        val name: String? = null,
        @SerialName("original_title") val originalTitle: String? = null,
        @SerialName("original_name") val originalName: String? = null,
        @SerialName("poster_path") val posterPath: String? = null,
        @SerialName("backdrop_path") val backdropPath: String? = null,
        val overview: String? = null,
        @SerialName("release_date") val releaseDate: String? = null,
        @SerialName("first_air_date") val firstAirDate: String? = null,
        val popularity: Double? = null,
        @SerialName("vote_average") val voteAverage: Double? = null,
        @SerialName("vote_count") val voteCount: Int? = null,
        @SerialName("original_language") val originalLanguage: String? = null,
    ) {
        fun toMetaPreview(mediaType: String): MetaPreview? {
            val resolvedTitle = title?.takeIf { it.isNotBlank() }
                ?: name?.takeIf { it.isNotBlank() }
                ?: originalTitle?.takeIf { it.isNotBlank() }
                ?: originalName?.takeIf { it.isNotBlank() }
                ?: return null
            val posterUrl = posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w500$it" }
                ?: return null
            val bannerUrl = backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w1280$it" }
            val rawDate = releaseDate?.takeIf { it.isNotBlank() } ?: firstAirDate?.takeIf { it.isNotBlank() }
            val ratingText = voteAverage?.takeIf { it > 0.0 }?.let {
                val tenths = (it * 10.0).roundToInt()
                "${tenths / 10}.${tenths % 10}"
            }
            return MetaPreview(
                id = "tmdb:$id",
                type = if (mediaType == "tv") "series" else "movie",
                name = resolvedTitle,
                poster = posterUrl,
                banner = bannerUrl,
                posterShape = PosterShape.Poster,
                description = overview,
                releaseInfo = rawDate?.take(4),
                rawReleaseDate = rawDate,
                popularity = popularity,
                voteCount = voteCount,
                imdbRating = ratingText,
                rawPosterUrl = posterUrl,
                language = originalLanguage,
            )
        }
    }
}
