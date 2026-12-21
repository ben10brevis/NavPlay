package com.nuvio.app.features.navtune.engine

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.nuvio.app.features.navtune.NavTunePlayerState
import com.nuvio.app.features.navtune.NavTuneRepeatMode
import com.nuvio.app.features.navtune.NavTuneSettings
import com.nuvio.app.features.navtune.NavTuneSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class PersistedNavTuneQueue(
    val queue: List<NavTuneSong> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0L,
)

@OptIn(UnstableApi::class)
class NavTunePlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private var equalizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var positionJob: Job? = null
    private var sleepTimerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        NavTuneInnertubeClient.init(applicationContext)
        NavTuneDownloadManager.init(applicationContext)

        val okHttpFactory = OkHttpDataSource.Factory(NavTuneInnertubeClient.okHttpClient)
        val chunkedFactory = NavTuneChunkedDataSource.Factory(okHttpFactory)
        val upstreamFactory = DefaultDataSource.Factory(applicationContext, chunkedFactory)
        val resolvingFactory = ResolvingDataSource.Factory(upstreamFactory) { dataSpec ->
            val uri = dataSpec.uri
            if (uri.scheme == "navtune") {
                val songId = uri.lastPathSegment?.takeIf { it.isNotBlank() }
                    ?: uri.schemeSpecificPart.substringAfterLast('/').takeIf { it.isNotBlank() }
                    ?: throw java.io.IOException("Missing NavTune track ID in $uri")
                val offline = NavTuneDownloadManager.getOfflineFilePath(songId)
                if (offline != null) {
                    return@Factory dataSpec.withUri(Uri.fromFile(File(offline)))
                }
                val quality = currentSettings.streamingQuality.maxKbps
                val resolved = runBlocking(Dispatchers.IO) {
                    NavTuneInnertubeClient.resolveAudioStream(songId, quality)
                }.getOrElse { err ->
                    throw java.io.IOException(err.message ?: "Failed to resolve stream", err)
                }
                dataSpec.buildUpon()
                    .setUri(Uri.parse(resolved.url))
                    .setHttpRequestHeaders(resolved.headers)
                    .build()
            } else {
                dataSpec
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        player = ExoPlayer.Builder(applicationContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    NavTuneMediaCoordinator.onMusicPlaybackStarted()
                    startPositionTicker()
                } else {
                    stopPositionTicker()
                    persistQueueState()
                }
                syncStateFromPlayer()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    cachedOutputDeviceLabel = resolveOutputDeviceLabel()
                    attachAudioEffectsIfNeeded()
                }
                syncStateFromPlayer()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                persistQueueState()
                syncStateFromPlayer()
            }

            override fun onPlayerError(error: PlaybackException) {
                _playerState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = error.localizedMessage ?: "Audio playback failed",
                    )
                }
            }
        })

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        mediaSession = MediaSession.Builder(this, player)
            .apply { if (pendingIntent != null) setSessionActivity(pendingIntent) }
            .build()

        val baseProvider = DefaultMediaNotificationProvider.Builder(this).build()
        setMediaNotificationProvider(object : MediaNotification.Provider {
            override fun createNotification(
                mediaSession: MediaSession,
                customLayout: com.google.common.collect.ImmutableList<androidx.media3.session.CommandButton>,
                actionFactory: MediaNotification.ActionFactory,
                onNotificationChangedCallback: MediaNotification.Provider.Callback,
            ): MediaNotification {
                val base = baseProvider.createNotification(
                    mediaSession,
                    customLayout,
                    actionFactory,
                    onNotificationChangedCallback,
                )
                val song = _playerState.value.currentSong
                val title = song?.title ?: mediaSession.player.mediaMetadata.title?.toString() ?: "NavTune"
                val artist = song?.artist ?: mediaSession.player.mediaMetadata.artist?.toString().orEmpty()
                val enhanced = enhanceForColorOsLiveAlerts(base.notification, title, artist)
                return MediaNotification(base.notificationId, enhanced)
            }

            override fun handleCustomCommand(
                session: MediaSession,
                action: String,
                extras: android.os.Bundle,
            ): Boolean = baseProvider.handleCustomCommand(session, action, extras)
        })

        activeService = this
        cachedOutputDeviceLabel = resolveOutputDeviceLabel()
        restoreQueueIfPresent()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        activeService = null
        positionJob?.cancel()
        sleepTimerJob?.cancel()
        persistQueueState()
        runCatching { equalizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun enhanceForColorOsLiveAlerts(
        notification: android.app.Notification,
        title: String,
        artist: String,
    ): android.app.Notification {
        val builder = android.app.Notification.Builder.recoverBuilder(this, notification)
            .setCategory(android.app.Notification.CATEGORY_TRANSPORT)
            .setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
        // Android 16+ Promoted Ongoing / Live Updates & ColorOS 17 Live Alerts capsule
        runCatching {
            builder.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                .invoke(builder, true)
        }
        runCatching {
            builder.javaClass.getMethod("setShortCriticalText", CharSequence::class.java)
                .invoke(builder, title.take(24))
        }
        val built = builder.build()
        built.extras.apply {
            putBoolean("android.requestPromotedOngoing", true)
            putBoolean("oplus_live_alerts_enabled", true)
            putString("oplus_capsule_type", "media")
            putString("oplus_capsule_title", title)
            putString("oplus_capsule_subtitle", artist)
        }
        return built
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        positionJob = serviceScope.launch {
            while (isActive && player.isPlaying) {
                syncStateFromPlayer()
                // Subtle crossfade volume ramp near end of track if configured
                val crossfadeSec = currentSettings.crossfadeSeconds
                if (crossfadeSec > 0 && player.hasNextMediaItem()) {
                    val dur = player.duration
                    val pos = player.currentPosition
                    if (dur > crossfadeSec * 1000L && pos > 0L) {
                        val remainingMs = dur - pos
                        if (remainingMs in 1L..(crossfadeSec * 1000L)) {
                            player.volume = (remainingMs.toFloat() / (crossfadeSec * 1000f)).coerceIn(0.15f, 1f)
                        } else if (player.volume < 1f) {
                            player.volume = 1f
                        }
                    }
                } else if (player.volume < 1f) {
                    player.volume = 1f
                }
                delay(500L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun attachAudioEffectsIfNeeded() {
        val sessionId = player.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return

        runCatching {
            if (equalizer == null) {
                equalizer = Equalizer(0, sessionId)
            }
            equalizer?.let { eq ->
                eq.enabled = currentSettings.equalizerEnabled
                if (currentSettings.equalizerEnabled) {
                    val bands = eq.numberOfBands.toInt().coerceAtMost(currentSettings.equalizerBandsDb.size)
                    val range = eq.bandLevelRange
                    for (i in 0 until bands) {
                        val db = currentSettings.equalizerBandsDb[i]
                        val mb = (db * 100).coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                        eq.setBandLevel(i.toShort(), mb)
                    }
                }
            }
        }

        runCatching {
            if (loudnessEnhancer == null) {
                loudnessEnhancer = LoudnessEnhancer(sessionId)
            }
            loudnessEnhancer?.let { le ->
                le.enabled = currentSettings.volumeNormalization
                if (currentSettings.volumeNormalization) {
                    le.setTargetGain(180)
                }
            }
        }
    }

    private fun applySettingsInternal(settings: NavTuneSettings) {
        currentSettings = settings
        player.playbackParameters = PlaybackParameters(settings.playbackSpeed)
        player.skipSilenceEnabled = settings.skipSilence
        attachAudioEffectsIfNeeded()
        syncStateFromPlayer()
    }

    private fun setQueueAndPlay(songs: List<NavTuneSong>, startIndex: Int) {
        if (songs.isEmpty()) return
        currentQueue = songs.toMutableList()
        val mediaItems = songs.map(::toMediaItem)
        val safeIdx = startIndex.coerceIn(0, mediaItems.lastIndex)
        player.setMediaItems(mediaItems, safeIdx, 0L)
        player.prepare()
        player.play()
        persistQueueState()
        syncStateFromPlayer()
    }

    private fun toMediaItem(song: NavTuneSong): MediaItem {
        val uri = when {
            song.isLocal && !song.localUri.isNullOrBlank() -> Uri.parse(song.localUri)
            else -> Uri.parse("navtune://track/${song.id}")
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .apply {
                song.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun syncStateFromPlayer() {
        val idx = player.currentMediaItemIndex.takeIf { it in currentQueue.indices } ?: -1
        val currentSong = if (idx >= 0) currentQueue[idx] else null
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: currentSong?.durationMs
            ?: 0L
        val repeat = when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> NavTuneRepeatMode.ALL
            Player.REPEAT_MODE_ONE -> NavTuneRepeatMode.ONE
            else -> NavTuneRepeatMode.OFF
        }
        _playerState.update {
            it.copy(
                currentSong = currentSong,
                queue = currentQueue.toList(),
                currentIndex = idx,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = repeat,
                playbackSpeed = player.playbackParameters.speed,
                outputDeviceLabel = cachedOutputDeviceLabel,
                errorMessage = if (player.playerError != null) it.errorMessage else null,
            )
        }
    }

    private fun resolveOutputDeviceLabel(): String {
        val am = getSystemService(AudioManager::class.java) ?: return "Phone Speaker"
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return when {
            devices.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET } -> "Bluetooth Audio"
            devices.any { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_USB_HEADSET } -> "Wired / USB Audio"
            else -> "Phone Speaker"
        }
    }

    private fun startSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _playerState.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        sleepTimerJob = serviceScope.launch {
            var remaining = minutes * 60_000L
            while (remaining > 0L && isActive) {
                _playerState.update { it.copy(sleepTimerRemainingMs = remaining) }
                delay(1_000L)
                remaining -= 1_000L
            }
            if (isActive) {
                player.pause()
                _playerState.update { it.copy(sleepTimerRemainingMs = null) }
            }
        }
    }

    private fun persistQueueState() {
        val prefs = getSharedPreferences(QUEUE_PREFS, Context.MODE_PRIVATE)
        val snapshot = PersistedNavTuneQueue(
            queue = currentQueue.toList(),
            index = player.currentMediaItemIndex.coerceAtLeast(0),
            positionMs = player.currentPosition.coerceAtLeast(0L),
        )
        runCatching {
            prefs.edit().putString(KEY_QUEUE, json.encodeToString(snapshot)).apply()
        }
    }

    private fun restoreQueueIfPresent() {
        if (currentQueue.isNotEmpty()) return
        val raw = getSharedPreferences(QUEUE_PREFS, Context.MODE_PRIVATE).getString(KEY_QUEUE, null) ?: return
        val restored = runCatching { json.decodeFromString<PersistedNavTuneQueue>(raw) }.getOrNull() ?: return
        if (restored.queue.isEmpty()) return
        currentQueue = restored.queue.toMutableList()
        val safeIdx = restored.index.coerceIn(0, currentQueue.lastIndex)
        player.setMediaItems(currentQueue.map(::toMediaItem), safeIdx, restored.positionMs.coerceAtLeast(0L))
        player.prepare()
        syncStateFromPlayer()
    }

    companion object {
        private const val QUEUE_PREFS = "navtune_queue_state"
        private const val KEY_QUEUE = "queue_snapshot"
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        private val _playerState = MutableStateFlow(NavTunePlayerState())
        val playerState: StateFlow<NavTunePlayerState> = _playerState.asStateFlow()

        @Volatile
        private var currentSettings: NavTuneSettings = NavTuneSettings()

        @Volatile
        private var cachedOutputDeviceLabel: String = "Phone Speaker"

        @Volatile
        private var activeService: NavTunePlaybackService? = null

        private var currentQueue: MutableList<NavTuneSong> = mutableListOf()
        private var pendingPlayAction: (() -> Unit)? = null

        fun registerCoordinator() {
            NavTuneMediaCoordinator.registerMusicPauseCallback {
                activeService?.let { svc ->
                    svc.serviceScope.launch { svc.player.pause() }
                }
            }
        }

        fun ensureStarted(context: Context) {
            registerCoordinator()
            if (activeService != null) return
            val intent = Intent(context, NavTunePlaybackService::class.java)
            runCatching { context.startService(intent) }
        }

        fun playQueue(context: Context, songs: List<NavTuneSong>, startIndex: Int) {
            NavTuneMediaCoordinator.onMusicPlaybackStarted()
            ensureStarted(context)
            val svc = activeService
            if (svc != null) {
                svc.serviceScope.launch { svc.setQueueAndPlay(songs, startIndex) }
            } else {
                currentQueue = songs.toMutableList()
                pendingPlayAction = {
                    activeService?.let { s -> s.serviceScope.launch { s.setQueueAndPlay(songs, startIndex) } }
                }
                // Retry shortly once service binds
                CoroutineScope(Dispatchers.Main.immediate).launch {
                    repeat(20) {
                        delay(50L)
                        val bound = activeService
                        if (bound != null) {
                            pendingPlayAction?.invoke()
                            pendingPlayAction = null
                            return@launch
                        }
                    }
                }
            }
        }

        fun enqueueNext(song: NavTuneSong) {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                val insertIdx = (svc.player.currentMediaItemIndex + 1).coerceIn(0, currentQueue.size)
                currentQueue.add(insertIdx, song)
                svc.player.addMediaItem(insertIdx, svc.toMediaItem(song))
                svc.syncStateFromPlayer()
            }
        }

        fun addToQueue(song: NavTuneSong) {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                if (currentQueue.none { it.id == song.id }) {
                    currentQueue.add(song)
                    svc.player.addMediaItem(svc.toMediaItem(song))
                    svc.syncStateFromPlayer()
                }
            }
        }

        fun removeFromQueue(index: Int) {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                if (index in currentQueue.indices) {
                    currentQueue.removeAt(index)
                    svc.player.removeMediaItem(index)
                    svc.syncStateFromPlayer()
                }
            }
        }

        fun moveQueueItem(fromIndex: Int, toIndex: Int) {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                if (fromIndex in currentQueue.indices && toIndex in currentQueue.indices) {
                    val item = currentQueue.removeAt(fromIndex)
                    currentQueue.add(toIndex, item)
                    svc.player.moveMediaItem(fromIndex, toIndex)
                    svc.syncStateFromPlayer()
                }
            }
        }

        fun togglePlayPause() {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                if (svc.player.isPlaying) {
                    svc.player.pause()
                } else {
                    NavTuneMediaCoordinator.onMusicPlaybackStarted()
                    svc.player.play()
                }
            }
        }

        fun pause() {
            val svc = activeService ?: return
            svc.serviceScope.launch { svc.player.pause() }
        }

        fun seekTo(positionMs: Long) {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                svc.player.seekTo(positionMs.coerceAtLeast(0L))
                svc.syncStateFromPlayer()
            }
        }

        fun skipNext() {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                if (svc.player.hasNextMediaItem()) {
                    svc.player.seekToNextMediaItem()
                    svc.player.play()
                }
            }
        }

        fun skipPrevious() {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                if (svc.player.currentPosition > 3_000L) {
                    svc.player.seekTo(0L)
                } else if (svc.player.hasPreviousMediaItem()) {
                    svc.player.seekToPreviousMediaItem()
                    svc.player.play()
                }
            }
        }

        fun toggleShuffle() {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                svc.player.shuffleModeEnabled = !svc.player.shuffleModeEnabled
                svc.syncStateFromPlayer()
            }
        }

        fun cycleRepeatMode() {
            val svc = activeService ?: return
            svc.serviceScope.launch {
                svc.player.repeatMode = when (svc.player.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
                svc.syncStateFromPlayer()
            }
        }

        fun clearQueue() {
            val svc = activeService
            if (svc != null) {
                svc.serviceScope.launch {
                    svc.player.stop()
                    svc.player.clearMediaItems()
                    currentQueue.clear()
                    svc.persistQueueState()
                    svc.syncStateFromPlayer()
                }
            } else {
                currentQueue.clear()
                _playerState.value = NavTunePlayerState()
            }
        }

        fun setSleepTimerMinutes(minutes: Int?) {
            activeService?.startSleepTimer(minutes)
        }

        fun applySettings(settings: NavTuneSettings) {
            currentSettings = settings
            activeService?.let { svc ->
                svc.serviceScope.launch { svc.applySettingsInternal(settings) }
            }
        }
    }
}
