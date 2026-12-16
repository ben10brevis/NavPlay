package com.nuvio.app.features.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.sun.jna.NativeLibrary
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import kotlin.concurrent.thread
import kotlin.math.roundToInt
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.media.TrackType
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurfaceAdapters
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

/**
 * Thread-safe video frame transfer buffer between VLC's native render callback thread and the
 * Swing EDT where Compose/Skia renders. The Skia [Bitmap] itself is owned exclusively by the EDT.
 */
private class DesktopFrameTransfer {
    private val lock = Any()
    private var stagingBytes = ByteArray(0)
    private var readyBytes = ByteArray(0)
    private var readyWidth = 0
    private var readyHeight = 0
    private var dirty = false

    private var edtBytes = ByteArray(0)
    private var edtBitmap: Bitmap? = null
    private var edtComposeBitmap: ImageBitmap? = null
    private var edtWidth = 0
    private var edtHeight = 0

    fun submitFrame(src: ByteBuffer, width: Int, height: Int): Boolean {
        val expectedBytes = width * height * 4
        if (expectedBytes <= 0 || src.remaining() < expectedBytes) return false
        if (stagingBytes.size != expectedBytes) {
            stagingBytes = ByteArray(expectedBytes)
        }
        src.get(stagingBytes, 0, expectedBytes)
        synchronized(lock) {
            val prevReady = readyBytes
            readyBytes = stagingBytes
            stagingBytes = if (prevReady.size == expectedBytes) prevReady else ByteArray(expectedBytes)
            readyWidth = width
            readyHeight = height
            dirty = true
        }
        return true
    }

    fun acquireComposeBitmapOnEdt(): ImageBitmap? {
        var w = 0
        var h = 0
        var hasNewFrame = false
        synchronized(lock) {
            if (dirty && readyWidth > 0 && readyHeight > 0) {
                w = readyWidth
                h = readyHeight
                val prevEdt = edtBytes
                edtBytes = readyBytes
                readyBytes = if (prevEdt.size == edtBytes.size) prevEdt else ByteArray(0)
                dirty = false
                hasNewFrame = true
            }
        }
        if (hasNewFrame) {
            val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
            if (edtBitmap == null || edtWidth != w || edtHeight != h) {
                runCatching { edtBitmap?.close() }
                val bmp = Bitmap().apply { allocPixels(info) }
                edtBitmap = bmp
                edtComposeBitmap = bmp.asComposeImageBitmap()
                edtWidth = w
                edtHeight = h
            }
            val bmp = edtBitmap
            if (bmp != null && edtBytes.size == w * h * 4) {
                bmp.installPixels(info, edtBytes, w * 4)
                bmp.notifyPixelsChanged()
            }
        }
        return edtComposeBitmap
    }

    fun closeOnEdt() {
        synchronized(lock) {
            dirty = false
            readyWidth = 0
            readyHeight = 0
            readyBytes = ByteArray(0)
        }
        stagingBytes = ByteArray(0)
        edtBytes = ByteArray(0)
        edtComposeBitmap = null
        runCatching { edtBitmap?.close() }
        edtBitmap = null
    }
}

internal fun findWindowsVlcInstallDir(): String? {
    val candidates = buildList {
        System.getenv("VLC_PLUGIN_PATH")?.takeIf { it.isNotBlank() }?.let { pluginDir ->
            File(pluginDir).parentFile?.absolutePath?.let(::add)
        }
        System.getenv("ProgramFiles")?.takeIf { it.isNotBlank() }?.let { add("$it\\VideoLAN\\VLC") }
        System.getenv("ProgramW6432")?.takeIf { it.isNotBlank() }?.let { add("$it\\VideoLAN\\VLC") }
        System.getenv("ProgramFiles(x86)")?.takeIf { it.isNotBlank() }?.let { add("$it\\VideoLAN\\VLC") }
        System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }?.let { add("$it\\Programs\\VideoLAN\\VLC") }
        add("C:\\Program Files\\VideoLAN\\VLC")
        add("C:\\Program Files (x86)\\VideoLAN\\VLC")
        System.getenv("PATH")?.split(File.pathSeparatorChar)?.forEach { entry ->
            if (entry.isNotBlank()) add(entry.trim())
        }
    }.distinct()
    return candidates.firstOrNull { dir -> File(dir, "libvlc.dll").isFile }
}

internal fun resolveDesktopMediaSourceMrl(sourceUrl: String): String {
    if (!sourceUrl.startsWith("file:", ignoreCase = true)) return sourceUrl
    return runCatching { File(URI(sourceUrl)).absolutePath }.getOrDefault(sourceUrl)
}

@Composable
actual fun PlatformPlayerSurface(
    sourceUrl: String,
    sourceAudioUrl: String?,
    sourceHeaders: Map<String, String>,
    sourceResponseHeaders: Map<String, String>,
    clearKeys: String?,
    externalSubtitles: List<com.nuvio.app.features.streams.StreamSubtitle>,
    streamType: String?,
    useYoutubeChunkedPlayback: Boolean,
    modifier: Modifier,
    playWhenReady: Boolean,
    initialPositionMs: Long?,
    initialPositionRequestKey: String?,
    resizeMode: PlayerResizeMode,
    playbackEngine: AndroidPlaybackEngine?,
    useNativeController: Boolean,
    onInitialPositionHandled: (key: String, handled: Boolean) -> Unit,
    onControllerReady: (PlayerEngineController) -> Unit,
    onSnapshot: (PlayerPlaybackSnapshot) -> Unit,
    onError: (String?) -> Unit,
) {
    var frameTick by remember { mutableLongStateOf(0L) }
    var vlcMissingMessage by remember { mutableStateOf<String?>(null) }

    val holder = remember {
        runCatching {
            val vlcDir = findWindowsVlcInstallDir()
            val args = buildList {
                add("--no-video-title-show")
                add("--quiet")
                add("--no-osd")
                // Disable hardware zero-copy so CallbackVideoSurface always receives RV32 frames on Windows.
                add("--avcodec-hw=none")
                add("--avcodec-threads=4")
                add("--network-caching=1000")
                add("--file-caching=300")
                if (vlcDir != null) {
                    NativeLibrary.addSearchPath("libvlc", vlcDir)
                    NativeLibrary.addSearchPath("libvlccore", vlcDir)
                    val pluginDir = File(vlcDir, "plugins")
                    if (pluginDir.isDirectory) {
                        add("--plugin-path=${pluginDir.absolutePath}")
                    }
                }
            }
            MediaPlayerFactory(*args.toTypedArray())
        }.getOrElse { err ->
            vlcMissingMessage =
                "VLC media player (64-bit) is required for built-in Desktop playback. Install VLC or use Open in External Player (${err.message})."
            null
        }
    }

    if (holder == null) {
        Box(
            modifier = modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = vlcMissingMessage ?: "Video player unavailable",
                color = Color.White,
            )
        }
        LaunchedEffect(vlcMissingMessage) {
            onError(vlcMissingMessage)
        }
        return
    }

    val mediaPlayer = remember(holder) { holder.mediaPlayers().newEmbeddedMediaPlayer() }
    val pendingInitialSeekMs = remember(mediaPlayer) { AtomicReference<Long?>(null) }
    val pendingInitialKeyRef = remember(mediaPlayer) { AtomicReference<String?>(null) }
    val cachedAudioTracksRef = remember(mediaPlayer) { AtomicReference<List<AudioTrack>>(emptyList()) }
    val cachedSubtitleTracksRef = remember(mediaPlayer) { AtomicReference<List<SubtitleTrack>>(emptyList()) }
    val cachedVideoQualitiesRef = remember(mediaPlayer) { AtomicReference<List<VideoQualityOption>>(emptyList()) }
    val autoVideoQualityRef = remember(mediaPlayer) { AtomicBoolean(true) }
    val preferredAudioAppliedRef = remember(mediaPlayer) { AtomicBoolean(false) }
    val frameTransfer = remember(mediaPlayer) { DesktopFrameTransfer() }

    DisposableEffect(mediaPlayer, holder) {
        val disposed = AtomicBoolean(false)
        val uiPending = AtomicBoolean(false)
        val lastProgressSnapshotMs = AtomicLong(0L)
        val playbackState = object {
            @Volatile var videoWidth = 0
            @Volatile var videoHeight = 0
            @Volatile var lastPosition = 0L
            @Volatile var lastDuration = 0L
            @Volatile var isPlayingState = false
            @Volatile var isBufferingState = true
            @Volatile var curW = 0
            @Volatile var curH = 0
        }

        val bufferFormatCallback = object : BufferFormatCallback {
            override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
                val w = sourceWidth.coerceAtLeast(1)
                val h = sourceHeight.coerceAtLeast(1)
                playbackState.videoWidth = w
                playbackState.videoHeight = h
                return RV32BufferFormat(w, h)
            }

            override fun allocatedBuffers(buffers: Array<out ByteBuffer>) = Unit
        }

        val renderCallback = RenderCallback { _, nativeBuffers, bufferFormat ->
            if (disposed.get()) return@RenderCallback
            val w = bufferFormat.width
            val h = bufferFormat.height
            if (w <= 0 || h <= 0 || nativeBuffers.isEmpty()) return@RenderCallback
            val src = nativeBuffers[0].duplicate()
            src.rewind()
            if (frameTransfer.submitFrame(src, w, h) && uiPending.compareAndSet(false, true)) {
                SwingUtilities.invokeLater {
                    uiPending.set(false)
                    if (!disposed.get()) {
                        frameTick += 1L
                    }
                }
            }
        }

        mediaPlayer.videoSurface().set(
            CallbackVideoSurface(
                bufferFormatCallback,
                renderCallback,
                true,
                VideoSurfaceAdapters.getVideoSurfaceAdapter(),
            ),
        )

        fun refreshDurationFromPlayer() {
            if (disposed.get()) return
            val len = runCatching { mediaPlayer.status().length() }.getOrDefault(0L)
            if (len > 0L) {
                playbackState.lastDuration = len
            }
        }

        fun applyPendingInitialSeekIfReady() {
            if (disposed.get()) return
            val target = pendingInitialSeekMs.get() ?: return
            if (target <= 0L) {
                pendingInitialSeekMs.set(null)
                return
            }
            if (playbackState.lastDuration > 0L || runCatching { mediaPlayer.status().isSeekable }.getOrDefault(false)) {
                pendingInitialSeekMs.set(null)
                val clamped = if (playbackState.lastDuration > 0L) {
                    target.coerceIn(0L, playbackState.lastDuration)
                } else {
                    target
                }
                mediaPlayer.controls().setTime(clamped)
                playbackState.lastPosition = clamped
                val key = pendingInitialKeyRef.getAndSet(null)
                if (key != null) {
                    SwingUtilities.invokeLater {
                        if (!disposed.get()) onInitialPositionHandled(key, true)
                    }
                }
            }
        }

        fun emitSnapshot(force: Boolean = true) {
            if (disposed.get()) return
            if (!force) {
                val now = System.currentTimeMillis()
                val prev = lastProgressSnapshotMs.get()
                if (now - prev < 200L) return
                lastProgressSnapshotMs.set(now)
            } else {
                lastProgressSnapshotMs.set(System.currentTimeMillis())
            }
            val snap = PlayerPlaybackSnapshot(
                isLoading = playbackState.isBufferingState,
                isOpening = false,
                isPlaying = playbackState.isPlayingState,
                positionMs = playbackState.lastPosition,
                durationMs = playbackState.lastDuration,
                videoWidth = playbackState.curW,
                videoHeight = playbackState.curH,
            )
            SwingUtilities.invokeLater {
                if (!disposed.get()) onSnapshot(snap)
            }
        }

        val listener = object : MediaPlayerEventAdapter() {
            override fun playing(mediaPlayer: MediaPlayer) {
                playbackState.isPlayingState = true
                playbackState.isBufferingState = false
                refreshDurationFromPlayer()
                applyPendingInitialSeekIfReady()
                emitSnapshot(force = true)
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                playbackState.isPlayingState = false
                playbackState.isBufferingState = false
                refreshDurationFromPlayer()
                emitSnapshot(force = true)
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                playbackState.isPlayingState = false
                playbackState.isBufferingState = false
                emitSnapshot(force = true)
            }

            override fun finished(mediaPlayer: MediaPlayer) {
                playbackState.isPlayingState = false
                playbackState.isBufferingState = false
                val snap = PlayerPlaybackSnapshot(
                    isLoading = false,
                    isOpening = false,
                    isPlaying = false,
                    isEnded = true,
                    positionMs = playbackState.lastDuration.takeIf { it > 0L } ?: playbackState.lastPosition,
                    durationMs = playbackState.lastDuration,
                    videoWidth = playbackState.curW,
                    videoHeight = playbackState.curH,
                )
                SwingUtilities.invokeLater {
                    if (!disposed.get()) onSnapshot(snap)
                }
            }

            override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                playbackState.isBufferingState = newCache < 100f
                if (!playbackState.isBufferingState) {
                    refreshDurationFromPlayer()
                }
                emitSnapshot(force = !playbackState.isBufferingState)
            }

            override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                playbackState.lastPosition = newTime.coerceAtLeast(0L)
                if (playbackState.lastDuration <= 0L) refreshDurationFromPlayer()
                emitSnapshot(force = false)
            }

            override fun positionChanged(mediaPlayer: MediaPlayer, newPosition: Float) {
                val dur = playbackState.lastDuration
                if (dur > 0L && newPosition in 0f..1f) {
                    playbackState.lastPosition = (newPosition * dur).toLong().coerceIn(0L, dur)
                    emitSnapshot(force = false)
                }
            }

            override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                playbackState.lastDuration = newLength.coerceAtLeast(0L)
                applyPendingInitialSeekIfReady()
                emitSnapshot(force = true)
            }

            override fun videoOutput(mediaPlayer: MediaPlayer, newCount: Int) {
                playbackState.curW = playbackState.videoWidth
                playbackState.curH = playbackState.videoHeight
                refreshDurationFromPlayer()
                emitSnapshot(force = true)
            }

            override fun elementaryStreamAdded(mediaPlayer: MediaPlayer, type: TrackType, id: Int) {
                if (type == TrackType.AUDIO) {
                    cachedAudioTracksRef.set(emptyList())
                } else if (type == TrackType.TEXT) {
                    cachedSubtitleTracksRef.set(emptyList())
                } else if (type == TrackType.VIDEO) {
                    cachedVideoQualitiesRef.set(emptyList())
                }
                emitSnapshot(force = true)
            }

            override fun elementaryStreamSelected(mediaPlayer: MediaPlayer, type: TrackType, id: Int) {
                emitSnapshot(force = true)
            }

            override fun error(mediaPlayer: MediaPlayer) {
                playbackState.isBufferingState = false
                playbackState.isPlayingState = false
                SwingUtilities.invokeLater {
                    if (!disposed.get()) onError("Unable to play this stream in VLC")
                }
            }
        }
        mediaPlayer.events().addMediaPlayerEventListener(listener)

        val controller = object : PlayerEngineController {
            override fun play() {
                if (disposed.get()) return
                mediaPlayer.controls().setPause(false)
                if (!mediaPlayer.status().isPlaying) {
                    mediaPlayer.controls().play()
                }
                playbackState.isPlayingState = true
                emitSnapshot(force = true)
            }

            override fun pause() {
                if (disposed.get()) return
                mediaPlayer.controls().setPause(true)
                playbackState.isPlayingState = false
                emitSnapshot(force = true)
            }

            override fun seekTo(positionMs: Long) {
                if (disposed.get()) return
                refreshDurationFromPlayer()
                val maxPos = playbackState.lastDuration.takeIf { it > 0L } ?: Long.MAX_VALUE
                val target = positionMs.coerceIn(0L, maxPos)
                mediaPlayer.controls().setTime(target)
                playbackState.lastPosition = target
                emitSnapshot(force = true)
            }

            override fun seekBy(offsetMs: Long) {
                if (disposed.get()) return
                refreshDurationFromPlayer()
                val current = mediaPlayer.status().time().takeIf { it >= 0L } ?: playbackState.lastPosition
                seekTo(current + offsetMs)
            }

            override fun retry() {
                if (disposed.get()) return
                thread(isDaemon = true, name = "navplay-vlc-retry") {
                    if (disposed.get()) return@thread
                    runCatching {
                        mediaPlayer.controls().stop()
                        mediaPlayer.controls().play()
                    }
                }
            }

            override fun setPlaybackSpeed(speed: Float) {
                if (!disposed.get()) mediaPlayer.controls().setRate(speed)
            }

            override fun setMuted(muted: Boolean) {
                if (!disposed.get()) mediaPlayer.audio().setMute(muted)
            }

            override fun getAudioTracks(): List<AudioTrack> {
                if (disposed.get()) return emptyList()
                val selectedId = runCatching { mediaPlayer.audio().track() }.getOrDefault(-1)
                val descriptions = runCatching {
                    mediaPlayer.audio().trackDescriptions().mapNotNull { td ->
                        td?.let { DesktopVlcTrackDescription(id = it.id(), description = it.description()) }
                    }
                }.getOrDefault(emptyList())
                val mediaTracks = runCatching {
                    mediaPlayer.media().info()?.audioTracks().orEmpty().map { info ->
                        DesktopVlcMediaTrackInfo(
                            id = info.id(),
                            language = info.language(),
                            description = info.description(),
                            codecName = info.codecName(),
                            channels = info.channels(),
                        )
                    }
                }.getOrDefault(emptyList())
                val built = buildDesktopAudioTracks(
                    descriptions = descriptions,
                    mediaTracks = mediaTracks,
                    selectedTrackId = selectedId,
                )
                if (built.isNotEmpty()) {
                    cachedAudioTracksRef.set(built)
                    return built
                }
                return cachedAudioTracksRef.get().map { it.copy(isSelected = it.index == selectedId) }
            }

            override fun getSubtitleTracks(): List<SubtitleTrack> {
                if (disposed.get()) return emptyList()
                val selectedId = runCatching { mediaPlayer.subpictures().track() }.getOrDefault(-1)
                val descriptions = runCatching {
                    mediaPlayer.subpictures().trackDescriptions().mapNotNull { td ->
                        td?.let { DesktopVlcTrackDescription(id = it.id(), description = it.description()) }
                    }
                }.getOrDefault(emptyList())
                val mediaTracks = runCatching {
                    mediaPlayer.media().info()?.textTracks().orEmpty().map { info ->
                        DesktopVlcMediaTrackInfo(
                            id = info.id(),
                            language = info.language(),
                            description = info.description(),
                            codecName = info.codecName(),
                        )
                    }
                }.getOrDefault(emptyList())
                val built = buildDesktopSubtitleTracks(
                    descriptions = descriptions,
                    mediaTracks = mediaTracks,
                    selectedTrackId = selectedId,
                )
                if (built.isNotEmpty()) {
                    cachedSubtitleTracksRef.set(built)
                    return built
                }
                return cachedSubtitleTracksRef.get().map { it.copy(isSelected = it.index == selectedId) }
            }

            override fun applyAudioLanguagePreferences(languages: List<String>) {
                if (disposed.get() || preferredAudioAppliedRef.get() || languages.isEmpty()) return
                val tracks = getAudioTracks()
                if (tracks.isEmpty()) return
                preferredAudioAppliedRef.set(true)
                val preferred = findPreferredDesktopAudioTrack(tracks, languages) ?: return
                if (!preferred.isSelected) {
                    selectAudioTrack(preferred.index)
                }
            }

            override fun selectAudioTrack(index: Int) {
                if (disposed.get()) return
                runCatching { mediaPlayer.audio().setTrack(index) }
                val cached = cachedAudioTracksRef.get()
                if (cached.isNotEmpty()) {
                    cachedAudioTracksRef.set(cached.map { it.copy(isSelected = it.index == index) })
                }
                emitSnapshot(force = true)
            }

            override fun selectSubtitleTrack(index: Int) {
                if (disposed.get()) return
                runCatching { mediaPlayer.subpictures().setTrack(index) }
                val cached = cachedSubtitleTracksRef.get()
                if (cached.isNotEmpty()) {
                    cachedSubtitleTracksRef.set(cached.map { it.copy(isSelected = it.index == index) })
                }
                emitSnapshot(force = true)
            }

            override fun setSubtitleUri(url: String) {
                if (!disposed.get()) mediaPlayer.subpictures().setSubTitleUri(url)
            }

            override fun clearExternalSubtitle() {
                if (!disposed.get()) mediaPlayer.subpictures().setTrack(-1)
            }

            override fun clearExternalSubtitleAndSelect(trackIndex: Int) {
                selectSubtitleTrack(trackIndex)
            }

            override fun getVideoQualities(): List<VideoQualityOption> {
                if (disposed.get()) return emptyList()
                val selectedId = runCatching { mediaPlayer.video().track() }.getOrDefault(-1)
                val infoList = runCatching {
                    mediaPlayer.media().info()?.videoTracks().orEmpty().filter { it.id() >= 0 }
                }.getOrDefault(emptyList())
                val auto = autoVideoQualityRef.get()
                val built = buildVideoQualityOptions(
                    infoList.map { info ->
                        RawVideoQualityCandidate(
                            id = info.id().toString(),
                            width = info.width(),
                            height = info.height(),
                            bitrate = info.bitRate(),
                            isSelected = !auto && info.id() == selectedId,
                        )
                    },
                )
                if (built.isNotEmpty()) {
                    cachedVideoQualitiesRef.set(built)
                    return built
                }
                return cachedVideoQualitiesRef.get().map { it.copy(isSelected = !auto && it.id == selectedId.toString()) }
            }

            override fun isAutoVideoQuality(): Boolean = autoVideoQualityRef.get()

            override fun selectVideoQuality(optionId: String?) {
                if (disposed.get()) return
                if (optionId == null) {
                    autoVideoQualityRef.set(true)
                    runCatching { mediaPlayer.video().setTrack(-1) }
                } else {
                    val trackId = optionId.toIntOrNull() ?: return
                    autoVideoQualityRef.set(false)
                    runCatching { mediaPlayer.video().setTrack(trackId) }
                }
                emitSnapshot(force = true)
            }
        }
        onControllerReady(controller)

        onDispose {
            disposed.set(true)
            runCatching { mediaPlayer.events().removeMediaPlayerEventListener(listener) }
            frameTransfer.closeOnEdt()
            // Never call blocking libvlc stop()/release() synchronously on the Swing EDT;
            // doing so deadlocks window close ('X') or Back navigation while VLC threads wind down.
            thread(isDaemon = true, name = "navplay-vlc-dispose") {
                runCatching { mediaPlayer.controls().stop() }
                runCatching { mediaPlayer.release() }
                runCatching { holder.release() }
            }
        }
    }

    LaunchedEffect(sourceUrl, sourceAudioUrl, initialPositionRequestKey) {
        cachedAudioTracksRef.set(emptyList())
        cachedSubtitleTracksRef.set(emptyList())
        cachedVideoQualitiesRef.set(emptyList())
        autoVideoQualityRef.set(true)
        preferredAudioAppliedRef.set(false)
        val mrl = resolveDesktopMediaSourceMrl(sourceUrl)
        val options = buildList {
            sourceHeaders.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value?.let {
                add(":http-user-agent=$it")
            }
            sourceHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value?.let {
                add(":http-referrer=$it")
            }
            sourceAudioUrl?.takeIf { it.isNotBlank() }?.let {
                add(":input-slave=${resolveDesktopMediaSourceMrl(it)}")
            }
        }.toTypedArray()

        if (initialPositionMs != null && initialPositionMs > 0L) {
            pendingInitialSeekMs.set(initialPositionMs)
            pendingInitialKeyRef.set(initialPositionRequestKey)
        } else {
            pendingInitialSeekMs.set(null)
            pendingInitialKeyRef.set(null)
            initialPositionRequestKey?.let { onInitialPositionHandled(it, false) }
        }

        if (playWhenReady) {
            mediaPlayer.media().play(mrl, *options)
        } else {
            mediaPlayer.media().prepare(mrl, *options)
        }
    }

    Canvas(modifier = modifier.fillMaxSize().background(Color.Black)) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val bmp = frameTransfer.acquireComposeBitmapOnEdt() ?: return@Canvas
        val cw = size.width
        val ch = size.height
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = when (resizeMode) {
            PlayerResizeMode.Fill, PlayerResizeMode.Zoom -> maxOf(cw / bw, ch / bh)
            PlayerResizeMode.Fit -> minOf(cw / bw, ch / bh)
        }
        val dw = (bw * scale).roundToInt().coerceAtLeast(1)
        val dh = (bh * scale).roundToInt().coerceAtLeast(1)
        val ox = ((cw - dw) / 2f).roundToInt()
        val oy = ((ch - dh) / 2f).roundToInt()
        drawImage(
            image = bmp,
            dstOffset = IntOffset(ox, oy),
            dstSize = IntSize(dw, dh),
        )
    }
}

internal data class DesktopVlcTrackDescription(
    val id: Int,
    val description: String?,
)

internal data class DesktopVlcMediaTrackInfo(
    val id: Int,
    val language: String?,
    val description: String?,
    val codecName: String?,
    val channels: Int = 0,
)

internal fun buildDesktopAudioTracks(
    descriptions: List<DesktopVlcTrackDescription>,
    mediaTracks: List<DesktopVlcMediaTrackInfo>,
    selectedTrackId: Int,
): List<AudioTrack> {
    val validDescriptions = descriptions.filter { it.id >= 0 }
    val validMediaTracks = mediaTracks.filter { it.id >= 0 }
    val infoById = validMediaTracks.associateBy { it.id }
    val singleFallbackInfo = if (validDescriptions.size == 1 && validMediaTracks.size == 1) {
        validMediaTracks.first()
    } else {
        null
    }
    if (validDescriptions.isNotEmpty()) {
        return validDescriptions.map { td ->
            val info = infoById[td.id] ?: singleFallbackInfo
            val rawDesc = td.description?.trim().orEmpty()
            val infoDesc = info?.description?.trim().orEmpty()
            val language = normalizeDesktopTrackLanguage(info?.language)
                ?: parseVlcTrackLanguage(rawDesc)
                ?: parseVlcTrackLanguage(infoDesc)
            val baseLabel = when {
                rawDesc.isNotBlank() -> rawDesc
                infoDesc.isNotBlank() -> infoDesc
                language != null -> language
                else -> "Audio ${td.id}"
            }
            val metaSuffix = formatDesktopAudioMetaSuffix(info, baseLabel)
            AudioTrack(
                index = td.id,
                id = td.id.toString(),
                label = if (metaSuffix != null) "$baseLabel ($metaSuffix)" else baseLabel,
                language = language,
                isSelected = td.id == selectedTrackId,
            )
        }
    }
    return validMediaTracks.map { info ->
        val language = normalizeDesktopTrackLanguage(info.language)
            ?: parseVlcTrackLanguage(info.description)
        val baseLabel = info.description?.trim()?.takeIf { it.isNotBlank() }
            ?: language
            ?: "Audio ${info.id}"
        val metaSuffix = formatDesktopAudioMetaSuffix(info, baseLabel)
        AudioTrack(
            index = info.id,
            id = info.id.toString(),
            label = if (metaSuffix != null) "$baseLabel ($metaSuffix)" else baseLabel,
            language = language,
            isSelected = info.id == selectedTrackId,
        )
    }
}

internal fun buildDesktopSubtitleTracks(
    descriptions: List<DesktopVlcTrackDescription>,
    mediaTracks: List<DesktopVlcMediaTrackInfo>,
    selectedTrackId: Int,
): List<SubtitleTrack> {
    val validDescriptions = descriptions.filter { it.id >= 0 }
    val validMediaTracks = mediaTracks.filter { it.id >= 0 }
    val infoById = validMediaTracks.associateBy { it.id }
    val singleFallbackInfo = if (validDescriptions.size == 1 && validMediaTracks.size == 1) {
        validMediaTracks.first()
    } else {
        null
    }
    if (validDescriptions.isNotEmpty()) {
        return validDescriptions.map { td ->
            val info = infoById[td.id] ?: singleFallbackInfo
            val rawDesc = td.description?.trim().orEmpty()
            val infoDesc = info?.description?.trim().orEmpty()
            val language = normalizeDesktopTrackLanguage(info?.language)
                ?: parseVlcTrackLanguage(rawDesc)
                ?: parseVlcTrackLanguage(infoDesc)
            val label = when {
                rawDesc.isNotBlank() -> rawDesc
                infoDesc.isNotBlank() -> infoDesc
                language != null -> language
                else -> "Subtitle ${td.id}"
            }
            SubtitleTrack(
                index = td.id,
                id = td.id.toString(),
                label = label,
                language = language,
                isSelected = td.id == selectedTrackId,
                isForced = label.contains("forced", ignoreCase = true),
                formatBadge = subtitleFormatBadgeForCodec(info?.codecName),
            )
        }
    }
    return validMediaTracks.map { info ->
        val language = normalizeDesktopTrackLanguage(info.language)
            ?: parseVlcTrackLanguage(info.description)
        val label = info.description?.trim()?.takeIf { it.isNotBlank() }
            ?: language
            ?: "Subtitle ${info.id}"
        SubtitleTrack(
            index = info.id,
            id = info.id.toString(),
            label = label,
            language = language,
            isSelected = info.id == selectedTrackId,
            isForced = label.contains("forced", ignoreCase = true),
            formatBadge = subtitleFormatBadgeForCodec(info.codecName),
        )
    }
}

internal fun findPreferredDesktopAudioTrack(
    tracks: List<AudioTrack>,
    targetLanguages: List<String>,
): AudioTrack? {
    for (target in targetLanguages) {
        val normalizedTarget = normalizeLanguageCode(target) ?: continue
        val match = tracks.firstOrNull { track ->
            val trackCode = normalizeLanguageCode(track.language)
                ?: normalizeLanguageCode(parseVlcTrackLanguage(track.label))
            trackCode == normalizedTarget ||
                track.label.contains(target, ignoreCase = true)
        }
        if (match != null) return match
    }
    return null
}

private fun normalizeDesktopTrackLanguage(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
        ?: return null
    return trimmed
}

private fun formatDesktopAudioMetaSuffix(
    info: DesktopVlcMediaTrackInfo?,
    existingLabel: String,
): String? {
    if (info == null) return null
    val parts = buildList {
        val codec = info.codecName?.trim()?.uppercase()?.takeIf {
            it.isNotBlank() && !existingLabel.contains(it, ignoreCase = true)
        }
        if (codec != null) add(codec)
        val channels = when (info.channels) {
            1 -> "Mono"
            2 -> "Stereo"
            6 -> "5.1"
            8 -> "7.1"
            in 3..32 -> "${info.channels}ch"
            else -> null
        }
        if (channels != null && !existingLabel.contains(channels, ignoreCase = true)) {
            add(channels)
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
}

private val VLC_TRACK_LANG_REGEX = Regex("\\[([^\\]]+)]")

internal fun parseVlcTrackLanguage(description: String?): String? {
    if (description.isNullOrBlank()) return null
    val bracketed = VLC_TRACK_LANG_REGEX.find(description)?.groupValues?.getOrNull(1)?.trim()
    return bracketed?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
}
