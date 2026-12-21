package com.nuvio.app.features.navtune

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal actual object NavTunePlatform {
    private val _playerState = MutableStateFlow(NavTunePlayerState())
    actual val playerState: StateFlow<NavTunePlayerState> = _playerState.asStateFlow()

    private val _ytMusicAccount = MutableStateFlow(YtMusicAccountInfo())
    actual val ytMusicAccount: StateFlow<YtMusicAccountInfo> = _ytMusicAccount.asStateFlow()

    private val _downloads = MutableStateFlow<List<NavTuneDownloadItem>>(emptyList())
    actual val downloads: StateFlow<List<NavTuneDownloadItem>> = _downloads.asStateFlow()

    private val memoryStore = mutableMapOf<String, String>()

    actual fun initialize() {}
    actual fun openBitChord(): Boolean = false

    actual suspend fun fetchHomeFeed(chipParams: String?): Result<NavTuneHomeFeed> =
        Result.failure(UnsupportedOperationException("NavTune streaming is available on Android."))

    actual suspend fun search(query: String, filter: NavTuneSearchFilter): Result<NavTuneSearchResults> =
        Result.success(NavTuneSearchResults())

    actual suspend fun fetchAlbumDetail(albumId: String): Result<NavTuneAlbumDetail> =
        Result.failure(UnsupportedOperationException("NavTune album detail is available on Android."))

    actual suspend fun fetchArtistDetail(artistId: String): Result<NavTuneArtistDetail> =
        Result.failure(UnsupportedOperationException("NavTune artist detail is available on Android."))

    actual suspend fun fetchPlaylistSongs(playlistId: String): Result<NavTunePlaylist> =
        Result.failure(UnsupportedOperationException("NavTune playlist is available on Android."))

    actual suspend fun fetchRadioQueue(videoId: String): Result<List<NavTuneSong>> =
        Result.success(emptyList())

    actual suspend fun fetchLyrics(song: NavTuneSong): Result<NavTuneLyrics?> =
        Result.success(null)

    actual suspend fun scanLocalAudio(): List<NavTuneSong> = emptyList()

    actual fun playQueue(songs: List<NavTuneSong>, startIndex: Int) {}
    actual fun enqueueNext(song: NavTuneSong) {}
    actual fun addToQueue(song: NavTuneSong) {}
    actual fun removeFromQueue(index: Int) {}
    actual fun moveQueueItem(fromIndex: Int, toIndex: Int) {}
    actual fun togglePlayPause() {}
    actual fun pause() {}
    actual fun seekTo(positionMs: Long) {}
    actual fun skipNext() {}
    actual fun skipPrevious() {}
    actual fun toggleShuffle() {}
    actual fun cycleRepeatMode() {}
    actual fun clearQueue() {}
    actual fun setSleepTimerMinutes(minutes: Int?) {}
    actual fun applySettings(settings: NavTuneSettings) {}

    actual fun startDownload(song: NavTuneSong, quality: NavTuneAudioQuality) {}
    actual fun pauseDownload(songId: String) {}
    actual fun resumeDownload(songId: String) {}
    actual fun cancelDownload(songId: String) {}
    actual fun deleteDownload(songId: String) {}
    actual fun getOfflineFilePath(songId: String): String? = null
    actual fun getCacheSizeBytes(): Long = 0L
    actual fun clearCache() {}

    actual fun loadLocalStateJson(key: String): String? = memoryStore[key]
    actual fun saveLocalStateJson(key: String, value: String) {
        memoryStore[key] = value
    }

    actual fun disconnectYtMusic() {}
    actual fun notifyMoviePlaybackStarted() {}
    actual fun notifyMusicPlaybackStarted() {}
}

@Composable
internal actual fun YtMusicConnectSheet(
    onConnected: () -> Unit,
    onDismiss: () -> Unit,
) {
    onDismiss()
}

@Composable
internal actual fun NavTuneVideoSurface(
    videoId: String,
    isPlaying: Boolean,
    audioPositionMs: Long,
    fillScreen: Boolean,
    maxHeight: Int,
    modifier: androidx.compose.ui.Modifier,
    onLoadingProgress: (Int) -> Unit,
    onAvailableQualities: (List<Int>) -> Unit,
    onVideoUnavailable: () -> Unit,
) {
    onVideoUnavailable()
}

@Composable
internal actual fun NavTuneBlurredBackdrop(
    artworkUrl: String?,
    modifier: androidx.compose.ui.Modifier,
    blurRadiusDp: Int,
) {
    if (artworkUrl.isNullOrBlank()) return
    coil3.compose.AsyncImage(
        model = artworkUrl,
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = modifier,
    )
}
