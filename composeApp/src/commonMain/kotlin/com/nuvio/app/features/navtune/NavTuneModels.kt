package com.nuvio.app.features.navtune

import kotlinx.serialization.Serializable

@Serializable
enum class NavTuneAudioQuality(val label: String, val maxKbps: Int) {
    LOW("Low (96 kbps)", 96),
    NORMAL("Normal (160 kbps)", 160),
    HIGH("High (256 kbps)", 256),
    MAX("Lossless / Max", Int.MAX_VALUE),
}

@Serializable
enum class NavTuneRepeatMode {
    OFF,
    ALL,
    ONE,
}

@Serializable
enum class NavTuneSearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    LOCAL("Local"),
}

@Serializable
enum class NavTuneDownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
}

@Serializable
data class NavTuneSong(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val isLocal: Boolean = false,
    val localUri: String? = null,
    val isExplicit: Boolean = false,
)

@Serializable
data class NavTuneAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val year: String? = null,
    val artworkUrl: String? = null,
    val trackCount: Int? = null,
)

@Serializable
data class NavTuneArtist(
    val id: String,
    val name: String,
    val subtitle: String? = null,
    val artworkUrl: String? = null,
)

@Serializable
data class NavTunePlaylist(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val artworkUrl: String? = null,
    val songs: List<NavTuneSong> = emptyList(),
    val isLocal: Boolean = true,
    val isLiked: Boolean = false,
)

@Serializable
data class NavTuneMoodChip(
    val title: String,
    val params: String,
)

@Serializable
sealed interface NavTuneShelfItem {
    @Serializable
    data class SongItem(val song: NavTuneSong) : NavTuneShelfItem

    @Serializable
    data class AlbumItem(val album: NavTuneAlbum) : NavTuneShelfItem

    @Serializable
    data class ArtistItem(val artist: NavTuneArtist) : NavTuneShelfItem

    @Serializable
    data class PlaylistItem(val playlist: NavTunePlaylist) : NavTuneShelfItem
}

@Serializable
data class NavTuneHomeShelf(
    val title: String,
    val items: List<NavTuneShelfItem>,
)

@Serializable
data class NavTuneHomeFeed(
    val chips: List<NavTuneMoodChip> = emptyList(),
    val shelves: List<NavTuneHomeShelf> = emptyList(),
)

@Serializable
data class NavTuneAlbumDetail(
    val album: NavTuneAlbum,
    val songs: List<NavTuneSong>,
    val description: String? = null,
)

@Serializable
data class NavTuneArtistDetail(
    val artist: NavTuneArtist,
    val description: String? = null,
    val topSongs: List<NavTuneSong> = emptyList(),
    val albums: List<NavTuneAlbum> = emptyList(),
    val singles: List<NavTuneAlbum> = emptyList(),
)

@Serializable
data class NavTuneSearchResults(
    val songs: List<NavTuneSong> = emptyList(),
    val albums: List<NavTuneAlbum> = emptyList(),
    val artists: List<NavTuneArtist> = emptyList(),
    val playlists: List<NavTunePlaylist> = emptyList(),
    val localSongs: List<NavTuneSong> = emptyList(),
)

@Serializable
data class NavTuneLyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@Serializable
data class NavTuneLyricLine(
    val timeMs: Long,
    val text: String,
    val words: List<NavTuneLyricWord> = emptyList(),
)

@Serializable
data class NavTuneLyrics(
    val provider: String,
    val isSynced: Boolean,
    val lines: List<NavTuneLyricLine> = emptyList(),
    val plainText: String? = null,
)

@Serializable
data class NavTuneDownloadItem(
    val song: NavTuneSong,
    val status: NavTuneDownloadStatus = NavTuneDownloadStatus.QUEUED,
    val progress: Float = 0f,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val localFilePath: String? = null,
    val errorMessage: String? = null,
)

@Serializable
data class NavTuneSettings(
    val streamingQuality: NavTuneAudioQuality = NavTuneAudioQuality.HIGH,
    val downloadQuality: NavTuneAudioQuality = NavTuneAudioQuality.HIGH,
    val playbackSpeed: Float = 1.0f,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val skipSilence: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val equalizerPreset: String = "Flat",
    val equalizerBandsDb: List<Int> = listOf(0, 0, 0, 0, 0),
    val volumeNormalization: Boolean = true,
    val lyricsAutoScroll: Boolean = true,
    val lyricsAnimationEnabled: Boolean = true,
    val lyricsProviderPriority: List<String> = listOf("BetterLyrics", "LrcLib", "SimpMusic", "YouTube"),
)

data class NavTunePlayerState(
    val currentSong: NavTuneSong? = null,
    val queue: List<NavTuneSong> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: NavTuneRepeatMode = NavTuneRepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long? = null,
    val outputDeviceLabel: String = "Phone Speaker",
    val errorMessage: String? = null,
)

data class YtMusicAccountInfo(
    val isConnected: Boolean = false,
    val accountName: String? = null,
    val channelHandle: String? = null,
    val avatarUrl: String? = null,
)

sealed interface NavTuneScreenRoute {
    data object Home : NavTuneScreenRoute
    data object Search : NavTuneScreenRoute
    data class Album(val albumId: String, val initialTitle: String? = null, val initialArtist: String? = null, val initialArtwork: String? = null) : NavTuneScreenRoute
    data class Artist(val artistId: String, val initialName: String? = null, val initialArtwork: String? = null) : NavTuneScreenRoute
    data class Playlist(val playlistId: String) : NavTuneScreenRoute
}

private val GOOGLE_SIZE_HINT = Regex("""w\d+-h\d+""")
private val GOOGLE_PARAM_SIZE = Regex("""=s\d+""")
private val YT_THUMB_REGEX = Regex("""/(hqdefault|mqdefault|default|sddefault)\.(jpg|webp)""")

/**
 * Upgrades YouTube Music (`googleusercontent.com` / `ggpht.com`) and YouTube (`ytimg.com`)
 * thumbnail URLs to high-resolution / 4K-ready dimensions (`1200px` for full-screen player).
 */
fun String?.navTuneArtworkAt(px: Int = 1200): String? {
    val url = this?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val lower = url.lowercase()
    return when {
        "googleusercontent.com" in lower || "ggpht.com" in lower -> {
            when {
                GOOGLE_SIZE_HINT.containsMatchIn(url) -> url.replace(GOOGLE_SIZE_HINT, "w$px-h$px")
                GOOGLE_PARAM_SIZE.containsMatchIn(url) -> url.replace(GOOGLE_PARAM_SIZE, "=s$px")
                '=' in url -> "$url-w$px-h$px-l90-rj"
                else -> "$url=w$px-h$px-l90-rj"
            }
        }
        "ytimg.com" in lower || "youtube.com" in lower -> {
            val match = YT_THUMB_REGEX.find(url)
            if (match != null) {
                (url.substring(0, match.range.first) + "/maxresdefault.${match.groupValues[2]}")
            } else {
                url
            }
        }
        else -> url
    }
}

