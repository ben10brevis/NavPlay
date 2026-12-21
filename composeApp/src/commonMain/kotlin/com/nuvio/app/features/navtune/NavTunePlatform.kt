package com.nuvio.app.features.navtune

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow

/**
 * Multiplatform bridge for NavTune's BitChord-powered music engine, playback service,
 * lyrics providers, download manager, local audio scanner, and optional YT Music session.
 */
internal expect object NavTunePlatform {
    val playerState: StateFlow<NavTunePlayerState>
    val ytMusicAccount: StateFlow<YtMusicAccountInfo>
    val downloads: StateFlow<List<NavTuneDownloadItem>>

    fun initialize()
    fun openBitChord(): Boolean

    suspend fun fetchHomeFeed(chipParams: String? = null): Result<NavTuneHomeFeed>
    suspend fun search(query: String, filter: NavTuneSearchFilter): Result<NavTuneSearchResults>
    suspend fun fetchAlbumDetail(albumId: String): Result<NavTuneAlbumDetail>
    suspend fun fetchArtistDetail(artistId: String): Result<NavTuneArtistDetail>
    suspend fun fetchPlaylistSongs(playlistId: String): Result<NavTunePlaylist>
    suspend fun fetchRadioQueue(videoId: String): Result<List<NavTuneSong>>
    suspend fun fetchLyrics(song: NavTuneSong): Result<NavTuneLyrics?>
    suspend fun scanLocalAudio(): List<NavTuneSong>

    fun playQueue(songs: List<NavTuneSong>, startIndex: Int = 0)
    fun enqueueNext(song: NavTuneSong)
    fun addToQueue(song: NavTuneSong)
    fun removeFromQueue(index: Int)
    fun moveQueueItem(fromIndex: Int, toIndex: Int)
    fun togglePlayPause()
    fun pause()
    fun seekTo(positionMs: Long)
    fun skipNext()
    fun skipPrevious()
    fun toggleShuffle()
    fun cycleRepeatMode()
    fun clearQueue()
    fun setSleepTimerMinutes(minutes: Int?)
    fun applySettings(settings: NavTuneSettings)

    fun startDownload(song: NavTuneSong, quality: NavTuneAudioQuality)
    fun pauseDownload(songId: String)
    fun resumeDownload(songId: String)
    fun cancelDownload(songId: String)
    fun deleteDownload(songId: String)
    fun getOfflineFilePath(songId: String): String?
    fun getCacheSizeBytes(): Long
    fun clearCache()

    fun loadLocalStateJson(key: String): String?
    fun saveLocalStateJson(key: String, value: String)

    fun disconnectYtMusic()

    fun notifyMoviePlaybackStarted()
    fun notifyMusicPlaybackStarted()
}

@Composable
internal expect fun YtMusicConnectSheet(
    onConnected: () -> Unit,
    onDismiss: () -> Unit,
)

@Composable
internal expect fun NavTuneVideoSurface(
    videoId: String,
    isPlaying: Boolean,
    audioPositionMs: Long,
    fillScreen: Boolean,
    maxHeight: Int = 720,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    onLoadingProgress: (Int) -> Unit = {},
    onAvailableQualities: (List<Int>) -> Unit = {},
    onVideoUnavailable: () -> Unit = {},
)

@Composable
internal expect fun NavTuneBlurredBackdrop(
    artworkUrl: String?,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    blurRadiusDp: Int = 58,
)
