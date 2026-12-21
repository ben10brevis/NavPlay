package com.nuvio.app.features.navtune

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import coil3.toBitmap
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

    actual fun openBitChord(): Boolean {
        val ctx = PlayerSettingsStorage.applicationContext() ?: return false
        return BitChordHostBridge.launcher?.invoke(ctx) == true
    }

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

    actual fun notifyMoviePlaybackStarted() {
        NavTuneMediaCoordinator.onMoviePlaybackStarted()
        PlayerSettingsStorage.applicationContext()?.let { BitChordHostBridge.pauseMusicHandler?.invoke(it) }
    }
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
    maxHeight: Int,
    modifier: androidx.compose.ui.Modifier,
    onLoadingProgress: (Int) -> Unit,
    onAvailableQualities: (List<Int>) -> Unit,
    onVideoUnavailable: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var resolvedStream by androidx.compose.runtime.remember(videoId, maxHeight) {
        androidx.compose.runtime.mutableStateOf<com.nuvio.app.features.navtune.engine.ResolvedAudioStream?>(null)
    }
    var excludedClients by androidx.compose.runtime.remember(videoId, maxHeight) {
        androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet())
    }

    androidx.compose.runtime.LaunchedEffect(videoId, maxHeight, excludedClients) {
        resolvedStream = null
        onLoadingProgress(15)
        NavTuneInnertubeClient.resolveVideoStream(videoId, maxHeight = maxHeight, excludedClients = excludedClients)
            .onSuccess {
                onLoadingProgress(45)
                if (it.availableHeights.isNotEmpty()) {
                    onAvailableQualities(it.availableHeights)
                }
                resolvedStream = it
            }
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
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(1500, 15000, 400, 800)
            .build()
        androidx.media3.exoplayer.ExoPlayer.Builder(context)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(chunkedFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                volume = 0f
                addListener(object : androidx.media3.common.Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == androidx.media3.common.Player.STATE_READY) {
                            onLoadingProgress(100)
                        }
                    }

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

    androidx.compose.runtime.LaunchedEffect(exoPlayer) {
        while (exoPlayer.playbackState != androidx.media3.common.Player.STATE_READY) {
            val pct = exoPlayer.bufferedPercentage.coerceIn(0, 100)
            onLoadingProgress((50 + pct / 2).coerceIn(50, 99))
            kotlinx.coroutines.delay(150L)
        }
        onLoadingProgress(100)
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

@androidx.compose.runtime.Composable
internal actual fun NavTuneBlurredBackdrop(
    artworkUrl: String?,
    modifier: androidx.compose.ui.Modifier,
    blurRadiusDp: Int,
) {
    if (artworkUrl.isNullOrBlank()) return
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        coil3.compose.AsyncImage(
            model = artworkUrl,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier.blur(
                radius = androidx.compose.ui.unit.Dp(blurRadiusDp.toFloat()),
                edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded,
            ),
        )
        return
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var blurredBitmap by androidx.compose.runtime.remember(artworkUrl) {
        androidx.compose.runtime.mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }

    androidx.compose.runtime.LaunchedEffect(artworkUrl) {
        blurredBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val request = coil3.request.ImageRequest.Builder(context)
                .data(artworkUrl)
                .size(96, 96)
                .build()
            val result = coil3.SingletonImageLoader.get(context).execute(request)
            val drawable = (result as? coil3.request.SuccessResult)?.image ?: return@withContext null
            val bmp = drawable.toBitmap()
            fastBoxBlurBitmap(bmp, radius = (blurRadiusDp / 8).coerceIn(4, 10))
                .asImageBitmap()
        }
    }

    val ready = blurredBitmap
    if (ready != null) {
        androidx.compose.foundation.Image(
            bitmap = ready,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier,
        )
    }
}

private fun fastBoxBlurBitmap(source: android.graphics.Bitmap, radius: Int): android.graphics.Bitmap {
    val w = source.width.coerceAtLeast(1)
    val h = source.height.coerceAtLeast(1)
    val src = if (source.config == android.graphics.Bitmap.Config.ARGB_8888) {
        source
    } else {
        source.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
    }
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    val tmp = IntArray(w * h)
    repeat(3) {
        // Horizontal pass
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dx in -radius..radius) {
                    val nx = (x + dx).coerceIn(0, w - 1)
                    val c = pixels[row + nx]
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                    count++
                }
                tmp[row + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
            }
        }
        // Vertical pass
        for (x in 0 until w) {
            for (y in 0 until h) {
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dy in -radius..radius) {
                    val ny = (y + dy).coerceIn(0, h - 1)
                    val c = tmp[ny * w + x]
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                    count++
                }
                pixels[y * w + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
            }
        }
    }
    return android.graphics.Bitmap.createBitmap(pixels, w, h, android.graphics.Bitmap.Config.ARGB_8888)
}
