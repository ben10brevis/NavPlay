/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord) — GPL-3.0.
 * Preserves BitChord's InnerTube WEB_REMIX + InnerTubeX stream resolution architecture
 * for native integration into NavPlay's NavTune experience.
 */
package com.nuvio.app.features.navtune.engine

import android.content.Context
import android.util.Log
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.models.YouTubeLocale
import com.nuvio.app.features.navtune.NavTuneAlbum
import com.nuvio.app.features.navtune.NavTuneAlbumDetail
import com.nuvio.app.features.navtune.NavTuneArtist
import com.nuvio.app.features.navtune.NavTuneArtistDetail
import com.nuvio.app.features.navtune.NavTuneHomeFeed
import com.nuvio.app.features.navtune.NavTuneHomeShelf
import com.nuvio.app.features.navtune.NavTuneMoodChip
import com.nuvio.app.features.navtune.NavTunePlaylist
import com.nuvio.app.features.navtune.NavTuneSearchFilter
import com.nuvio.app.features.navtune.NavTuneSearchResults
import com.nuvio.app.features.navtune.NavTuneShelfItem
import com.nuvio.app.features.navtune.NavTuneSong
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal data class ResolvedAudioStream(
    val videoId: String,
    val url: String,
    val kbps: Int,
    val mimeType: String,
    val headers: Map<String, String>,
    val expiresAtMs: Long,
    val availableHeights: List<Int> = emptyList(),
)

internal object NavTuneInnertubeClient {
    private const val TAG = "NavTuneInnertube"
    private const val ORIGIN = "https://music.youtube.com"
    private const val BASE_URL = "https://music.youtube.com/youtubei/v1"
    private const val WEB_REMIX_VERSION = "1.20250414.01.00"
    private const val PLAYER_CONFIG_URL =
        "https://raw.githubusercontent.com/MetrolistGroup/innertubex-config/main/player-config.json"

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    val okHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        val youtubeIpv4Dns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val all = Dns.SYSTEM.lookup(hostname)
                val h = hostname.lowercase()
                val isYt = h.endsWith("googlevideo.com") ||
                    h.endsWith("youtube.com") ||
                    h.endsWith("youtubei.googleapis.com") ||
                    h.endsWith("ytimg.com")
                if (!isYt) return all
                val ipv4 = all.filterIsInstance<Inet4Address>()
                return ipv4.ifEmpty { all }
            }
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .dns(youtubeIpv4Dns)
            .protocols(listOf(Protocol.HTTP_1_1, Protocol.HTTP_2))
            .retryOnConnectionFailure(true)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val httpClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine { preconfigured = okHttpClient }
            install(ContentNegotiation) { json(json) }
            install(HttpTimeout) {
                requestTimeoutMillis = 25_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 20_000
            }
            expectSuccess = false
        }
    }

    @Volatile
    var cookie: String? = null

    @Volatile
    var visitorData: String? = null

    @Volatile
    var dataSyncId: String? = null

    private var appContext: Context? = null
    private var playerDir: File? = null

    private val logger = InnerTubeLogger { event ->
        if (event.level == InnerTubeLogLevel.WARN || event.level == InnerTubeLogLevel.ERROR) {
            Log.w(TAG, "ITX ${event.tag}: ${event.message}")
        }
    }

    private val configRepository = object : PlayerConfigRepository {
        private val prefs by lazy {
            appContext?.getSharedPreferences("navtune_itx_config", Context.MODE_PRIVATE)
        }
        override val enabled: Boolean get() = prefs != null
        override val sourceUrl: String = PLAYER_CONFIG_URL
        override val defaultSourceUrl: String = PLAYER_CONFIG_URL
        override var cachedJson: String
            get() = prefs?.getString("json", "").orEmpty()
            set(value) { prefs?.edit()?.putString("json", value)?.apply() }
        override var cachedAtMs: Long
            get() = prefs?.getLong("cached_at_ms", 0L) ?: 0L
            set(value) { prefs?.edit()?.putLong("cached_at_ms", value)?.apply() }
        override var cachedSourceUrl: String
            get() = prefs?.getString("source_url", "").orEmpty()
            set(value) { prefs?.edit()?.putString("source_url", value)?.apply() }
        override var cachedEtag: String
            get() = prefs?.getString("etag", "").orEmpty()
            set(value) { prefs?.edit()?.putString("etag", value)?.apply() }
    }

    private val innerTube by lazy { InnerTube(httpClient, logger = logger) }
    private val remoteStore by lazy { RemotePlayerConfigStore(httpClient, configRepository, logger) }
    private val cipherService by lazy { YouTubeCipherService(httpClient, remoteStore, logger) }
    private val webViewSupported by lazy {
        runCatching { android.webkit.CookieManager.getInstance() }.isSuccess
    }
    private val poTokenGenerator by lazy {
        com.nuvio.app.features.navtune.engine.potoken.PoTokenGenerator(
            createMinter = {
                com.nuvio.app.features.navtune.engine.potoken.PoTokenWebView.getNewPoTokenGenerator(
                    requireNotNull(appContext) { "NavTuneInnertubeClient.init must be called first" },
                )
            },
            available = { appContext != null && webViewSupported },
        )
    }
    private val tokenProvider: TokenProvider by lazy { poTokenGenerator.asTokenProvider() }
    private val extractor by lazy {
        InnerTubeExtractor(
            configParser = YtConfigParserImpl(httpClient, innerTube, remoteStore, logger),
            cipherService = cipherService,
            innerTube = innerTube,
            tokenProvider = tokenProvider,
            logger = logger,
        )
    }

    private val streamCache = ConcurrentHashMap<String, ResolvedAudioStream>()
    private val videoStreamCache = ConcurrentHashMap<String, ResolvedAudioStream>()

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        runCatching {
            val conscryptClass = Class.forName("org.conscrypt.Conscrypt")
            val newProvider = conscryptClass.getMethod("newProvider").invoke(null) as java.security.Provider
            java.security.Security.insertProviderAt(newProvider, 1)
        }
        playerDir = File(context.filesDir, "navtune_itx_players").apply { mkdirs() }
        CoroutineScope(Dispatchers.IO).launch {
            cipherService.setPreprocessedPlayerCache(
                read = { key -> playerDir?.let { File(it, key) }?.takeIf { it.isFile }?.readText() },
                write = { key, value ->
                    val dir = playerDir ?: return@setPreprocessedPlayerCache
                    val file = File(dir, key)
                    if (value == null) file.delete()
                    else File(dir, "$key.tmp").apply { writeText(value) }.renameTo(file)
                },
            )
            runCatching {
                val (gl, hl) = currentLocale()
                innerTube.cookie = cookie
                innerTube.visitorData = visitorData
                innerTube.locale = YouTubeLocale(gl = gl, hl = hl)
                extractor.prewarm()
            }.onFailure { err ->
                Log.w(TAG, "InnerTubeX prewarm failed: ${err.message}")
            }
        }
    }

    private fun currentLocale(): Pair<String, String> {
        val loc = Locale.getDefault()
        val gl = loc.country.takeIf { it.length == 2 } ?: "US"
        val hl = loc.language.takeIf { it.isNotBlank() } ?: "en"
        return gl to hl
    }

    private fun sapisidHashHeader(cookieHeader: String): String? {
        val sapisid = cookieHeader.split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("SAPISID=") || it.startsWith("__Secure-3PAPISID=") }
            ?.substringAfter('=')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val ts = (System.currentTimeMillis() / 1000L).toString()
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$ts $sapisid $ORIGIN".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$digest"
    }

    private fun buildWebRemixContext(): JsonObject {
        val (gl, hl) = currentLocale()
        return buildJsonObject {
            putJsonObject("client") {
                put("clientName", "WEB_REMIX")
                put("clientVersion", WEB_REMIX_VERSION)
                put("gl", gl)
                put("hl", hl)
                visitorData?.takeIf { it.isNotBlank() }?.let { put("visitorData", it) }
            }
            dataSyncId?.takeIf { it.isNotBlank() }?.let { syncId ->
                putJsonObject("user") {
                    put("onBehalfOfUser", syncId)
                }
            }
        }
    }

    private suspend fun postWebRemix(endpoint: String, body: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val response = httpClient.post("$BASE_URL/$endpoint") {
            parameter("prettyPrint", "false")
            contentType(ContentType.Application.Json)
            header("Origin", ORIGIN)
            header("Referer", "$ORIGIN/")
            header("X-YouTube-Client-Name", "67")
            header("X-YouTube-Client-Version", WEB_REMIX_VERSION)
            header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36")
            cookie?.takeIf { it.isNotBlank() }?.let { ck ->
                header("Cookie", ck)
                sapisidHashHeader(ck)?.let { auth -> header("Authorization", auth) }
            }
            setBody(
                buildJsonObject {
                    put("context", buildWebRemixContext())
                    body.forEach { (k, v) -> put(k, v) }
                },
            )
        }
        val text = response.bodyAsText()
        val parsed = json.parseToJsonElement(text).jsonObject
        if (response.status.value !in 200..299 || parsed["contents"] == null) {
            Log.w(TAG, "postWebRemix($endpoint) status=${response.status.value} body=${text.take(260)}")
        }
        if (visitorData.isNullOrBlank()) {
            parsed["responseContext"]?.jsonObject?.get("visitorData")?.jsonPrimitive?.contentOrNull?.let {
                visitorData = it
            }
        }
        parsed
    }

    suspend fun fetchHomeFeed(chipParams: String? = null): Result<NavTuneHomeFeed> = runCatching {
        val baseRoot = postWebRemix(
            "browse",
            buildJsonObject {
                put("browseId", "FEmusic_home")
                chipParams?.takeIf { it.isNotBlank() }?.let { put("params", it) }
            },
        )
        val chips = parseChips(baseRoot)
        val baseShelves = parseShelves(baseRoot)

        // Authenticated library shelves are fetched separately from the public home feed.
        // Each endpoint is best-effort: an unsupported/changed InnerTube browse ID must
        // never prevent the normal recommendations page from loading.
        val personalShelves = if (chipParams != null || cookie.isNullOrBlank()) {
            emptyList()
        } else {
            fetchPersonalLibraryShelves()
        }

        val regionalShelves = if (chipParams == null) {
            supervisorScope {
                REGIONAL_SHELF_QUERIES.chunked(4).flatMap { batch ->
                    batch.map { (title, query) ->
                        async {
                            runCatching {
                                val songs = search(query, NavTuneSearchFilter.ALL).getOrNull()?.songs.orEmpty()
                                if (songs.isEmpty()) null else NavTuneHomeShelf(
                                    title = title,
                                    items = songs.take(14).map { song ->
                                        NavTuneShelfItem.SongItem(song)
                                    },
                                )
                            }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }
            }
        } else {
            emptyList()
        }

        Log.d(TAG, "fetchHomeFeed: chips=${chips.size}, base=${baseShelves.size}, regional=${regionalShelves.size}")
        NavTuneHomeFeed(
            chips = chips,
            shelves = (personalShelves + baseShelves + regionalShelves).distinctBy { shelf ->
                shelf.title.lowercase() to shelf.items.mapNotNull { item ->
                    when (item) {
                        is NavTuneShelfItem.SongItem -> item.song.id
                        is NavTuneShelfItem.AlbumItem -> item.album.id
                        is NavTuneShelfItem.ArtistItem -> item.artist.id
                        is NavTuneShelfItem.PlaylistItem -> item.playlist.id
                    }
                }.toSet()
            },
        )
    }

    private suspend fun fetchPersonalLibraryShelves(): List<NavTuneHomeShelf> = supervisorScope {
        val endpoints = listOf(
            "FEmusic_liked_videos",
            "FEmusic_library_playlists",
            "FEmusic_library_albums",
            "FEmusic_library_artists",
            "FEmusic_history",
        )
        val responses = endpoints.map { browseId ->
            async {
                runCatching {
                    postWebRemix("browse", buildJsonObject { put("browseId", browseId) })
                }.getOrNull()
            }
        }.awaitAll()

        val shelves = mutableListOf<NavTuneHomeShelf>()
        responses.forEachIndexed { index, root ->
            if (root == null) return@forEachIndexed
            when (endpoints[index]) {
                "FEmusic_liked_videos" -> {
                    val songs = collectResponsiveItems(root)
                        .mapNotNull { parseSongFromResponsiveItem(it) }
                        .distinctBy { it.id }
                    if (songs.isNotEmpty()) {
                        shelves += NavTuneHomeShelf(
                            title = "Your Liked Songs",
                            items = songs.take(30).map { NavTuneShelfItem.SongItem(it) },
                        )
                    }
                }
                "FEmusic_history" -> {
                    val songs = collectResponsiveItems(root)
                        .mapNotNull { parseSongFromResponsiveItem(it) }
                        .distinctBy { it.id }
                    if (songs.isNotEmpty()) {
                        shelves += NavTuneHomeShelf(
                            title = "Your YouTube Music History",
                            items = songs.take(20).map { NavTuneShelfItem.SongItem(it) },
                        )
                    }
                }
                "FEmusic_library_playlists" -> {
                    val results = parseSearchResults(root)
                    val playlists = (results.playlists + parseShelves(root).flatMap { shelf ->
                        shelf.items.filterIsInstance<NavTuneShelfItem.PlaylistItem>().map { it.playlist }
                    }).distinctBy { it.id }
                    if (playlists.isNotEmpty()) {
                        shelves += NavTuneHomeShelf(
                            title = "Your Playlists",
                            items = playlists.take(20).map { NavTuneShelfItem.PlaylistItem(it) },
                        )
                    }
                }
                "FEmusic_library_albums" -> {
                    val results = parseSearchResults(root)
                    val albums = (results.albums + parseShelves(root).flatMap { shelf ->
                        shelf.items.filterIsInstance<NavTuneShelfItem.AlbumItem>().map { it.album }
                    }).distinctBy { it.id }
                    if (albums.isNotEmpty()) {
                        shelves += NavTuneHomeShelf(
                            title = "Your Saved Albums",
                            items = albums.take(20).map { NavTuneShelfItem.AlbumItem(it) },
                        )
                    }
                }
                "FEmusic_library_artists" -> {
                    val results = parseSearchResults(root)
                    val artists = (results.artists + parseShelves(root).flatMap { shelf ->
                        shelf.items.filterIsInstance<NavTuneShelfItem.ArtistItem>().map { it.artist }
                    }).distinctBy { it.id }
                    if (artists.isNotEmpty()) {
                        shelves += NavTuneHomeShelf(
                            title = "Your Artists",
                            items = artists.take(20).map { NavTuneShelfItem.ArtistItem(it) },
                        )
                    }
                }
            }
        }
        shelves
    }

    private val REGIONAL_SHELF_QUERIES = listOf(
        "Trending Telugu" to "Trending Telugu songs",
        "New Telugu" to "New Telugu songs",
        "Trending Hindi" to "Trending Hindi songs",
        "New Hindi" to "New Hindi songs",
        "Trending Tamil" to "Trending Tamil songs",
        "New Tamil" to "New Tamil songs",
        "Trending Malayalam" to "Trending Malayalam songs",
        "New Malayalam" to "New Malayalam songs",
        "Trending Kannada" to "Trending Kannada songs",
        "New Kannada" to "New Kannada songs",
        "Trending Punjabi" to "Trending Punjabi songs",
        "New Punjabi" to "New Punjabi songs",
        "Trending English" to "Trending English songs",
        "New English" to "New English hits",
    )

    suspend fun search(query: String, filter: NavTuneSearchFilter): Result<NavTuneSearchResults> = runCatching {
        val params = when (filter) {
            NavTuneSearchFilter.ALL -> null
            NavTuneSearchFilter.SONGS -> "EgWKAQIIAWoKEAMQBBAJEAoQBQ=="
            NavTuneSearchFilter.ALBUMS -> "EgWKAQIYAWoKEAMQBBAJEAoQBQ=="
            NavTuneSearchFilter.ARTISTS -> "EgWKAQIgAWoKEAMQBBAJEAoQBQ=="
            NavTuneSearchFilter.PLAYLISTS -> "EgWKAQIoAWoKEAMQBBAJEAoQBQ=="
            NavTuneSearchFilter.LOCAL -> return@runCatching NavTuneSearchResults()
        }
        val root = postWebRemix(
            "search",
            buildJsonObject {
                put("query", query)
                params?.let { put("params", it) }
            },
        )
        parseSearchResults(root)
    }

    suspend fun fetchAlbumDetail(albumId: String): Result<NavTuneAlbumDetail> = runCatching {
        val browseId = if (albumId.startsWith("MPREb_") || albumId.startsWith("OLAK")) albumId else albumId
        val root = postWebRemix(
            "browse",
            buildJsonObject { put("browseId", browseId) },
        )
        parseAlbumDetail(albumId, root)
    }

    suspend fun fetchArtistDetail(artistId: String): Result<NavTuneArtistDetail> = runCatching {
        val root = postWebRemix(
            "browse",
            buildJsonObject { put("browseId", artistId) },
        )
        parseArtistDetail(artistId, root)
    }

    suspend fun fetchPlaylistSongs(playlistId: String): Result<NavTunePlaylist> = runCatching {
        val browseId = if (playlistId.startsWith("VL") || playlistId.startsWith("RD") || playlistId.startsWith("MP")) {
            playlistId
        } else {
            "VL$playlistId"
        }
        val root = postWebRemix(
            "browse",
            buildJsonObject { put("browseId", browseId) },
        )
        val title = extractHeaderTitle(root) ?: "Playlist"
        val artwork = extractHeaderArtwork(root)
        val songs = collectResponsiveItems(root).mapNotNull { parseSongFromResponsiveItem(it, artwork) }
        NavTunePlaylist(
            id = playlistId,
            title = title,
            artworkUrl = artwork,
            songs = songs,
            isLocal = false,
        )
    }

    suspend fun fetchRadioQueue(videoId: String): Result<List<NavTuneSong>> = runCatching {
        val root = postWebRemix(
            "next",
            buildJsonObject {
                put("videoId", videoId)
                put("isAudioOnly", true)
            },
        )
        parseNextQueue(root)
    }

    suspend fun fetchLyricsFromYouTube(videoId: String): String? = runCatching {
        val nextRoot = postWebRemix(
            "next",
            buildJsonObject {
                put("videoId", videoId)
                put("isAudioOnly", true)
            },
        )
        val browseId = findLyricsBrowseId(nextRoot) ?: return@runCatching null
        val lyricsRoot = postWebRemix("browse", buildJsonObject { put("browseId", browseId) })
        findRunsTextByKey(lyricsRoot, "musicDescriptionShelfRenderer")
    }.getOrNull()

    suspend fun resolveAudioStream(videoId: String, maxKbps: Int): Result<ResolvedAudioStream> =
        withContext(Dispatchers.IO) {
            val cached = streamCache[videoId]
            val now = System.currentTimeMillis()
            if (cached != null && cached.expiresAtMs > now + 60_000L && cached.kbps <= maxKbps + 32) {
                return@withContext Result.success(cached)
            }

            runCatching {
                val (gl, hl) = currentLocale()
                if (visitorData.isNullOrBlank()) {
                    runCatching {
                        val vResp = postWebRemix("visitor_id", buildJsonObject {})
                        vResp["responseContext"]?.jsonObject?.get("visitorData")?.jsonPrimitive?.contentOrNull?.let {
                            visitorData = it
                        }
                    }
                }
                innerTube.cookie = cookie
                innerTube.visitorData = visitorData
                innerTube.locale = YouTubeLocale(gl = gl, hl = hl)

                val quality = when {
                    maxKbps <= 128 -> AudioQuality.LOW
                    maxKbps == Int.MAX_VALUE -> AudioQuality.HIGH
                    else -> AudioQuality.AUTO
                }
                val hints = ContentHints()
                    .withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = true)

                val extracted = extractor.extract(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = emptySet(),
                    audioQuality = quality,
                    clientPlaybackNonce = generateClientPlaybackNonce(),
                ) ?: throw IllegalStateException("No playable audio stream found for $videoId")

                val headers = buildMap {
                    extracted.headers.forEach { (k, v) -> put(k, v) }
                }
                val resolved = ResolvedAudioStream(
                    videoId = videoId,
                    url = extracted.audioUrl,
                    kbps = (extracted.bitrate ?: 0) / 1000,
                    mimeType = extracted.mimeType ?: "audio/mp4",
                    headers = headers,
                    expiresAtMs = now + 4 * 60 * 60 * 1000L,
                )
                streamCache[videoId] = resolved
                resolved
            }.recoverCatching { primaryErr ->
                if (primaryErr is CancellationException) throw primaryErr
                Log.w(TAG, "InnerTubeX primary failed for $videoId (${primaryErr.message}), trying direct IOS player fallback")
                resolveViaDirectIosPlayer(videoId, maxKbps, now)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Stream resolution failed for $videoId: ${err.message}")
            }
        }

    private suspend fun resolveViaDirectIosPlayer(
        videoId: String,
        maxKbps: Int,
        now: Long,
    ): ResolvedAudioStream {
        val (gl, hl) = currentLocale()
        val iosUserAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
        val response = httpClient.post("https://www.youtube.com/youtubei/v1/player") {
            parameter("prettyPrint", "false")
            contentType(ContentType.Application.Json)
            header("User-Agent", iosUserAgent)
            header("X-YouTube-Client-Name", "5")
            header("X-YouTube-Client-Version", "21.26.4")
            setBody(
                buildJsonObject {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    putJsonObject("context") {
                        putJsonObject("client") {
                            put("clientName", "IOS")
                            put("clientVersion", "21.26.4")
                            put("deviceMake", "Apple")
                            put("deviceModel", "iPhone16,2")
                            put("osName", "iPhone")
                            put("osVersion", "18.3.2.22D82")
                            put("gl", gl)
                            put("hl", hl)
                            visitorData?.takeIf { it.isNotBlank() }?.let { put("visitorData", it) }
                        }
                    }
                },
            )
        }
        val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val streamingData = root["streamingData"]?.jsonObject
            ?: throw IllegalStateException("No streamingData for $videoId")
        val adaptive = streamingData["adaptiveFormats"]?.jsonArray.orEmpty()
        val audioFormats = adaptive.mapNotNull { el ->
            val f = el.jsonObject
            val mime = f["mimeType"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            if (!mime.startsWith("audio/")) return@mapNotNull null
            val url = f["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val bitrate = f["bitrate"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
            Triple(url, bitrate / 1000, mime)
        }
        val picked = audioFormats
            .filter { it.second <= maxKbps }
            .maxByOrNull { it.second }
            ?: audioFormats.minByOrNull { it.second }
            ?: throw IllegalStateException("No direct audio format URLs for $videoId")

        val resolved = ResolvedAudioStream(
            videoId = videoId,
            url = picked.first,
            kbps = picked.second,
            mimeType = picked.third,
            headers = mapOf("User-Agent" to iosUserAgent),
            expiresAtMs = now + 4 * 60 * 60 * 1000L,
        )
        streamCache[videoId] = resolved
        return resolved
    }

    suspend fun resolveVideoStream(
        videoId: String,
        maxHeight: Int = 720,
        excludedClients: Set<String> = emptySet(),
    ): Result<ResolvedAudioStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val cacheKey = "$videoId:$maxHeight"
                if (excludedClients.isEmpty()) {
                    videoStreamCache[cacheKey]?.takeIf { it.expiresAtMs > now + 60_000L }?.let {
                        return@runCatching it
                    }
                } else {
                    videoStreamCache.remove(cacheKey)
                }
                val (gl, hl) = currentLocale()
                innerTube.cookie = cookie
                innerTube.visitorData = visitorData
                innerTube.locale = YouTubeLocale(gl = gl, hl = hl)
                val effectiveCap = if (maxHeight > 0) maxHeight else 1080
                val hints = ContentHints(
                    wantVideo = true,
                    maxVideoHeight = effectiveCap,
                ).withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = true)
                val extracted = runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(2200L) {
                        extractor.extract(
                            videoId = videoId,
                            hints = hints,
                            excludedClients = excludedClients,
                            audioQuality = AudioQuality.LOW,
                            clientPlaybackNonce = generateClientPlaybackNonce(),
                        )
                    }
                }.onFailure { err ->
                    Log.w(TAG, "InnerTubeX video extract failed for $videoId (excluded=$excludedClients): ${err.message}")
                }.getOrNull()
                val vidUrl = extracted?.videoUrl
                if (!vidUrl.isNullOrBlank()) {
                    Log.d(TAG, "resolveVideoStream($videoId): profile=${extracted.profileId}, client=${android.net.Uri.parse(vidUrl).getQueryParameter("c")}")
                    val resolved = ResolvedAudioStream(
                        videoId = videoId,
                        url = vidUrl,
                        kbps = extracted.videoHeight ?: effectiveCap,
                        mimeType = extracted.videoMimeType ?: "video/mp4",
                        headers = extracted.headers,
                        expiresAtMs = now + 4 * 60 * 60 * 1000L,
                        availableHeights = extracted.availableVideoHeights.orEmpty().distinct().sortedDescending(),
                    )
                    videoStreamCache[cacheKey] = resolved
                    return@runCatching resolved
                }

                if ("ANDROID_VR" !in excludedClients) {
                    val vrStream = resolveDirectPlayerVideo(
                        videoId = videoId,
                        maxHeight = effectiveCap,
                        clientName = "ANDROID_VR",
                        clientVersion = "1.65.10",
                        clientId = "28",
                        userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                        extraClientFields = {
                            put("deviceMake", "Oculus")
                            put("deviceModel", "Quest 3")
                            put("osName", "Android")
                            put("osVersion", "12L")
                        },
                    ) ?: resolveDirectPlayerVideo(
                        videoId = videoId,
                        maxHeight = effectiveCap,
                        clientName = "ANDROID_VR",
                        clientVersion = "1.43.32",
                        clientId = "28",
                        userAgent = "com.google.android.apps.youtube.vr.oculus/1.43.32 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2)",
                        extraClientFields = {
                            put("deviceMake", "Oculus")
                            put("deviceModel", "Quest 3")
                            put("osName", "Android")
                            put("osVersion", "12")
                        },
                    )
                    if (vrStream != null) {
                        videoStreamCache[cacheKey] = vrStream
                        return@runCatching vrStream
                    }
                }

                if ("IOS" !in excludedClients) {
                    resolveDirectPlayerVideo(
                        videoId = videoId,
                        maxHeight = effectiveCap,
                        clientName = "IOS",
                        clientVersion = "20.10.4",
                        clientId = "5",
                        userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                        extraClientFields = {
                            put("deviceMake", "Apple")
                            put("deviceModel", "iPhone16,2")
                            put("osName", "iPhone")
                            put("osVersion", "18.3.2.22D82")
                        },
                    )?.let {
                        videoStreamCache[cacheKey] = it
                        return@runCatching it
                    }
                }

                throw IllegalStateException("No playable MP4 video stream for $videoId")
            }
        }

    private suspend fun resolveDirectPlayerVideo(
        videoId: String,
        maxHeight: Int,
        clientName: String,
        clientVersion: String,
        clientId: String,
        userAgent: String,
        extraClientFields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
    ): ResolvedAudioStream? = runCatching {
        val (gl, hl) = currentLocale()
        val response = httpClient.post("https://www.youtube.com/youtubei/v1/player") {
            parameter("prettyPrint", "false")
            contentType(ContentType.Application.Json)
            header("User-Agent", userAgent)
            header("X-YouTube-Client-Name", clientId)
            header("X-YouTube-Client-Version", clientVersion)
            setBody(
                buildJsonObject {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    putJsonObject("context") {
                        putJsonObject("client") {
                            put("clientName", clientName)
                            put("clientVersion", clientVersion)
                            put("gl", gl)
                            put("hl", hl)
                            visitorData?.takeIf { it.isNotBlank() }?.let { put("visitorData", it) }
                            extraClientFields()
                        }
                    }
                },
            )
        }
        val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
        val streamingData = root["streamingData"]?.jsonObject
        if (streamingData == null) {
            Log.w(TAG, "resolveDirectPlayerVideo($videoId, $clientName): no streamingData, status=$status")
            return@runCatching null
        }
        val hlsUrl = streamingData["hlsManifestUrl"]?.jsonPrimitive?.contentOrNull
        if (!hlsUrl.isNullOrBlank()) {
            Log.d(TAG, "resolveDirectPlayerVideo($videoId, $clientName): picked HLS manifest")
            return@runCatching ResolvedAudioStream(
                videoId = videoId,
                url = hlsUrl,
                kbps = 720,
                mimeType = "application/x-mpegURL",
                headers = mapOf("User-Agent" to userAgent),
                expiresAtMs = System.currentTimeMillis() + 4 * 60 * 60 * 1000L,
            )
        }
        val combined = streamingData["adaptiveFormats"]?.jsonArray.orEmpty() +
            streamingData["formats"]?.jsonArray.orEmpty()
        val videoFormats = combined.mapNotNull { el ->
            val f = el.jsonObject
            val mime = f["mimeType"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            if (!mime.startsWith("video/mp4")) return@mapNotNull null
            val url = f["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val height = f["height"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
            val bitrate = f["bitrate"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
            Triple(url, height.coerceAtLeast(bitrate / 1000), mime)
        }
        val picked = videoFormats
            .filter { it.second <= maxHeight }
            .maxByOrNull { it.second }
            ?: videoFormats.minByOrNull { it.second }
        if (picked == null) {
            Log.w(TAG, "resolveDirectPlayerVideo($videoId, $clientName): 0 direct mp4 formats (total=${combined.size}), status=$status")
            return@runCatching null
        }
        val heights = videoFormats.map { it.second }.filter { it in 144..2160 }.distinct().sortedDescending()
        Log.d(TAG, "resolveDirectPlayerVideo($videoId, $clientName): picked ${picked.second}p ${picked.third}")

        ResolvedAudioStream(
            videoId = videoId,
            url = picked.first,
            kbps = picked.second,
            mimeType = picked.third,
            headers = mapOf("User-Agent" to userAgent),
            expiresAtMs = System.currentTimeMillis() + 4 * 60 * 60 * 1000L,
            availableHeights = heights,
        )
    }.getOrNull()

    fun clearStreamCache() {
        streamCache.clear()
        videoStreamCache.clear()
    }

    // ---- InnerTube JSON Parsing Helpers ----

    private fun parseChips(root: JsonObject): List<NavTuneMoodChip> {
        val result = mutableListOf<NavTuneMoodChip>()
        walkObjects(root) { obj ->
            val renderer = obj["chipCloudChipRenderer"]?.jsonObject ?: return@walkObjects
            val title = textOf(renderer["text"]) ?: return@walkObjects
            val params = renderer["navigationEndpoint"]?.jsonObject
                ?.get("browseEndpoint")?.jsonObject
                ?.get("params")?.jsonPrimitive?.contentOrNull
                ?: return@walkObjects
            result += NavTuneMoodChip(title = title, params = params)
        }
        return result.distinctBy { it.params }
    }

    private fun parseShelves(root: JsonObject): List<NavTuneHomeShelf> {
        val shelves = mutableListOf<NavTuneHomeShelf>()
        walkObjects(root) { obj ->
            val carousel = obj["musicCarouselShelfRenderer"]?.jsonObject ?: return@walkObjects
            val title = textOf(
                carousel["header"]?.jsonObject
                    ?.get("musicCarouselShelfBasicHeaderRenderer")?.jsonObject
                    ?.get("title"),
            ) ?: "Recommended"
            val contents = carousel["contents"]?.jsonArray ?: return@walkObjects
            val items = contents.mapNotNull { el ->
                val itemObj = el.jsonObject
                itemObj["musicTwoRowItemRenderer"]?.jsonObject?.let { parseTwoRowItem(it) }
                    ?: itemObj["musicResponsiveListItemRenderer"]?.jsonObject?.let {
                        parseSongFromResponsiveItem(it)?.let { s -> NavTuneShelfItem.SongItem(s) }
                    }
            }
            if (items.isNotEmpty()) {
                shelves += NavTuneHomeShelf(title = title, items = items)
            }
        }
        return shelves
    }

    private fun parseTwoRowItem(renderer: JsonObject): NavTuneShelfItem? {
        val title = textOf(renderer["title"]) ?: return null
        val subtitle = textOf(renderer["subtitle"])
        val artwork = bestThumbnail(renderer["thumbnailRenderer"]?.jsonObject)
        val nav = renderer["navigationEndpoint"]?.jsonObject ?: return null

        val watchEndpoint = nav["watchEndpoint"]?.jsonObject
        if (watchEndpoint != null) {
            val videoId = watchEndpoint["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
            val artistRun = firstArtistFromSubtitle(renderer["subtitle"]?.jsonObject)
            return NavTuneShelfItem.SongItem(
                NavTuneSong(
                    id = videoId,
                    title = title,
                    artist = artistRun.first ?: subtitle.orEmpty(),
                    artistId = artistRun.second,
                    artworkUrl = artwork,
                ),
            )
        }

        val browse = nav["browseEndpoint"]?.jsonObject ?: return null
        val browseId = browse["browseId"]?.jsonPrimitive?.contentOrNull ?: return null
        val pageType = browse["browseEndpointContextSupportedConfigs"]?.jsonObject
            ?.get("browseEndpointContextMusicConfig")?.jsonObject
            ?.get("pageType")?.jsonPrimitive?.contentOrNull

        return when {
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || browseId.startsWith("UC") -> NavTuneShelfItem.ArtistItem(
                NavTuneArtist(id = browseId, name = title, subtitle = subtitle, artworkUrl = artwork),
            )
            pageType == "MUSIC_PAGE_TYPE_PLAYLIST" || browseId.startsWith("VL") || browseId.startsWith("RD") -> NavTuneShelfItem.PlaylistItem(
                NavTunePlaylist(id = browseId, title = title, subtitle = subtitle, artworkUrl = artwork, isLocal = false),
            )
            else -> NavTuneShelfItem.AlbumItem(
                NavTuneAlbum(
                    id = browseId,
                    title = title,
                    artist = subtitle.orEmpty(),
                    artworkUrl = artwork,
                ),
            )
        }
    }

    private fun parseSearchResults(root: JsonObject): NavTuneSearchResults {
        val songs = mutableListOf<NavTuneSong>()
        val albums = mutableListOf<NavTuneAlbum>()
        val artists = mutableListOf<NavTuneArtist>()
        val playlists = mutableListOf<NavTunePlaylist>()

        collectResponsiveItems(root).forEach { item ->
            val nav = item["navigationEndpoint"]?.jsonObject
            val browse = nav?.get("browseEndpoint")?.jsonObject
            val browseId = browse?.get("browseId")?.jsonPrimitive?.contentOrNull
            val pageType = browse?.get("browseEndpointContextSupportedConfigs")?.jsonObject
                ?.get("browseEndpointContextMusicConfig")?.jsonObject
                ?.get("pageType")?.jsonPrimitive?.contentOrNull

            when {
                pageType == "MUSIC_PAGE_TYPE_ALBUM" || (browseId?.startsWith("MPREb_") == true) -> {
                    val title = flexColumnText(item, 0) ?: return@forEach
                    val subtitle = flexColumnText(item, 1).orEmpty()
                    val artwork = bestThumbnail(item["thumbnail"]?.jsonObject)
                    albums += NavTuneAlbum(id = browseId!!, title = title, artist = subtitle, artworkUrl = artwork)
                }
                pageType == "MUSIC_PAGE_TYPE_ARTIST" || (browseId?.startsWith("UC") == true) -> {
                    val name = flexColumnText(item, 0) ?: return@forEach
                    val subtitle = flexColumnText(item, 1)
                    val artwork = bestThumbnail(item["thumbnail"]?.jsonObject)
                    artists += NavTuneArtist(id = browseId!!, name = name, subtitle = subtitle, artworkUrl = artwork)
                }
                pageType == "MUSIC_PAGE_TYPE_PLAYLIST" || (browseId?.startsWith("VL") == true) -> {
                    val title = flexColumnText(item, 0) ?: return@forEach
                    val subtitle = flexColumnText(item, 1)
                    val artwork = bestThumbnail(item["thumbnail"]?.jsonObject)
                    playlists += NavTunePlaylist(id = browseId!!, title = title, subtitle = subtitle, artworkUrl = artwork, isLocal = false)
                }
                else -> {
                    parseSongFromResponsiveItem(item)?.let { songs += it }
                }
            }
        }
        return NavTuneSearchResults(
            songs = songs.distinctBy { it.id },
            albums = albums.distinctBy { it.id },
            artists = artists.distinctBy { it.id },
            playlists = playlists.distinctBy { it.id },
        )
    }

    private fun parseAlbumDetail(albumId: String, root: JsonObject): NavTuneAlbumDetail {
        val header = root["contents"]?.jsonObject
            ?.get("twoColumnBrowseResultsRenderer")?.jsonObject
            ?.get("tabs")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("tabRenderer")?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("sectionListRenderer")?.jsonObject
            ?.get("contents")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("musicResponsiveHeaderRenderer")?.jsonObject
        val title = textOf(header?.get("title")) ?: extractHeaderTitle(root) ?: "Album"
        val subtitle = textOf(header?.get("subtitle")) ?: ""
        val artist = textOf(header?.get("straplineTextOne")) ?: subtitle
        val artwork = bestThumbnail(header?.get("thumbnail")?.jsonObject) ?: extractHeaderArtwork(root)
        val songs = collectResponsiveItems(root).mapNotNull { item ->
            parseSongFromResponsiveItem(item, fallbackArtwork = artwork, fallbackAlbum = title, fallbackAlbumId = albumId, fallbackArtist = artist)
        }
        return NavTuneAlbumDetail(
            album = NavTuneAlbum(id = albumId, title = title, artist = artist, year = subtitle, artworkUrl = artwork, trackCount = songs.size),
            songs = songs,
            description = textOf(header?.get("description")?.jsonObject?.get("musicDescriptionShelfRenderer")?.jsonObject?.get("description")),
        )
    }

    private fun parseArtistDetail(artistId: String, root: JsonObject): NavTuneArtistDetail {
        val header = root["header"]?.jsonObject?.get("musicImmersiveHeaderRenderer")?.jsonObject
            ?: root["header"]?.jsonObject?.get("musicVisualHeaderRenderer")?.jsonObject
        val name = textOf(header?.get("title")) ?: extractHeaderTitle(root) ?: "Artist"
        val artwork = bestThumbnail(header?.get("thumbnail")?.jsonObject) ?: extractHeaderArtwork(root)
        val description = textOf(header?.get("description"))
        val topSongs = collectResponsiveItems(root).mapNotNull { parseSongFromResponsiveItem(it, fallbackArtist = name) }
        val shelves = parseShelves(root)
        val albums = shelves.flatMap { it.items }.filterIsInstance<NavTuneShelfItem.AlbumItem>().map { it.album }
        return NavTuneArtistDetail(
            artist = NavTuneArtist(id = artistId, name = name, artworkUrl = artwork),
            description = description,
            topSongs = topSongs.distinctBy { it.id },
            albums = albums.distinctBy { it.id },
        )
    }

    private fun parseNextQueue(root: JsonObject): List<NavTuneSong> {
        val songs = mutableListOf<NavTuneSong>()
        walkObjects(root) { obj ->
            val renderer = obj["playlistPanelVideoRenderer"]?.jsonObject ?: return@walkObjects
            val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull ?: return@walkObjects
            val title = textOf(renderer["title"]) ?: return@walkObjects
            val artist = textOf(renderer["shortBylineText"]) ?: textOf(renderer["longBylineText"]) ?: ""
            val durationMs = parseDurationMs(textOf(renderer["lengthText"]))
            val artwork = bestThumbnail(renderer["thumbnail"]?.jsonObject)
            songs += NavTuneSong(
                id = videoId,
                title = title,
                artist = artist,
                durationMs = durationMs,
                artworkUrl = artwork,
            )
        }
        return songs.distinctBy { it.id }
    }

    private fun parseSongFromResponsiveItem(
        item: JsonObject,
        fallbackArtwork: String? = null,
        fallbackAlbum: String? = null,
        fallbackAlbumId: String? = null,
        fallbackArtist: String? = null,
    ): NavTuneSong? {
        val videoId = item["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: item["overlay"]?.jsonObject
                ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("musicPlayButtonRenderer")?.jsonObject
                ?.get("playNavigationEndpoint")?.jsonObject
                ?.get("watchEndpoint")?.jsonObject
                ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: item["navigationEndpoint"]?.jsonObject
                ?.get("watchEndpoint")?.jsonObject
                ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: return null

        val title = flexColumnText(item, 0) ?: return null
        val col1 = flexColumnText(item, 1)
        val artist = col1?.split("•")?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: fallbackArtist.orEmpty()
        val durationText = item["fixedColumns"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("musicResponsiveListItemFixedColumnRenderer")?.jsonObject
            ?.let { textOf(it["text"]) }
            ?: col1?.split("•")?.lastOrNull()?.trim()
        val durationMs = parseDurationMs(durationText)
        val artwork = bestThumbnail(item["thumbnail"]?.jsonObject) ?: fallbackArtwork
        return NavTuneSong(
            id = videoId,
            title = title,
            artist = artist,
            album = fallbackAlbum,
            albumId = fallbackAlbumId,
            durationMs = durationMs,
            artworkUrl = artwork,
        )
    }

    private fun collectResponsiveItems(root: JsonObject): List<JsonObject> {
        val items = mutableListOf<JsonObject>()
        walkObjects(root) { obj ->
            obj["musicResponsiveListItemRenderer"]?.jsonObject?.let { items += it }
        }
        return items
    }

    private fun flexColumnText(item: JsonObject, index: Int): String? {
        val cols = item["flexColumns"]?.jsonArray ?: return null
        val col = cols.getOrNull(index)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?: return null
        return textOf(col["text"])
    }

    private fun firstArtistFromSubtitle(subtitle: JsonObject?): Pair<String?, String?> {
        val runs = subtitle?.get("runs")?.jsonArray ?: return null to null
        for (el in runs) {
            val run = el.jsonObject
            val browseId = run["navigationEndpoint"]?.jsonObject
                ?.get("browseEndpoint")?.jsonObject
                ?.get("browseId")?.jsonPrimitive?.contentOrNull
            if (browseId != null && browseId.startsWith("UC")) {
                return run["text"]?.jsonPrimitive?.contentOrNull to browseId
            }
        }
        return runs.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull to null
    }

    private fun extractHeaderTitle(root: JsonObject): String? {
        var found: String? = null
        walkObjects(root) { obj ->
            if (found != null) return@walkObjects
            val h = obj["musicDetailHeaderRenderer"]?.jsonObject
                ?: obj["musicResponsiveHeaderRenderer"]?.jsonObject
                ?: obj["musicImmersiveHeaderRenderer"]?.jsonObject
            if (h != null) found = textOf(h["title"])
        }
        return found
    }

    private fun extractHeaderArtwork(root: JsonObject): String? {
        var found: String? = null
        walkObjects(root) { obj ->
            if (found != null) return@walkObjects
            val h = obj["musicDetailHeaderRenderer"]?.jsonObject
                ?: obj["musicResponsiveHeaderRenderer"]?.jsonObject
                ?: obj["musicImmersiveHeaderRenderer"]?.jsonObject
            if (h != null) found = bestThumbnail(h["thumbnail"]?.jsonObject)
        }
        return found
    }

    private fun bestThumbnail(obj: JsonObject?): String? {
        if (obj == null) return null
        var bestUrl: String? = null
        var bestWidth = -1
        walkObjects(obj) { o ->
            val thumbs = o["thumbnails"] as? JsonArray ?: return@walkObjects
            for (t in thumbs) {
                val to = t.jsonObject
                val url = to["url"]?.jsonPrimitive?.contentOrNull ?: continue
                val w = to["width"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                if (w >= bestWidth) {
                    bestWidth = w
                    bestUrl = url
                }
            }
        }
        return bestUrl
    }

    private fun textOf(el: JsonElement?): String? {
        val obj = el as? JsonObject ?: return null
        obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { return it }
        val runs = obj["runs"] as? JsonArray ?: return null
        return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("")
            .takeIf { it.isNotBlank() }
    }

    private fun parseDurationMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val parts = raw.trim().split(':').mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> 0L
        }
    }

    private fun findLyricsBrowseId(root: JsonObject): String? {
        var found: String? = null
        walkObjects(root) { obj ->
            if (found != null) return@walkObjects
            val tab = obj["tabRenderer"]?.jsonObject ?: return@walkObjects
            val endpoint = tab["endpoint"]?.jsonObject?.get("browseEndpoint")?.jsonObject ?: return@walkObjects
            val browseId = endpoint["browseId"]?.jsonPrimitive?.contentOrNull ?: return@walkObjects
            if (browseId.startsWith("MPLYt")) found = browseId
        }
        return found
    }

    private fun findRunsTextByKey(root: JsonObject, key: String): String? {
        var found: String? = null
        walkObjects(root) { obj ->
            if (found != null) return@walkObjects
            val shelf = obj[key]?.jsonObject ?: return@walkObjects
            found = textOf(shelf["description"])
        }
        return found
    }

    private fun walkObjects(element: JsonElement, visitor: (JsonObject) -> Unit) {
        when (element) {
            is JsonObject -> {
                visitor(element)
                element.values.forEach { walkObjects(it, visitor) }
            }
            is JsonArray -> element.forEach { walkObjects(it, visitor) }
            else -> Unit
        }
    }
}
