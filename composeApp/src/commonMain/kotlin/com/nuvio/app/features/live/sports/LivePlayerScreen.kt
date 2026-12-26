package com.nuvio.app.features.live.sports

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.glass.LiquidGlassSurface
import com.nuvio.app.core.ui.glass.liquidTouch
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.OttSearchField
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.AudioTrack
import com.nuvio.app.features.player.HidePlayerSystemBars
import com.nuvio.app.features.player.LockPlayerToLandscape
import com.nuvio.app.features.player.ManagePlayerPictureInPicture
import com.nuvio.app.features.player.PlatformPlayerSurface
import com.nuvio.app.features.player.PlayerEngineController
import com.nuvio.app.features.player.PlayerMediaInfo
import com.nuvio.app.features.player.PlayerPlaybackSnapshot
import com.nuvio.app.features.player.PlayerResizeMode
import com.nuvio.app.features.player.SubtitleTrack
import com.nuvio.app.features.player.VideoQualityOption
import com.nuvio.app.features.player.rememberIsInPictureInPicture
import com.nuvio.app.features.player.rememberPlayerActionBridge
import com.nuvio.app.features.player.rememberPlayerGestureController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.time.Clock

@Composable
internal fun LivePlayerScreen(
    initialChannelId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        SportsHubRepository.initialize()
    }

    val hubState by SportsHubRepository.uiState.collectAsStateWithLifecycle()
    val networkState by NetworkStatusRepository.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()

    var activeChannelId by remember(initialChannelId) { mutableStateOf(initialChannelId) }
    val channels = remember(hubState.channels) {
        val (telugu, others) = hubState.channels.partition {
            it.language.equals(SportsLanguageFilter.TELUGU.displayName, ignoreCase = true) ||
                it.name.contains("telugu", ignoreCase = true)
        }
        telugu + others
    }
    val activeChannel = remember(channels, activeChannelId) {
        channels.firstOrNull { it.id == activeChannelId } ?: channels.firstOrNull()
    }

    var isLandscapeLocked by remember { mutableStateOf(true) }
    if (isLandscapeLocked) {
        LockPlayerToLandscape()
    }
    HidePlayerSystemBars()

    val isInPip = rememberIsInPictureInPicture()
    val actionBridge = rememberPlayerActionBridge()
    val gestureController = rememberPlayerGestureController(restoreBrightness = true)

    var controller by remember { mutableStateOf<PlayerEngineController?>(null) }
    var snapshot by remember { mutableStateOf(PlayerPlaybackSnapshot()) }
    var mediaInfo by remember { mutableStateOf(PlayerMediaInfo()) }
    var audioTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<SubtitleTrack>>(emptyList()) }
    var videoQualities by remember { mutableStateOf<List<VideoQualityOption>>(emptyList()) }
    var isAutoQuality by remember { mutableStateOf(true) }

    var playWhenReady by remember { mutableStateOf(true) }
    var resizeMode by remember { mutableStateOf(PlayerResizeMode.Fit) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showSettingsPanel by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var rawPlayerError by remember { mutableStateOf<String?>(null) }
    var autoRetryCount by remember(activeChannelId) { mutableIntStateOf(0) }
    var controlsInteractionTick by remember { mutableIntStateOf(0) }
    var swipeBannerLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudKind by remember { mutableStateOf<LiveGestureHudKind?>(null) }
    var gestureHudLevel by remember { mutableFloatStateOf(0f) }
    var gestureHudTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(gestureHudTick) {
        if (gestureHudKind != null) {
            delay(1200L)
            gestureHudKind = null
        }
    }

    fun refreshTracks() {
        val activeController = controller ?: return
        audioTracks = runCatching { activeController.getAudioTracks() }.getOrDefault(emptyList())
        subtitleTracks = runCatching { activeController.getSubtitleTracks() }.getOrDefault(emptyList())
        videoQualities = runCatching { activeController.getVideoQualities() }.getOrDefault(emptyList())
        isAutoQuality = runCatching { activeController.isAutoVideoQuality() }.getOrDefault(true)
        coroutineScope.launch {
            mediaInfo = runCatching { activeController.getMediaInfo() }.getOrDefault(PlayerMediaInfo())
        }
    }

    fun switchToChannel(channel: SportsChannel) {
        if (channel.id == activeChannelId) return
        activeChannelId = channel.id
        rawPlayerError = null
        snapshot = PlayerPlaybackSnapshot(isLoading = true, isOpening = true)
        audioTracks = emptyList()
        subtitleTracks = emptyList()
        videoQualities = emptyList()
        playWhenReady = true
        controlsInteractionTick++
    }

    fun stepChannel(delta: Int) {
        if (channels.size <= 1 || activeChannel == null) return
        val currentIndex = channels.indexOfFirst { it.id == activeChannel.id }.coerceAtLeast(0)
        val nextIndex = (currentIndex + delta + channels.size) % channels.size
        val next = channels[nextIndex]
        swipeBannerLabel = next.name
        switchToChannel(next)
    }

    LaunchedEffect(activeChannel?.id) {
        val channel = activeChannel ?: return@LaunchedEffect
        SportsHubRepository.recordWatched(channel.id)
    }

    // Clear stale error when channel credentials/URL refresh in the background
    var playbackEngine by remember(activeChannel?.id) { mutableStateOf(AndroidPlaybackEngine.ExoPlayer) }
    var autoRefreshedForError by remember(activeChannel?.id) { mutableStateOf(false) }
    var triedLibmpvFallback by remember(activeChannel?.id) { mutableStateOf(false) }

    LaunchedEffect(
        activeChannel?.id,
        activeChannel?.streamUrl,
        activeChannel?.authConfig?.clearKeyPairs,
        activeChannel?.authConfig?.cookie,
        playbackEngine,
    ) {
        rawPlayerError = null
    }

    // Clear swipe preview pill after brief display
    LaunchedEffect(swipeBannerLabel) {
        if (swipeBannerLabel != null) {
            delay(1400L)
            swipeBannerLabel = null
        }
    }

    // Auto-hide controls while playing when no overlay sheet is open
    LaunchedEffect(controlsVisible, snapshot.isPlaying, showSettingsPanel, showChannelDrawer, controlsInteractionTick, rawPlayerError) {
        if (controlsVisible && snapshot.isPlaying && !showSettingsPanel && !showChannelDrawer && rawPlayerError == null) {
            delay(4200L)
            controlsVisible = false
        }
    }

    // Refresh tracks once stream opens
    LaunchedEffect(snapshot.isOpening, snapshot.isPlaying, controller) {
        if (!snapshot.isOpening && controller != null) {
            refreshTracks()
        }
    }

    // Bounded single auto-retry for non-auth transient errors
    LaunchedEffect(rawPlayerError, activeChannelId) {
        val error = rawPlayerError ?: return@LaunchedEffect
        if (!isAuthorizationOrDrmError(error) && autoRetryCount < 1) {
            delay(1500L)
            autoRetryCount += 1
            rawPlayerError = null
            controller?.retry()
        }
    }

    PlatformBackHandler(enabled = showSettingsPanel || showChannelDrawer) {
        showSettingsPanel = false
        showChannelDrawer = false
    }

    val videoIntSize = remember(snapshot.videoWidth, snapshot.videoHeight) {
        if (snapshot.videoWidth > 0 && snapshot.videoHeight > 0) {
            IntSize(snapshot.videoWidth, snapshot.videoHeight)
        } else {
            IntSize.Zero
        }
    }
    ManagePlayerPictureInPicture(
        isPlaying = snapshot.isPlaying,
        videoSize = videoIntSize,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (activeChannel == null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Channel unavailable",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Return to Sports Hub and refresh the channel feed.",
                    color = NavPlayOttColors.TextSecondary,
                    fontSize = 13.sp,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavPlayOttColors.BrandBlue)
                        .clickable(onClick = onBack)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text("Back to Sports Hub", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            return@Box
        }

        val requestHeaders = remember(activeChannel.id, activeChannel.authConfig) {
            buildAuthorizedRequestHeaders(activeChannel)
        }

        PlatformPlayerSurface(
            sourceUrl = activeChannel.streamUrl,
            sourceHeaders = requestHeaders,
            clearKeys = activeChannel.authConfig.clearKeyPairs,
            streamType = activeChannel.streamTypeHint,
            modifier = Modifier.fillMaxSize(),
            playWhenReady = playWhenReady,
            resizeMode = resizeMode,
            playbackEngine = playbackEngine,
            useNativeController = false,
            onControllerReady = { readyController ->
                controller = readyController
                refreshTracks()
            },
            onSnapshot = { nextSnapshot ->
                snapshot = nextSnapshot
            },
            onError = { message ->
                val err = message.orEmpty()
                if (isAuthorizationOrDrmError(err) && !autoRefreshedForError) {
                    autoRefreshedForError = true
                    coroutineScope.launch {
                        val refreshed = SportsHubRepository.refreshAndAwait()
                        if (refreshed.isFailure && !triedLibmpvFallback) {
                            triedLibmpvFallback = true
                            playbackEngine = AndroidPlaybackEngine.Libmpv
                        } else if (refreshed.isSuccess) {
                            rawPlayerError = null
                            val nextChannel = SportsHubRepository.uiState.value.channels
                                .firstOrNull { c -> c.id == activeChannel.id } ?: activeChannel
                            if (nextChannel.authConfig.cookie == activeChannel.authConfig.cookie && !triedLibmpvFallback) {
                                triedLibmpvFallback = true
                                playbackEngine = AndroidPlaybackEngine.Libmpv
                            }
                        }
                    }
                } else if (isAuthorizationOrDrmError(err) && !triedLibmpvFallback) {
                    triedLibmpvFallback = true
                    playbackEngine = AndroidPlaybackEngine.Libmpv
                } else {
                    rawPlayerError = message
                }
            },
        )

        // Gesture layer: tap to toggle controls, vertical swipe on left/right for Brightness & Volume
        var activeIsBrightness by remember { mutableStateOf(true) }
        var gestureLevel by remember { mutableFloatStateOf(0.5f) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(channels.size, activeChannel.id) {
                    detectTapGestures(
                        onTap = {
                            if (showSettingsPanel || showChannelDrawer) {
                                showSettingsPanel = false
                                showChannelDrawer = false
                            } else {
                                controlsVisible = !controlsVisible
                                controlsInteractionTick++
                            }
                        },
                    )
                }
                .pointerInput(gestureController, activeChannel.id) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            activeIsBrightness = startOffset.x < size.width / 2f
                            gestureLevel = if (activeIsBrightness) {
                                gestureController?.currentBrightness()?.coerceIn(0f, 1f) ?: 0.5f
                            } else {
                                gestureController?.currentVolume()?.fraction?.coerceIn(0f, 1f) ?: 0.5f
                            }
                            gestureHudKind = if (activeIsBrightness) {
                                LiveGestureHudKind.BRIGHTNESS
                            } else {
                                LiveGestureHudKind.VOLUME
                            }
                            gestureHudLevel = gestureLevel
                            gestureHudTick++
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val sensitivity = (size.height * 0.65f).coerceAtLeast(180f)
                            gestureLevel = (gestureLevel - dragAmount / sensitivity).coerceIn(0f, 1f)
                            val applied = if (activeIsBrightness) {
                                gestureController?.setBrightness(gestureLevel) ?: gestureLevel
                            } else {
                                gestureController?.setVolume(gestureLevel)?.fraction ?: gestureLevel
                            }
                            gestureHudKind = if (activeIsBrightness) {
                                LiveGestureHudKind.BRIGHTNESS
                            } else {
                                LiveGestureHudKind.VOLUME
                            }
                            gestureHudLevel = applied.coerceIn(0f, 1f)
                            gestureHudTick++
                        },
                    )
                },
        )

        // Liquid Glass Brightness / Volume Gesture HUD
        AnimatedVisibility(
            visible = gestureHudKind != null && !isInPip,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(
                    if (gestureHudKind == LiveGestureHudKind.BRIGHTNESS) {
                        Alignment.CenterStart
                    } else {
                        Alignment.CenterEnd
                    },
                )
                .padding(horizontal = 24.dp),
        ) {
            gestureHudKind?.let { kind ->
                LiveGestureHudPill(
                    kind = kind,
                    level = gestureHudLevel,
                )
            }
        }

        // Buffering indicator in center
        if (snapshot.isLoading && rawPlayerError == null && !isInPip) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center,
            ) {
                NuvioLoadingIndicator(
                    color = NavPlayOttColors.BrandCyan,
                    size = 44.dp,
                )
            }
        }

        // Swipe channel switch feedback pill
        AnimatedVisibility(
            visible = swipeBannerLabel != null && !isInPip,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(250)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xD9101420))
                    .border(0.75.dp, NavPlayOttColors.BrandCyan.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Switching to ${swipeBannerLabel.orEmpty()}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Error overlay when stream fails (auth expired, DRM failure, network error)
        if (rawPlayerError != null && !isInPip) {
            val isLikelyExpired = activeChannel.authConfig.isSessionLikelyExpired(
                Clock.System.now().epochSeconds,
            )
            LivePlaybackErrorOverlay(
                channel = activeChannel,
                rawError = rawPlayerError.orEmpty(),
                isSessionExpired = isLikelyExpired,
                onRefreshCatalog = {
                    coroutineScope.launch {
                        SportsHubRepository.refreshAndAwait()
                        rawPlayerError = null
                        controller?.retry()
                    }
                },
                onRetry = {
                    rawPlayerError = null
                    controller?.retry()
                },
                onOpenChannels = {
                    showChannelDrawer = true
                },
                onBack = onBack,
            )
        }

        // Top and Bottom Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && !isInPip && rawPlayerError == null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Scrim + Top Overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xCC06080E), Color.Transparent),
                            ),
                        )
                        .safeDrawingPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            GlassPlayerIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                onClick = onBack,
                            )

                            ChannelBadgeAvatar(channel = activeChannel)

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = activeChannel.name,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    LivePulsePill()
                                }
                                val subtitleText = listOfNotNull(
                                    activeChannel.language,
                                    activeChannel.qualityBadge?.name,
                                    if (snapshot.isLoading) "Buffering" else if (snapshot.isPlaying) "Playing" else "Paused",
                                ).joinToString(" • ")
                                if (subtitleText.isNotBlank()) {
                                    Text(
                                        text = subtitleText,
                                        color = NavPlayOttColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val isFav = activeChannel.id in hubState.favouriteChannelIds
                            GlassPlayerIconButton(
                                icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favourite",
                                tint = if (isFav) NavPlayOttColors.LiveRed else Color.White,
                                onClick = {
                                    SportsHubRepository.toggleFavourite(activeChannel.id)
                                    controlsInteractionTick++
                                },
                            )
                            GlassPlayerIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                onClick = {
                                    refreshTracks()
                                    showSettingsPanel = true
                                    showChannelDrawer = false
                                    controlsInteractionTick++
                                },
                            )
                        }
                    }
                }

                // Bottom Scrim + Bottom Overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xD906080E)),
                            ),
                        )
                        .safeDrawingPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Left: Play/Pause + Prev/Next Channel + Channel Name
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            GlassPlayerIconButton(
                                icon = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                                onClick = {
                                    val c = controller
                                    if (snapshot.isPlaying) {
                                        playWhenReady = false
                                        c?.pause()
                                    } else {
                                        playWhenReady = true
                                        c?.play()
                                    }
                                    controlsInteractionTick++
                                },
                            )
                            GlassPlayerIconButton(
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous Channel",
                                onClick = { stepChannel(-1) },
                            )
                            GlassPlayerIconButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = "Next Channel",
                                onClick = { stepChannel(1) },
                            )
                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                Text(
                                    text = activeChannel.name,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Swipe left for Brightness • right for Volume",
                                    color = NavPlayOttColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            }
                        }

                        // Right: Audio/Subtitles, Channels, Resize, PiP
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (audioTracks.isNotEmpty() || subtitleTracks.isNotEmpty()) {
                                GlassPlayerPillButton(
                                    icon = Icons.Rounded.Subtitles,
                                    label = "Tracks",
                                    onClick = {
                                        refreshTracks()
                                        showSettingsPanel = true
                                        controlsInteractionTick++
                                    },
                                )
                            }
                            GlassPlayerPillButton(
                                icon = Icons.AutoMirrored.Rounded.List,
                                label = "Channels",
                                onClick = {
                                    showChannelDrawer = true
                                    showSettingsPanel = false
                                    controlsInteractionTick++
                                },
                            )
                            GlassPlayerIconButton(
                                icon = Icons.Rounded.AspectRatio,
                                contentDescription = "Toggle Aspect Ratio",
                                onClick = {
                                    resizeMode = when (resizeMode) {
                                        PlayerResizeMode.Fit -> PlayerResizeMode.Fill
                                        PlayerResizeMode.Fill -> PlayerResizeMode.Zoom
                                        PlayerResizeMode.Zoom -> PlayerResizeMode.Fit
                                    }
                                    controlsInteractionTick++
                                },
                            )
                            if (actionBridge.canEnterPip) {
                                GlassPlayerIconButton(
                                    icon = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = "Picture in Picture",
                                    onClick = {
                                        actionBridge.enterPip()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Settings Panel Drawer
        AnimatedVisibility(
            visible = showSettingsPanel && !isInPip,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(180)),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            LivePlayerSettingsSheet(
                channel = activeChannel,
                snapshot = snapshot,
                mediaInfo = mediaInfo,
                audioTracks = audioTracks,
                subtitleTracks = subtitleTracks,
                videoQualities = videoQualities,
                isAutoQuality = isAutoQuality,
                resizeMode = resizeMode,
                isLandscapeLocked = isLandscapeLocked,
                networkCondition = networkState.condition,
                canEnterPip = actionBridge.canEnterPip,
                onSelectAudioTrack = { index ->
                    controller?.selectAudioTrack(index)
                    refreshTracks()
                },
                onSelectSubtitleTrack = { index ->
                    controller?.selectSubtitleTrack(index)
                    refreshTracks()
                },
                onSelectVideoQuality = { optionId ->
                    controller?.selectVideoQuality(optionId)
                    refreshTracks()
                },
                onSelectResizeMode = { resizeMode = it },
                onToggleLandscapeLock = { isLandscapeLocked = !isLandscapeLocked },
                onEnterPip = {
                    showSettingsPanel = false
                    actionBridge.enterPip()
                },
                onClose = { showSettingsPanel = false },
            )
        }

        // Quick Channel Selector Drawer
        AnimatedVisibility(
            visible = showChannelDrawer && !isInPip,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(180)),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            QuickChannelSelectorDrawer(
                channels = channels,
                activeChannelId = activeChannel.id,
                favouriteIds = hubState.favouriteChannelIds,
                onSelectChannel = { selected ->
                    showChannelDrawer = false
                    switchToChannel(selected)
                },
                onToggleFavourite = SportsHubRepository::toggleFavourite,
                onClose = { showChannelDrawer = false },
            )
        }
    }
}

@Composable
private fun QuickChannelSelectorDrawer(
    channels: List<SportsChannel>,
    activeChannelId: String,
    favouriteIds: Set<String>,
    onSelectChannel: (SportsChannel) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onClose: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var favouritesOnly by remember { mutableStateOf(false) }

    val filtered = remember(channels, search, favouritesOnly, favouriteIds) {
        val q = search.trim().lowercase()
        channels.filter { ch ->
            val matchesFav = !favouritesOnly || ch.id in favouriteIds
            val matchesQuery = q.isBlank() || ch.name.lowercase().contains(q)
            matchesFav && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .width(340.dp)
            .fillMaxHeight()
            .background(Color(0xEB0B0D14))
            .border(0.75.dp, NavPlayOttColors.BorderStrong, RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Channels (${filtered.size})",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (favouritesOnly) NavPlayOttColors.LiveRed.copy(alpha = 0.25f)
                            else Color.White.copy(alpha = 0.08f),
                        )
                        .clickable { favouritesOnly = !favouritesOnly }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (favouritesOnly) "Favourites" else "All",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        OttSearchField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Search channels...",
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            items(filtered, key = { it.id }) { channel ->
                val isCurrent = channel.id == activeChannelId
                val isFav = channel.id in favouriteIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isCurrent) NavPlayOttColors.BrandBlue.copy(alpha = 0.24f)
                            else Color.White.copy(alpha = 0.06f),
                        )
                        .border(
                            width = if (isCurrent) 1.dp else 0.5.dp,
                            color = if (isCurrent) NavPlayOttColors.BrandCyan else NavPlayOttColors.BorderSubtle,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { onSelectChannel(channel) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChannelBadgeAvatar(channel = channel, size = 34)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOfNotNull(channel.language, channel.qualityBadge?.name).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                color = NavPlayOttColors.TextMuted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (isFav) NavPlayOttColors.LiveRed else NavPlayOttColors.TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onToggleFavourite(channel.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LivePlaybackErrorOverlay(
    channel: SportsChannel,
    rawError: String,
    isSessionExpired: Boolean,
    onRefreshCatalog: () -> Unit,
    onRetry: () -> Unit,
    onOpenChannels: () -> Unit,
    onBack: () -> Unit,
) {
    val isAuthOrDrm = isSessionExpired || isAuthorizationOrDrmError(rawError)
    val headline = when {
        isSessionExpired -> "Channel Session Expired"
        isAuthOrDrm -> "Authorization or DRM Unavailable"
        else -> "Playback Interrupted"
    }
    val detail = when {
        isSessionExpired -> "The stream authorization window for ${channel.name} has expired. Refresh the Sports Hub feed to fetch updated access."
        isAuthOrDrm -> "Unable to authorize or decrypt ${channel.name} ($rawError)."
        else -> rawError
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9070910))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF131724))
                .border(0.9.dp, NavPlayOttColors.BorderStrong, RoundedCornerShape(20.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = NavPlayOttColors.Warning,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = headline,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = detail,
                color = NavPlayOttColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavPlayOttColors.BrandBlue)
                        .clickable(onClick = if (isAuthOrDrm) onRefreshCatalog else onRetry)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isAuthOrDrm) "Refresh Feed" else "Retry",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onOpenChannels)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Channels",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Exit",
                        color = NavPlayOttColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

private enum class LiveGestureHudKind {
    BRIGHTNESS,
    VOLUME,
}

@Composable
private fun LiveGestureHudPill(
    kind: LiveGestureHudKind,
    level: Float,
) {
    val clamped = level.coerceIn(0f, 1f)
    val percent = (clamped * 100f).roundToInt()
    val icon = when (kind) {
        LiveGestureHudKind.BRIGHTNESS -> Icons.Rounded.BrightnessHigh
        LiveGestureHudKind.VOLUME -> if (clamped <= 0.01f) {
            Icons.AutoMirrored.Rounded.VolumeOff
        } else {
            Icons.AutoMirrored.Rounded.VolumeUp
        }
    }
    val accent = when (kind) {
        LiveGestureHudKind.BRIGHTNESS -> Color(0xFFFBBF24)
        LiveGestureHudKind.VOLUME -> NavPlayOttColors.BrandCyan
    }

    LiquidGlassSurface(
        modifier = Modifier.width(56.dp),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = kind.name,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(110.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((110f * clamped).dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Text(
                text = "$percent%",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun GlassPlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier
            .size(40.dp)
            .liquidTouch(onClick = onClick),
        shape = CircleShape,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun GlassPlayerPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier
            .height(38.dp)
            .liquidTouch(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
internal fun LivePulsePill(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "livePulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "liveDotAlpha",
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(NavPlayOttColors.LiveRed.copy(alpha = 0.22f))
            .border(0.7.dp, NavPlayOttColors.LiveRed.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(NavPlayOttColors.LiveRed),
        )
        Text(
            text = "LIVE",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
internal fun ChannelBadgeAvatar(
    channel: SportsChannel,
    size: Int = 40,
) {
    val badgeGradient = remember(channel.networkGroup) {
        when (channel.networkGroup) {
            SportsNetworkGroup.SONY_SPORTS -> Brush.linearGradient(
                listOf(Color(0xFF2B7FFF), Color(0xFF4F46E5)),
            )
            SportsNetworkGroup.STAR_SPORTS -> Brush.linearGradient(
                listOf(Color(0xFF0EA5E9), Color(0xFF2563EB)),
            )
            SportsNetworkGroup.OTHER -> Brush.linearGradient(
                listOf(Color(0xFF6B5BFF), Color(0xFF38BDF8)),
            )
        }
    }
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(badgeGradient)
            .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (!channel.logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = channel.logoUrl,
                contentDescription = channel.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = channel.initials,
                color = Color.White,
                fontSize = (size * 0.34f).sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

private fun buildAuthorizedRequestHeaders(channel: SportsChannel): Map<String, String> {
    val headers = LinkedHashMap<String, String>()
    channel.authConfig.extraHeaders.forEach { (key, value) ->
        if (key.isNotBlank() && value.isNotBlank()) {
            headers[key] = value
        }
    }
    channel.authConfig.cookie?.takeIf { it.isNotBlank() }?.let { cookie ->
        headers["Cookie"] = cookie
    }
    channel.authConfig.referer?.takeIf { it.isNotBlank() }?.let { referer ->
        headers["Referer"] = referer
    }
    channel.authConfig.origin?.takeIf { it.isNotBlank() }?.let { origin ->
        headers["Origin"] = origin
    }
    val userAgent = channel.authConfig.customHeaderToken?.takeIf { it.isNotBlank() }
        ?: headers["User-Agent"]?.takeIf { it.isNotBlank() }
        ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    headers["User-Agent"] = userAgent
    return headers
}

private fun isAuthorizationOrDrmError(error: String): Boolean {
    val lower = error.lowercase()
    return lower.contains("401") ||
        lower.contains("403") ||
        lower.contains("drm") ||
        lower.contains("clearkey") ||
        lower.contains("license") ||
        lower.contains("unauthorized") ||
        lower.contains("forbidden") ||
        lower.contains("expired")
}
