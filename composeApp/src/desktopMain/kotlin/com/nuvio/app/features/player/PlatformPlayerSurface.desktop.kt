package com.nuvio.app.features.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.sun.jna.NativeLibrary
import java.io.File
import java.nio.ByteBuffer
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurfaceAdapters
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallbackAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallbackAdapter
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
    var frameBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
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
            MediaPlayerFactory("--no-video-title-show", "--quiet")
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

    DisposableEffect(mediaPlayer, holder) {
        val skiaBitmap = Bitmap()
        var currentWidth = 0
        var currentHeight = 0

        val bufferFormatCallback = object : BufferFormatCallbackAdapter() {
            override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
                currentWidth = sourceWidth.coerceAtLeast(1)
                currentHeight = sourceHeight.coerceAtLeast(1)
                skiaBitmap.allocPixels(
                    ImageInfo(currentWidth, currentHeight, ColorType.BGRA_8888, ColorAlphaType.OPAQUE),
                )
                return RV32BufferFormat(currentWidth, currentHeight)
            }
        }

        val renderCallback = object : RenderCallbackAdapter() {
            override fun onDisplay(mediaPlayer: MediaPlayer, rgbBuffer: IntArray) {
                if (currentWidth <= 0 || currentHeight <= 0) return
                val bytes = ByteArray(rgbBuffer.size * 4)
                ByteBuffer.wrap(bytes).asIntBuffer().put(rgbBuffer)
                skiaBitmap.installPixels(skiaBitmap.imageInfo, bytes, currentWidth * 4)
                frameBitmap = skiaBitmap.asComposeImageBitmap()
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
        var isBufferingState = false

        fun emitSnapshot() {
            onSnapshot(
                PlayerPlaybackSnapshot(
                    isLoading = isBufferingState,
                    isOpening = false,
                    isPlaying = isPlayingState,
                    positionMs = lastPosition,
                    durationMs = lastDuration,
                ),
            )
        }

        val listener = object : MediaPlayerEventAdapter() {
            override fun playing(mediaPlayer: MediaPlayer) {
                isPlayingState = true
                isBufferingState = false
                emitSnapshot()
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                isPlayingState = false
                isBufferingState = false
                emitSnapshot()
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                isPlayingState = false
                isBufferingState = false
                emitSnapshot()
            }

            override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                isBufferingState = newCache < 100f
                emitSnapshot()
            }

            override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                lastPosition = newTime.coerceAtLeast(0L)
                emitSnapshot()
            }

            override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                lastDuration = newLength.coerceAtLeast(0L)
                emitSnapshot()
            }

            override fun error(mediaPlayer: MediaPlayer) {
                onError("VLC playback error")
            }
        }
        mediaPlayer.events().addMediaPlayerEventListener(listener)

        val controller = object : PlayerEngineController {
            override fun play() { mediaPlayer.controls().play() }
            override fun pause() { mediaPlayer.controls().pause() }
            override fun seekTo(positionMs: Long) { mediaPlayer.controls().setTime(positionMs.coerceAtLeast(0L)) }
            override fun seekBy(offsetMs: Long) { mediaPlayer.controls().skipTime(offsetMs) }
            override fun retry() {
                mediaPlayer.controls().stop()
                mediaPlayer.controls().play()
            }
            override fun setPlaybackSpeed(speed: Float) { mediaPlayer.controls().setRate(speed) }
            override fun setMuted(muted: Boolean) { mediaPlayer.audio().setMute(muted) }

            override fun getAudioTracks(): List<AudioTrack> =
                mediaPlayer.audio().trackDescriptions().mapIndexed { idx, td ->
                    AudioTrack(index = idx, id = td.id().toString(), label = td.description() ?: "Audio ${idx + 1}", language = null)
                }

            override fun getSubtitleTracks(): List<SubtitleTrack> =
                mediaPlayer.subpictures().trackDescriptions().mapIndexed { idx, td ->
                    SubtitleTrack(index = idx, id = td.id().toString(), label = td.description() ?: "Subtitle ${idx + 1}", language = null)
                }

            override fun applyAudioLanguagePreferences(languages: List<String>) = Unit

            override fun selectAudioTrack(index: Int) {
                val tracks = mediaPlayer.audio().trackDescriptions()
                tracks.getOrNull(index)?.id()?.let { mediaPlayer.audio().setTrack(it) }
            }

            override fun selectSubtitleTrack(index: Int) {
                if (index < 0) {
                    mediaPlayer.subpictures().setTrack(-1)
                    return
                }
                val tracks = mediaPlayer.subpictures().trackDescriptions()
                tracks.getOrNull(index)?.id()?.let { mediaPlayer.subpictures().setTrack(it) }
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
            mediaPlayer.events().removeMediaPlayerEventListener(listener)
            mediaPlayer.controls().stop()
            mediaPlayer.release()
            holder.release()
            skiaBitmap.close()
        }
    }

    LaunchedEffect(sourceUrl, sourceAudioUrl, initialPositionRequestKey) {
        val options = buildList {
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

        if (playWhenReady) {
            mediaPlayer.media().play(sourceUrl, *options)
        } else {
            mediaPlayer.media().prepare(sourceUrl, *options)
        }
        if (initialPositionMs != null && initialPositionMs > 0L) {
            mediaPlayer.controls().setTime(initialPositionMs)
            initialPositionRequestKey?.let { onInitialPositionHandled(it, true) }
        } else if (initialPositionRequestKey != null) {
            onInitialPositionHandled(initialPositionRequestKey, false)
        }
    }

    val contentScale = when (resizeMode) {
        PlayerResizeMode.Fill, PlayerResizeMode.Zoom -> ContentScale.Crop
        PlayerResizeMode.Fit -> ContentScale.Fit
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        frameBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
            )
        }
    }
}
