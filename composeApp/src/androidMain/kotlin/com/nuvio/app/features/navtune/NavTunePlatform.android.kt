package com.nuvio.app.features.navtune

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.nuvio.app.features.navtune.engine.NavTuneDownloadManager
import com.nuvio.app.features.navtune.engine.NavTuneInnertubeClient
import com.nuvio.app.features.navtune.engine.NavTuneLocalLibrary
import com.nuvio.app.features.navtune.engine.NavTuneLyricsEngine
import com.nuvio.app.features.navtune.engine.NavTuneMediaCoordinator
import com.nuvio.app.features.navtune.engine.NavTunePlaybackService
import com.nuvio.app.features.navtune.engine.YtMusicConnectDialog
import com.nuvio.app.features.navtune.engine.YtMusicSessionStore
import com.nuvio.app.features.player.PlayerSettingsStorage
import kotlinx.coroutines.flow.StateFlow

internal actual object NavTunePlatform {
    private const val STATE_PREFS = "navtune_user_state_prefs"

    private fun appContext(): android.content.Context =
        checkNotNull(PlayerSettingsStorage.applicationContext()) {
            "Application context not initialized"
        }

    actual val playerState: StateFlow<NavTunePlayerState>
        get() = NavTunePlaybackService.playerState

    actual val ytMusicAccount: StateFlow<YtMusicAccountInfo>
        get() = YtMusicSessionStore.account

    actual val downloads: StateFlow<List<NavTuneDownloadItem>>
        get() = NavTuneDownloadManager.downloads

    actual fun initialize() {
        val ctx = PlayerSettingsStorage.applicationContext() ?: return
        NavTuneInnertubeClient.init(ctx)
        YtMusicSessionStore.init(ctx)
        NavTuneDownloadManager.init(ctx)
        NavTunePlaybackService.registerCoordinator()
    }

    actual suspend fun fetchHomeFeed(chipParams: String?): Result<NavTuneHomeFeed> =
        NavTuneInnertubeClient.fetchHomeFeed(chipParams)

    actual suspend fun search(query: String, filter: NavTuneSearchFilter): Result<NavTuneSearchResults> =
        NavTuneInnertubeClient.search(query, filter)

    actual suspend fun fetchAlbumDetail(albumId: String): Result<NavTuneAlbumDetail> =
        NavTuneInnertubeClient.fetchAlbumDetail(albumId)

    actual suspend fun fetchArtistDetail(artistId: String): Result<NavTuneArtistDetail> =
        NavTuneInnertubeClient.fetchArtistDetail(artistId)

    actual suspend fun fetchPlaylistSongs(playlistId: String): Result<NavTunePlaylist> =
        NavTuneInnertubeClient.fetchPlaylistSongs(playlistId)

    actual suspend fun fetchRadioQueue(videoId: String): Result<List<NavTuneSong>> =
        NavTuneInnertubeClient.fetchRadioQueue(videoId)

    actual suspend fun fetchLyrics(song: NavTuneSong): Result<NavTuneLyrics?> =
        NavTuneLyricsEngine.fetchLyrics(song)

    actual suspend fun scanLocalAudio(): List<NavTuneSong> =
        NavTuneLocalLibrary.scanLocalAudio(appContext())

    actual fun playQueue(songs: List<NavTuneSong>, startIndex: Int) {
        NavTunePlaybackService.playQueue(appContext(), songs, startIndex)
    }

    actual fun enqueueNext(song: NavTuneSong) = NavTunePlaybackService.enqueueNext(song)
    actual fun addToQueue(song: NavTuneSong) = NavTunePlaybackService.addToQueue(song)
    actual fun removeFromQueue(index: Int) = NavTunePlaybackService.removeFromQueue(index)
    actual fun moveQueueItem(fromIndex: Int, toIndex: Int) = NavTunePlaybackService.moveQueueItem(fromIndex, toIndex)
    actual fun togglePlayPause() = NavTunePlaybackService.togglePlayPause()
    actual fun pause() = NavTunePlaybackService.pause()
    actual fun seekTo(positionMs: Long) = NavTunePlaybackService.seekTo(positionMs)
    actual fun skipNext() = NavTunePlaybackService.skipNext()
    actual fun skipPrevious() = NavTunePlaybackService.skipPrevious()
    actual fun toggleShuffle() = NavTunePlaybackService.toggleShuffle()
    actual fun cycleRepeatMode() = NavTunePlaybackService.cycleRepeatMode()
    actual fun clearQueue() = NavTunePlaybackService.clearQueue()
    actual fun setSleepTimerMinutes(minutes: Int?) = NavTunePlaybackService.setSleepTimerMinutes(minutes)
    actual fun applySettings(settings: NavTuneSettings) = NavTunePlaybackService.applySettings(settings)

    actual fun startDownload(song: NavTuneSong, quality: NavTuneAudioQuality) =
        NavTuneDownloadManager.startDownload(song, quality)

    actual fun pauseDownload(songId: String) = NavTuneDownloadManager.pauseDownload(songId)
    actual fun resumeDownload(songId: String) =
        NavTuneDownloadManager.resumeDownload(songId, NavTuneRepository.settings.value.downloadQuality)

    actual fun cancelDownload(songId: String) = NavTuneDownloadManager.cancelDownload(songId)
    actual fun deleteDownload(songId: String) = NavTuneDownloadManager.deleteDownload(songId)
    actual fun getOfflineFilePath(songId: String): String? = NavTuneDownloadManager.getOfflineFilePath(songId)
    actual fun getCacheSizeBytes(): Long = NavTuneDownloadManager.getTotalSizeBytes()
    actual fun clearCache() = NavTuneInnertubeClient.clearStreamCache()

    actual fun loadLocalStateJson(key: String): String? =
        PlayerSettingsStorage.applicationContext()
            ?.getSharedPreferences(STATE_PREFS, android.content.Context.MODE_PRIVATE)
            ?.getString(key, null)

    actual fun saveLocalStateJson(key: String, value: String) {
        PlayerSettingsStorage.applicationContext()
            ?.getSharedPreferences(STATE_PREFS, android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(key, value)
            ?.apply()
    }

    actual fun disconnectYtMusic() = YtMusicSessionStore.disconnect()

    actual fun notifyMoviePlaybackStarted() = NavTuneMediaCoordinator.onMoviePlaybackStarted()
    actual fun notifyMusicPlaybackStarted() = NavTuneMediaCoordinator.onMusicPlaybackStarted()
}

@Composable
internal actual fun YtMusicConnectSheet(
    onConnected: () -> Unit,
    onDismiss: () -> Unit,
) {
    YtMusicConnectDialog(
        onConnected = onConnected,
        onDismiss = onDismiss,
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal actual fun NavTuneVideoSurface(
    videoId: String,
    isPlaying: Boolean,
    audioPositionMs: Long,
    fillScreen: Boolean,
    modifier: androidx.compose.ui.Modifier,
    onVideoUnavailable: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var resolvedStream by androidx.compose.runtime.remember(videoId) {
        androidx.compose.runtime.mutableStateOf<com.nuvio.app.features.navtune.engine.ResolvedAudioStream?>(null)
    }
    var excludedClients by androidx.compose.runtime.remember(videoId) {
        androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet())
    }

    androidx.compose.runtime.LaunchedEffect(videoId, excludedClients) {
        resolvedStream = null
        NavTuneInnertubeClient.resolveVideoStream(videoId, excludedClients)
            .onSuccess { resolvedStream = it }
            .onFailure { err ->
                android.util.Log.w("NavTuneVideo", "resolveVideoStream failed for $videoId (excluded=$excludedClients): ${err.message}")
                onVideoUnavailable()
            }
    }

    val stream = resolvedStream ?: return
    val exoPlayer = androidx.compose.runtime.remember(stream.url) {
        val okHttpFactory = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(NavTuneInnertubeClient.okHttpClient)
            .setDefaultRequestProperties(stream.headers)
        val chunkedFactory = com.nuvio.app.features.navtune.engine.NavTuneChunkedDataSource.Factory(okHttpFactory)
        androidx.media3.exoplayer.ExoPlayer.Builder(context)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(chunkedFactory))
            .build()
            .apply {
                volume = 0f
                addListener(object : androidx.media3.common.Player.Listener {
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        val failedClient = android.net.Uri.parse(stream.url).getQueryParameter("c")
                        android.util.Log.w("NavTuneVideo", "onPlayerError for $videoId client=$failedClient: ${error.message}")
                        if (!failedClient.isNullOrBlank() && failedClient !in excludedClients && excludedClients.size < 3) {
                            excludedClients = excludedClients + failedClient
                        } else {
                            onVideoUnavailable()
                        }
                    }
                })
                val mediaItem = androidx.media3.common.MediaItem.Builder()
                    .setUri(android.net.Uri.parse(stream.url))
                    .apply {
                        if (stream.mimeType == "application/x-mpegURL") {
                            setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
                        }
                    }
                    .build()
                setMediaItem(mediaItem)
                prepare()
                seekTo(audioPositionMs.coerceAtLeast(0L))
                playWhenReady = isPlaying
            }
    }

    androidx.compose.runtime.DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    androidx.compose.runtime.LaunchedEffect(isPlaying, audioPositionMs) {
        if (exoPlayer.playWhenReady != isPlaying) {
            exoPlayer.playWhenReady = isPlaying
        }
        val drift = kotlin.math.abs(exoPlayer.currentPosition - audioPositionMs)
        if (drift > 650L) {
            exoPlayer.seekTo(audioPositionMs.coerceAtLeast(0L))
        }
    }

    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { ctx ->
            androidx.media3.ui.PlayerView(ctx).apply {
                useController = false
                player = exoPlayer
                resizeMode = if (fillScreen) {
                    androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            }
        },
        update = { view ->
            view.resizeMode = if (fillScreen) {
                androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            } else {
                androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        },
    )
}
