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
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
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
    val latestFrameRef = remember { AtomicReference<ImageBitmap?>(null) }
    var vlcMissingMessage by remember { mutableStateOf<String?>(null) }

    val holder = remember {
        runCatching {
            val vlcPaths = listOf(
                "C:\\Program Files\\VideoLAN\\VLC",
                "C:\\Program Files (x86)\\VideoLAN\\VLC",
            )
            vlcPaths.firstOrNull { File(it, "libvlc.dll").isFile }?.let { dir ->
                NativeLibrary.addSearchPath("libvlc", dir)
                NativeLibrary.addSearchPath("libvlccore", dir)
            }
            // Disable hardware zero-copy so CallbackVideoSurface always receives RV32 frames on Windows,
            // and cap VLC decode/network buffers to keep desktop memory footprint low.
            MediaPlayerFactory(
                "--no-video-title-show",
                "--quiet",
                "--no-osd",
                "--avcodec-hw=none",
                "--avcodec-threads=4",
                "--network-caching=800",
                "--file-caching=300",
            )
        }.getOrElse { err ->
            vlcMissingMessage = "VLC runtime (libvlc) not found. Install VLC media player for Windows playback (${err.message})."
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
        LaunchedEffect(Unit) {
            onError(vlcMissingMessage)
        }
        return
    }

    val mediaPlayer = remember(holder) { holder.mediaPlayers().newEmbeddedMediaPlayer() }
    val pendingInitialSeekMs = remember(mediaPlayer) { AtomicReference<Long?>(null) }
    val pendingInitialKeyRef = remember(mediaPlayer) { AtomicReference<String?>(null) }

    DisposableEffect(mediaPlayer, holder) {
        val disposed = AtomicBoolean(false)
        val uiPending = AtomicBoolean(false)
        var videoWidth = 0
        var videoHeight = 0
        var pixelBuffers = arrayOf(ByteArray(0), ByteArray(0))
        var frameBitmaps = arrayOf(Bitmap(), Bitmap())
        var composeBitmaps = arrayOf<ImageBitmap?>(null, null)
        var activeBufferIdx = 0
        var imageInfo = ImageInfo(1, 1, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)

        val bufferFormatCallback = object : BufferFormatCallback {
            override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
                val w = sourceWidth.coerceAtLeast(1)
                val h = sourceHeight.coerceAtLeast(1)
                videoWidth = w
                videoHeight = h
                val needed = w * h * 4
                imageInfo = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
                if (pixelBuffers[0].size != needed) {
                    pixelBuffers = arrayOf(ByteArray(needed), ByteArray(needed))
                    frameBitmaps.forEach { runCatching { it.close() } }
                    frameBitmaps = arrayOf(
                        Bitmap().apply { allocPixels(imageInfo) },
                        Bitmap().apply { allocPixels(imageInfo) },
                    )
                    composeBitmaps = arrayOf(
                        frameBitmaps[0].asComposeImageBitmap(),
                        frameBitmaps[1].asComposeImageBitmap(),
                    )
                }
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
            val expectedBytes = w * h * 4
            if (src.remaining() < expectedBytes) return@RenderCallback

            val nextIdx = 1 - activeBufferIdx
            val dst = pixelBuffers[nextIdx]
            if (dst.size != expectedBytes) return@RenderCallback
            src.get(dst, 0, expectedBytes)
            val bmp = frameBitmaps[nextIdx]
            bmp.installPixels(imageInfo, dst, w * 4)
            bmp.notifyPixelsChanged()
            activeBufferIdx = nextIdx

            latestFrameRef.set(composeBitmaps[nextIdx])
            if (uiPending.compareAndSet(false, true)) {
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

        var lastPosition = 0L
        var lastDuration = 0L
        var isPlayingState = false
        var isBufferingState = true
        var curW = 0
        var curH = 0

        fun refreshDurationFromPlayer() {
            val len = runCatching { mediaPlayer.status().length() }.getOrDefault(0L)
            if (len > 0L) {
                lastDuration = len
            }
        }

        fun applyPendingInitialSeekIfReady() {
            val target = pendingInitialSeekMs.get() ?: return
            if (target <= 0L) {
                pendingInitialSeekMs.set(null)
                return
            }
            if (lastDuration > 0L || runCatching { mediaPlayer.status().isSeekable }.getOrDefault(false)) {
                pendingInitialSeekMs.set(null)
                val clamped = if (lastDuration > 0L) target.coerceIn(0L, lastDuration) else target
                mediaPlayer.controls().setTime(clamped)
                lastPosition = clamped
                val key = pendingInitialKeyRef.getAndSet(null)
                if (key != null) {
                    SwingUtilities.invokeLater {
                        if (!disposed.get()) onInitialPositionHandled(key, true)
                    }
                }
            }
        }

        fun emitSnapshot() {
            val snap = PlayerPlaybackSnapshot(
                isLoading = isBufferingState,
                isOpening = false,
                isPlaying = isPlayingState,
                positionMs = lastPosition,
                durationMs = lastDuration,
                videoWidth = curW,
                videoHeight = curH,
            )
            SwingUtilities.invokeLater {
                if (!disposed.get()) onSnapshot(snap)
            }
        }

        val listener = object : MediaPlayerEventAdapter() {
            override fun playing(mediaPlayer: MediaPlayer) {
                isPlayingState = true
                isBufferingState = false
                refreshDurationFromPlayer()
                applyPendingInitialSeekIfReady()
                emitSnapshot()
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                isPlayingState = false
                isBufferingState = false
                refreshDurationFromPlayer()
                emitSnapshot()
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                isPlayingState = false
                isBufferingState = false
                emitSnapshot()
            }

            override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                isBufferingState = newCache < 100f
                refreshDurationFromPlayer()
                emitSnapshot()
            }

            override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                lastPosition = newTime.coerceAtLeast(0L)
                if (lastDuration <= 0L) refreshDurationFromPlayer()
                emitSnapshot()
            }

            override fun positionChanged(mediaPlayer: MediaPlayer, newPosition: Float) {
                if (lastDuration > 0L && newPosition in 0f..1f) {
                    lastPosition = (newPosition * lastDuration).toLong().coerceIn(0L, lastDuration)
                    emitSnapshot()
                }
            }

            override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                lastDuration = newLength.coerceAtLeast(0L)
                applyPendingInitialSeekIfReady()
                emitSnapshot()
            }

            override fun videoOutput(mediaPlayer: MediaPlayer, newCount: Int) {
                curW = videoWidth
                curH = videoHeight
                refreshDurationFromPlayer()
                emitSnapshot()
            }

            override fun elementaryStreamAdded(mediaPlayer: MediaPlayer, type: TrackType, id: Int) {
                emitSnapshot()
            }

            override fun elementaryStreamSelected(mediaPlayer: MediaPlayer, type: TrackType, id: Int) {
                emitSnapshot()
            }

            override fun error(mediaPlayer: MediaPlayer) {
                SwingUtilities.invokeLater {
                    if (!disposed.get()) onError("VLC playback error")
                }
            }
        }
        mediaPlayer.events().addMediaPlayerEventListener(listener)

        val controller = object : PlayerEngineController {
            override fun play() {
                mediaPlayer.controls().setPause(false)
                if (!mediaPlayer.status().isPlaying) {
                    mediaPlayer.controls().play()
                }
                isPlayingState = true
                emitSnapshot()
            }

            override fun pause() {
                mediaPlayer.controls().setPause(true)
                isPlayingState = false
                emitSnapshot()
            }

            override fun seekTo(positionMs: Long) {
                refreshDurationFromPlayer()
                val maxPos = lastDuration.takeIf { it > 0L } ?: Long.MAX_VALUE
                val target = positionMs.coerceIn(0L, maxPos)
                mediaPlayer.controls().setTime(target)
                lastPosition = target
                emitSnapshot()
            }

            override fun seekBy(offsetMs: Long) {
                refreshDurationFromPlayer()
                val current = mediaPlayer.status().time().takeIf { it >= 0L } ?: lastPosition
                seekTo(current + offsetMs)
            }

            override fun retry() {
                mediaPlayer.controls().stop()
                mediaPlayer.controls().play()
            }
            override fun setPlaybackSpeed(speed: Float) { mediaPlayer.controls().setRate(speed) }
            override fun setMuted(muted: Boolean) { mediaPlayer.audio().setMute(muted) }

            override fun getAudioTracks(): List<AudioTrack> {
                val selectedId = runCatching { mediaPlayer.audio().track() }.getOrDefault(-1)
                return mediaPlayer.audio().trackDescriptions()
                    .filter { it.id() >= 0 }
                    .map { td ->
                        val desc = td.description()?.takeIf { it.isNotBlank() } ?: "Audio ${td.id()}"
                        AudioTrack(
                            index = td.id(),
                            id = td.id().toString(),
                            label = desc,
                            language = parseVlcTrackLanguage(desc),
                            isSelected = td.id() == selectedId,
                        )
                    }
            }

            override fun getSubtitleTracks(): List<SubtitleTrack> {
                val selectedId = runCatching { mediaPlayer.subpictures().track() }.getOrDefault(-1)
                return mediaPlayer.subpictures().trackDescriptions()
                    .filter { it.id() >= 0 }
                    .map { td ->
                        val desc = td.description()?.takeIf { it.isNotBlank() } ?: "Subtitle ${td.id()}"
                        SubtitleTrack(
                            index = td.id(),
                            id = td.id().toString(),
                            label = desc,
                            language = parseVlcTrackLanguage(desc),
                            isSelected = td.id() == selectedId,
                        )
                    }
            }

            override fun applyAudioLanguagePreferences(languages: List<String>) = Unit

            override fun selectAudioTrack(index: Int) {
                mediaPlayer.audio().setTrack(index)
                emitSnapshot()
            }

            override fun selectSubtitleTrack(index: Int) {
                mediaPlayer.subpictures().setTrack(index)
                emitSnapshot()
            }

            override fun setSubtitleUri(url: String) {
                mediaPlayer.subpictures().setSubTitleUri(url)
            }

            override fun clearExternalSubtitle() {
                mediaPlayer.subpictures().setTrack(-1)
            }

            override fun clearExternalSubtitleAndSelect(trackIndex: Int) {
                selectSubtitleTrack(trackIndex)
            }
        }
        onControllerReady(controller)

        onDispose {
            disposed.set(true)
            latestFrameRef.set(null)
            mediaPlayer.events().removeMediaPlayerEventListener(listener)
            mediaPlayer.controls().stop()
            mediaPlayer.release()
            holder.release()
            frameBitmaps.forEach { runCatching { it.close() } }
        }
    }

    LaunchedEffect(sourceUrl, sourceAudioUrl, initialPositionRequestKey) {
        val options = buildList {
            add(":http-reconnect")
            sourceHeaders.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value?.let {
                add(":http-user-agent=$it")
            }
            sourceHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value?.let {
                add(":http-referrer=$it")
            }
            sourceAudioUrl?.takeIf { it.isNotBlank() }?.let {
                add(":input-slave=$it")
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
            mediaPlayer.media().play(sourceUrl, *options)
        } else {
            mediaPlayer.media().prepare(sourceUrl, *options)
        }
    }

    Canvas(modifier = modifier.fillMaxSize().background(Color.Black)) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val bmp = latestFrameRef.get() ?: return@Canvas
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

private val VLC_TRACK_LANG_REGEX = Regex("\\[([^\\]]+)]")

internal fun parseVlcTrackLanguage(description: String?): String? {
    if (description.isNullOrBlank()) return null
    val bracketed = VLC_TRACK_LANG_REGEX.find(description)?.groupValues?.getOrNull(1)?.trim()
    return bracketed?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
}
