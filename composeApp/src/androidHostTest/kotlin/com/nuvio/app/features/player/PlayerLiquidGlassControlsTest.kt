package com.nuvio.app.features.player

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w800dp-h380dp-land")
class PlayerLiquidGlassControlsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun landscapePlayerControls_renderAllSectionsAndInvokeHandlers() {
        var closed = false
        var toggledPlayPause = false
        var soughtBack = false
        var soughtForward = false
        var subtitlesOpened = false
        var audioOpened = false
        var infoOpened = false
        var sourcesOpened = false
        var episodesOpened = false
        var selectedSpeed = 1f
        var volumeSet: Float? = null
        val selectedResizeMode = androidx.compose.runtime.mutableStateOf(PlayerResizeMode.Fit)
        val selectedZoomScale = androidx.compose.runtime.mutableStateOf(1.0f)

        val fakeGestureController = object : PlayerGestureController {
            private var level = 0.6f
            override fun currentBrightness(): Float? = 0.5f
            override fun setBrightness(level: Float): Float? = level
            override fun currentVolume(): PlayerAudioLevel = PlayerAudioLevel(level, isMuted = level <= 0.01f)
            override fun setVolume(level: Float): PlayerAudioLevel {
                this.level = level.coerceIn(0f, 1f)
                volumeSet = this.level
                return PlayerAudioLevel(this.level, isMuted = this.level <= 0.01f)
            }
        }

        val snapshot = PlayerPlaybackSnapshot(
            isLoading = false,
            isPlaying = true,
            positionMs = 65_000L,
            durationMs = 600_000L,
            bufferedPositionMs = 150_000L,
            playbackSpeed = 1f,
        )

        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(800.dp, 380.dp)) {
                    PlayerControlsShell(
                        title = "The Studio",
                        streamTitle = "1080p WEB-DL",
                        providerName = "NavPlay",
                        seasonNumber = 1,
                        episodeNumber = 1,
                        episodeTitle = "The Promotion",
                        playbackSnapshot = snapshot,
                        displayedPositionMs = 65_000L,
                        metrics = PlayerLayoutMetrics.fromWidth(800.dp),
                        resizeMode = selectedResizeMode.value,
                        isLocked = false,
                        onLockToggle = {},
                        onBack = { closed = true },
                        onTogglePlayback = { toggledPlayPause = true },
                        onSeekBack = { soughtBack = true },
                        onSeekForward = { soughtForward = true },
                        onResizeModeClick = {},
                        onResizeModeSelect = { selectedResizeMode.value = it },
                        videoZoomScale = selectedZoomScale.value,
                        onVideoZoomScaleChange = { selectedZoomScale.value = it },
                        onSpeedClick = {},
                        onSpeedSelect = { selectedSpeed = it },
                        onSubtitleClick = { subtitlesOpened = true },
                        onAudioClick = { audioOpened = true },
                        onSourcesClick = { sourcesOpened = true },
                        onEpisodesClick = { episodesOpened = true },
                        onStreamInfoClick = { infoOpened = true },
                        onScrubChange = {},
                        onScrubFinished = {},
                        horizontalSafePadding = 0.dp,
                        gestureController = fakeGestureController,
                    )
                }
            }
        }

        compose.onNodeWithText("The Studio").assertIsDisplayed()
        compose.onNodeWithText("S1 E1 • The Promotion").assertIsDisplayed()
        compose.onNodeWithText("Stream info").assertIsDisplayed()
        compose.onNodeWithText("Sources").assertIsDisplayed()
        compose.onNodeWithText("Episodes").assertIsDisplayed()

        compose.onNodeWithContentDescription("Pause").performClick()
        compose.onNodeWithContentDescription("Seek backward 10 seconds").performClick()
        compose.onNodeWithContentDescription("Seek forward 10 seconds").performClick()
        compose.onNodeWithContentDescription("Subtitles").performClick()
        compose.onNodeWithContentDescription("Audio").performClick()
        compose.onNodeWithContentDescription("Volume").performClick()
        compose.onNodeWithText("Stream info").performClick()
        compose.onNodeWithText("Sources").performClick()
        compose.onNodeWithText("Episodes").performClick()

        // Open Zoom menu and verify Screen Fit + custom zoom scale selection
        compose.onNodeWithContentDescription("Zoom").performClick()
        compose.onNodeWithText("Fill").performClick()
        compose.onNodeWithText("1.25x").performClick()
        compose.onNodeWithContentDescription("Zoom in").performClick()

        // Open Playback Settings glass menu and pick 1.5x speed
        compose.onNodeWithContentDescription("Playback speed").performClick()
        compose.onNodeWithText("1.5x").performClick()

        compose.onNodeWithContentDescription("Close player").performClick()

        assertTrue(toggledPlayPause)
        assertTrue(soughtBack)
        assertTrue(soughtForward)
        assertTrue(subtitlesOpened)
        assertTrue(audioOpened)
        assertTrue(infoOpened)
        assertTrue(sourcesOpened)
        assertTrue(episodesOpened)
        assertTrue(closed)
        assertEquals(PlayerResizeMode.Fill, selectedResizeMode.value)
        assertEquals(1.30f, selectedZoomScale.value, 0.02f)
        assertEquals(1.5f, selectedSpeed, 0.01f)
        assertEquals(0f, volumeSet)
    }

    @Test
    fun portraitCompactPlayerControls_renderWithoutClippingOrCrash() {
        val pausedState = mutableStateOf(true)
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(380.dp, 760.dp)) {
                    PlayerControlsShell(
                        title = "The Studio",
                        streamTitle = "4K HDR",
                        providerName = "NavPlay",
                        seasonNumber = null,
                        episodeNumber = null,
                        episodeTitle = null,
                        playbackSnapshot = PlayerPlaybackSnapshot(
                            isLoading = false,
                            isPlaying = !pausedState.value,
                            positionMs = 12_000L,
                            durationMs = 180_000L,
                        ),
                        displayedPositionMs = 12_000L,
                        metrics = PlayerLayoutMetrics.fromWidth(380.dp),
                        resizeMode = PlayerResizeMode.Fit,
                        isLocked = false,
                        releaseInfo = "2026 • Comedy",
                        onLockToggle = {},
                        onBack = {},
                        onTogglePlayback = { pausedState.value = !pausedState.value },
                        onSeekBack = {},
                        onSeekForward = {},
                        onResizeModeClick = {},
                        onResizeModeSelect = {},
                        videoZoomScale = 1.0f,
                        onVideoZoomScaleChange = {},
                        onSpeedClick = {},
                        onSubtitleClick = {},
                        onAudioClick = {},
                        onStreamInfoClick = {},
                        onScrubChange = {},
                        onScrubFinished = {},
                        horizontalSafePadding = 0.dp,
                    )
                }
            }
        }

        compose.onNodeWithText("The Studio").assertIsDisplayed()
        compose.onNodeWithText("2026 • Comedy").assertIsDisplayed()
        compose.onNodeWithContentDescription("Play").performClick()
        assertEquals(false, pausedState.value)
    }

    @Test
    fun qualityMenu_whenSupported_listsAutoAndResolutionsAndUpdatesSelection() {
        val isAuto = mutableStateOf(true)
        val selectedId = mutableStateOf<String?>(null)
        val qualities = listOf(
            VideoQualityOption(id = "0:0", label = "2160p", width = 3840, height = 2160, bitrate = 16_000_000),
            VideoQualityOption(id = "0:1", label = "1080p", width = 1920, height = 1080, bitrate = 6_000_000),
            VideoQualityOption(id = "0:2", label = "720p", width = 1280, height = 720, bitrate = 2_500_000),
        )

        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(800.dp, 380.dp)) {
                    PlayerControlsShell(
                        title = "Orbital Horizon",
                        streamTitle = "HLS Multi",
                        providerName = "NavPlay",
                        seasonNumber = null,
                        episodeNumber = null,
                        episodeTitle = null,
                        playbackSnapshot = PlayerPlaybackSnapshot(
                            isLoading = false,
                            isPlaying = true,
                            positionMs = 15_000L,
                            durationMs = 300_000L,
                            videoWidth = 1920,
                            videoHeight = 1080,
                        ),
                        displayedPositionMs = 15_000L,
                        metrics = PlayerLayoutMetrics.fromWidth(800.dp),
                        resizeMode = PlayerResizeMode.Fit,
                        isLocked = false,
                        onLockToggle = {},
                        onBack = {},
                        onTogglePlayback = {},
                        onSeekBack = {},
                        onSeekForward = {},
                        onResizeModeClick = {},
                        onSpeedClick = {},
                        onSubtitleClick = {},
                        onAudioClick = {},
                        videoQualities = qualities,
                        isAutoVideoQuality = isAuto.value,
                        selectedVideoQualityId = selectedId.value,
                        onVideoQualitySelect = { id ->
                            isAuto.value = id == null
                            selectedId.value = id
                        },
                        onScrubChange = {},
                        onScrubFinished = {},
                        horizontalSafePadding = 0.dp,
                    )
                }
            }
        }

        compose.onNodeWithText("Auto").assertIsDisplayed().performClick()
        compose.onNodeWithText("2160p").assertIsDisplayed()
        compose.onNodeWithText("1080p").assertIsDisplayed().performClick()

        assertEquals(false, isAuto.value)
        assertEquals("0:1", selectedId.value)
        compose.onNodeWithText("1080p").assertIsDisplayed()
    }

    @Test
    fun qualityMenu_whenUnsupported_showsDefaultFallback() {
        compose.setContent {
            NuvioTheme {
                Box(Modifier.size(800.dp, 380.dp)) {
                    PlayerControlsShell(
                        title = "Direct MKV",
                        streamTitle = "Remux",
                        providerName = "NavPlay",
                        seasonNumber = null,
                        episodeNumber = null,
                        episodeTitle = null,
                        playbackSnapshot = PlayerPlaybackSnapshot(
                            isLoading = false,
                            isPlaying = true,
                            positionMs = 10_000L,
                            durationMs = 120_000L,
                        ),
                        displayedPositionMs = 10_000L,
                        metrics = PlayerLayoutMetrics.fromWidth(800.dp),
                        resizeMode = PlayerResizeMode.Fit,
                        isLocked = false,
                        onLockToggle = {},
                        onBack = {},
                        onTogglePlayback = {},
                        onSeekBack = {},
                        onSeekForward = {},
                        onResizeModeClick = {},
                        onSpeedClick = {},
                        onSubtitleClick = {},
                        onAudioClick = {},
                        videoQualities = emptyList(),
                        onScrubChange = {},
                        onScrubFinished = {},
                        horizontalSafePadding = 0.dp,
                    )
                }
            }
        }

        compose.onNodeWithText("Default").assertIsDisplayed().performClick()
        compose.onNodeWithText("Video Quality").assertIsDisplayed()
        compose.onNodeWithText("Quality switching isn’t supported by this stream; playing default quality.").assertIsDisplayed()
    }
}
