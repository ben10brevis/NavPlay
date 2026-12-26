package com.nuvio.app.features.player
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Replay10
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayButtonSize
import com.nuvio.app.core.ui.appearance.NavPlayPlayerLayout
import com.nuvio.app.core.ui.glass.GlassLoadingIndicator
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.nuvio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import com.nuvio.app.core.ui.AppIconResource
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.themePalette
import com.nuvio.app.core.ui.accentBrush
import com.nuvio.app.core.ui.appIconPainter
import com.nuvio.app.core.ui.gradientMask
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.core.ui.glass.colorOsFluidDragMotion
import com.nuvio.app.features.streams.StreamBadge
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import com.nuvio.app.core.i18n.localizedEpisodeTitle

@Composable
internal fun PlayerControlsShell(
    title: String,
    streamTitle: String,
    providerName: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    episodeTitle: String?,
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    metrics: PlayerLayoutMetrics,
    resizeMode: PlayerResizeMode,
    isLocked: Boolean,
    useLegacyLayout: Boolean = false,
    showRemainingTime: Boolean = false,
    onRuntimeClick: () -> Unit = {},
    releaseInfo: String? = null,
    badges: List<StreamBadge> = emptyList(),
    hideDetails: Boolean = false,
    onNextEpisodeClick: (() -> Unit)? = null,
    onInteraction: () -> Unit = {},
    showPlaybackControls: Boolean = true,
    onLockToggle: () -> Unit,
    sleepTimerRemainingMinutes: Int? = null,
    onCycleSleepTimer: (() -> Unit)? = null,
    audioOnlyMode: Boolean = false,
    onToggleAudioOnlyMode: (() -> Unit)? = null,
    onBack: () -> Unit,
    onPartyClick: (() -> Unit)? = null,
    partyActive: Boolean = false,
    onTogglePlayback: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onResizeModeClick: () -> Unit,
    onResizeModeSelect: ((PlayerResizeMode) -> Unit)? = null,
    videoZoomScale: Float = 1.0f,
    onVideoZoomScaleChange: ((Float) -> Unit)? = null,
    onSpeedClick: () -> Unit,
    onSpeedSelect: ((Float) -> Unit)? = null,
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    videoQualities: List<VideoQualityOption> = emptyList(),
    isAutoVideoQuality: Boolean = true,
    selectedVideoQualityId: String? = null,
    onVideoQualitySelect: ((String?) -> Unit)? = null,
    onVideoSettingsClick: (() -> Unit)? = null,
    onSourcesClick: (() -> Unit)? = null,
    onEpisodesClick: (() -> Unit)? = null,
    chapters: List<PlayerChapter> = emptyList(),
    onChaptersClick: (() -> Unit)? = null,
    onOpenInExternalPlayer: (() -> Unit)? = null,
    onSubmitIntroClick: (() -> Unit)? = null,
    onSwitchEngineClick: (() -> Unit)? = null,
    onStreamInfoClick: () -> Unit = {},
    parentalWarnings: List<ParentalWarning> = emptyList(),
    showParentalGuide: Boolean = false,
    onParentalGuideAnimationComplete: () -> Unit = {},
    onScrubChange: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    horizontalSafePadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    foldLayout: Boolean = false,
    gestureController: PlayerGestureController? = null,
    onWake: () -> Unit = {},
) {
    if (foldLayout) {
        FoldControls(
            title = title,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            playbackSnapshot = playbackSnapshot,
            displayedPositionMs = displayedPositionMs,
            badges = badges,
            resizeMode = resizeMode,
            showRemainingTime = showRemainingTime,
            onRuntimeClick = onRuntimeClick,
            onInteraction = onInteraction,
            onBack = onBack,
            onLockToggle = onLockToggle,
            onPartyClick = onPartyClick,
            partyActive = partyActive,
            onNextEpisodeClick = onNextEpisodeClick,
            onTogglePlayback = onTogglePlayback,
            onSeekBack = onSeekBack,
            onSeekForward = onSeekForward,
            onScrubChange = onScrubChange,
            onScrubFinished = onScrubFinished,
            onSubtitleClick = onSubtitleClick,
            onAudioClick = onAudioClick,
            onSourcesClick = onSourcesClick,
            onEpisodesClick = onEpisodesClick,
            onChaptersClick = onChaptersClick,
            chapters = chapters,
            onSpeedClick = onSpeedClick,
            onResizeModeClick = onResizeModeClick,
            onVideoSettingsClick = onVideoSettingsClick,
            onOpenInExternalPlayer = onOpenInExternalPlayer,
            onStreamInfoClick = onStreamInfoClick,
            onSubmitIntroClick = onSubmitIntroClick,
            onSwitchEngineClick = onSwitchEngineClick,
            gestureController = gestureController,
            dimmed = !showPlaybackControls,
            onWake = onWake,
            horizontalSafePadding = horizontalSafePadding,
            modifier = modifier,
        )
        return
    }
    val density = LocalDensity.current
    val appearance = LocalAppearanceSettings.current
    val effectiveLegacyLayout = useLegacyLayout || appearance.playerControlLayout == NavPlayPlayerLayout.LEGACY
    val isMinimalLayout = !effectiveLegacyLayout && appearance.playerControlLayout == NavPlayPlayerLayout.COMPACT_MINIMAL
    val effectiveChapters = if (appearance.playerShowChapterMarks) chapters else emptyList()
    var timelineHeight by remember { mutableStateOf(0.dp) }
    var showPlaybackSettingsMenu by remember { mutableStateOf(false) }
    var showZoomMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    val qualityAutoLabel = stringResource(Res.string.compose_player_quality_auto)
    val qualityDefaultLabel = stringResource(Res.string.compose_player_quality_default)
    val qualityButtonLabel = resolveVideoQualityShortLabel(
        options = videoQualities,
        isAuto = isAutoVideoQuality,
        selectedId = selectedVideoQualityId,
        autoLabel = qualityAutoLabel,
        defaultLabel = qualityDefaultLabel,
    )
    val episodeLabel = remember(seasonNumber, episodeNumber, episodeTitle) {
        if (seasonNumber != null && episodeNumber != null) {
            if (episodeTitle.isNullOrBlank()) "S$seasonNumber E$episodeNumber"
            else "S$seasonNumber E$episodeNumber • $episodeTitle"
        } else {
            episodeTitle?.takeIf { it.isNotBlank() }
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactWidth = maxWidth < 540.dp
        val centerControlHeight = metrics.playIconSize + maxOf(metrics.playButtonPadding, metrics.sideButtonPadding) * 2
        val centerBottomPadding = if (effectiveLegacyLayout) metrics.centerLift else maxOf(
            metrics.centerLift,
            timelineHeight * 2 + centerControlHeight + 16.dp - maxHeight,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (effectiveLegacyLayout) 0.68f else 0.30f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (effectiveLegacyLayout) 220.dp else 230.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = if (effectiveLegacyLayout) 0.72f else 0.44f),
                        ),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalSafePadding),
        ) {
            if (effectiveLegacyLayout) {
                PlayerHeader(
                    title = title,
                    streamTitle = streamTitle,
                    providerName = providerName,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    episodeTitle = episodeTitle,
                    metrics = metrics,
                    isLocked = isLocked,
                    showActions = showPlaybackControls,
                    onSubmitIntroClick = onSubmitIntroClick,
                    parentalWarnings = parentalWarnings,
                    showParentalGuide = showParentalGuide,
                    onParentalGuideAnimationComplete = onParentalGuideAnimationComplete,
                    onLockToggle = onLockToggle,
                    onVideoSettingsClick = onVideoSettingsClick,
                    onOpenInExternalPlayer = onOpenInExternalPlayer,
                    onPartyClick = onPartyClick,
                    partyActive = partyActive,
                    onBack = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                        .padding(
                            start = metrics.horizontalPadding,
                            end = metrics.horizontalPadding,
                            top = metrics.verticalPadding / 4,
                        ),
                )
            } else {
                if (showPlaybackControls) {
                    PlayerTopToolbar(
                        title = title,
                        episodeLabel = episodeLabel,
                        onBack = onBack,
                        onResizeModeClick = onResizeModeClick,
                        onOpenInExternalPlayer = onOpenInExternalPlayer,
                        onSwitchEngineClick = onSwitchEngineClick,
                        gestureController = gestureController,
                        onInteraction = onInteraction,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                            .padding(
                                horizontal = LocalAppearanceSettings.current.playerEdgeMarginDp.dp,
                                vertical = metrics.verticalPadding / 4,
                            ),
                    )
                }
                ParentalGuideOverlay(
                    warnings = parentalWarnings,
                    isVisible = showParentalGuide,
                    onAnimationComplete = onParentalGuideAnimationComplete,
                    contentPadding = PaddingValues(horizontal = metrics.horizontalPadding, vertical = metrics.verticalPadding),
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }

            if (showPlaybackControls) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (effectiveLegacyLayout) LocalLayoutDirection.current else LayoutDirection.Ltr,
                ) {
                    if (effectiveLegacyLayout) {
                        CenterControls(
                            snapshot = playbackSnapshot,
                            metrics = metrics,
                            onSeekBack = onSeekBack,
                            onSeekForward = onSeekForward,
                            onTogglePlayback = onTogglePlayback,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(bottom = centerBottomPadding),
                        )
                    } else {
                        PlayerCenterControls(
                            snapshot = playbackSnapshot,
                            metrics = metrics,
                            onSeekBack = {
                                onInteraction()
                                onSeekBack()
                            },
                            onSeekForward = {
                                onInteraction()
                                onSeekForward()
                            },
                            onTogglePlayback = {
                                onInteraction()
                                onTogglePlayback()
                            },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(bottom = centerBottomPadding),
                        )
                    }
                }
            }

            if (showPlaybackControls && effectiveLegacyLayout) {
                ProgressControls(
                    playbackSnapshot = playbackSnapshot,
                    displayedPositionMs = displayedPositionMs,
                    metrics = metrics,
                    resizeMode = resizeMode,
                    onScrubChange = onScrubChange,
                    onScrubFinished = onScrubFinished,
                    onResizeModeClick = onResizeModeClick,
                    onSpeedClick = onSpeedClick,
                    onSubtitleClick = onSubtitleClick,
                    onAudioClick = onAudioClick,
                    onSourcesClick = onSourcesClick,
                    onEpisodesClick = onEpisodesClick,
                    chapters = effectiveChapters,
                    onChaptersClick = onChaptersClick,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = metrics.horizontalPadding)
                        .padding(bottom = metrics.sliderBottomOffset),
                )
            }
            if (showPlaybackControls && !effectiveLegacyLayout) {
                Column(
                    modifier = Modifier
                        .onSizeChanged { size -> timelineHeight = with(density) { size.height.toDp() } }
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(playerTimelineBottomInsets(metrics))
                        .padding(horizontal = LocalAppearanceSettings.current.playerEdgeMarginDp.dp),
                ) {
                    QualityGlassMenu(
                        visible = showQualityMenu,
                        qualities = videoQualities,
                        isAutoQuality = isAutoVideoQuality,
                        selectedQualityId = selectedVideoQualityId,
                        currentVideoHeight = playbackSnapshot.videoHeight,
                        onSelectQuality = { optionId -> onVideoQualitySelect?.invoke(optionId) },
                        onDismiss = { showQualityMenu = false },
                        onInteraction = onInteraction,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(bottom = 8.dp),
                    )
                    ZoomGlassMenu(
                        visible = showZoomMenu,
                        resizeMode = resizeMode,
                        videoZoomScale = videoZoomScale,
                        onResizeModeSelect = onResizeModeSelect,
                        onResizeModeClick = onResizeModeClick,
                        onVideoZoomScaleChange = onVideoZoomScaleChange,
                        onDismiss = { showZoomMenu = false },
                        onInteraction = onInteraction,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(bottom = 8.dp),
                    )
                    PlaybackSettingsGlassMenu(
                        visible = showPlaybackSettingsMenu,
                        playbackSnapshot = playbackSnapshot,
                        resizeMode = resizeMode,
                        isLocked = isLocked,
                        partyActive = partyActive,
                        onSpeedClick = onSpeedClick,
                        onSpeedSelect = onSpeedSelect,
                        onResizeModeClick = onResizeModeClick,
                        onSourcesClick = onSourcesClick,
                        onSwitchEngineClick = onSwitchEngineClick,
                        onPartyClick = onPartyClick,
                        onLockToggle = onLockToggle,
                        onVideoSettingsClick = onVideoSettingsClick,
                        sleepTimerRemainingMinutes = sleepTimerRemainingMinutes,
                        onCycleSleepTimer = onCycleSleepTimer,
                        audioOnlyMode = audioOnlyMode,
                        onToggleAudioOnlyMode = onToggleAudioOnlyMode,
                        onDismiss = { showPlaybackSettingsMenu = false },
                        onInteraction = onInteraction,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(bottom = 8.dp),
                    )

                    if (isCompactWidth) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!hideDetails && appearance.playerShowOverlayMetadata && !isMinimalLayout) {
                                PlayerMediaInformation(
                                    title = title,
                                    seasonNumber = seasonNumber,
                                    episodeNumber = episodeNumber,
                                    episodeTitle = episodeTitle,
                                    releaseInfo = releaseInfo,
                                    metrics = metrics,
                                    badges = badges,
                                )
                            }
                            PlayerBottomToolbar(
                                onSubtitleClick = {
                                    showPlaybackSettingsMenu = false
                                    showZoomMenu = false
                                    showQualityMenu = false
                                    onSubtitleClick()
                                },
                                onAudioClick = {
                                    showPlaybackSettingsMenu = false
                                    showZoomMenu = false
                                    showQualityMenu = false
                                    onAudioClick()
                                },
                                onZoomClick = {
                                    showPlaybackSettingsMenu = false
                                    showQualityMenu = false
                                    showZoomMenu = !showZoomMenu
                                },
                                zoomExpanded = showZoomMenu,
                                videoZoomScale = videoZoomScale,
                                resizeMode = resizeMode,
                                onSettingsClick = {
                                    showZoomMenu = false
                                    showQualityMenu = false
                                    showPlaybackSettingsMenu = !showPlaybackSettingsMenu
                                },
                                settingsExpanded = showPlaybackSettingsMenu,
                                qualityLabel = qualityButtonLabel,
                                qualityExpanded = showQualityMenu,
                                qualitySupported = videoQualities.size >= 2,
                                onQualityClick = {
                                    showZoomMenu = false
                                    showPlaybackSettingsMenu = false
                                    showQualityMenu = !showQualityMenu
                                },
                                onPartyClick = onPartyClick?.let { partyClick ->
                                    {
                                        showPlaybackSettingsMenu = false
                                        showZoomMenu = false
                                        showQualityMenu = false
                                        partyClick()
                                    }
                                },
                                partyActive = partyActive,
                                onInteraction = onInteraction,
                                modifier = Modifier.align(Alignment.End),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (!hideDetails && appearance.playerShowOverlayMetadata && !isMinimalLayout) {
                                    PlayerMediaInformation(
                                        title = title,
                                        seasonNumber = seasonNumber,
                                        episodeNumber = episodeNumber,
                                        episodeTitle = episodeTitle,
                                        releaseInfo = releaseInfo,
                                        metrics = metrics,
                                        badges = badges,
                                    )
                                }
                            }
                            PlayerBottomToolbar(
                                onSubtitleClick = {
                                    showPlaybackSettingsMenu = false
                                    showZoomMenu = false
                                    showQualityMenu = false
                                    onSubtitleClick()
                                },
                                onAudioClick = {
                                    showPlaybackSettingsMenu = false
                                    showZoomMenu = false
                                    showQualityMenu = false
                                    onAudioClick()
                                },
                                onZoomClick = {
                                    showPlaybackSettingsMenu = false
                                    showQualityMenu = false
                                    showZoomMenu = !showZoomMenu
                                },
                                zoomExpanded = showZoomMenu,
                                videoZoomScale = videoZoomScale,
                                resizeMode = resizeMode,
                                onSettingsClick = {
                                    showZoomMenu = false
                                    showQualityMenu = false
                                    showPlaybackSettingsMenu = !showPlaybackSettingsMenu
                                },
                                settingsExpanded = showPlaybackSettingsMenu,
                                qualityLabel = qualityButtonLabel,
                                qualityExpanded = showQualityMenu,
                                qualitySupported = videoQualities.size >= 2,
                                onQualityClick = {
                                    showZoomMenu = false
                                    showPlaybackSettingsMenu = false
                                    showQualityMenu = !showQualityMenu
                                },
                                onPartyClick = onPartyClick?.let { partyClick ->
                                    {
                                        showPlaybackSettingsMenu = false
                                        showZoomMenu = false
                                        showQualityMenu = false
                                        partyClick()
                                    }
                                },
                                partyActive = partyActive,
                                onInteraction = onInteraction,
                                modifier = Modifier.padding(start = 12.dp, bottom = 2.dp),
                            )
                        }
                    }

                    PlayerChapterTitle(chapters = effectiveChapters, positionMs = displayedPositionMs)
                    PlayerTimeline(
                        snapshot = playbackSnapshot,
                        displayedPositionMs = displayedPositionMs,
                        onScrubChange = onScrubChange,
                        onScrubFinished = {
                            onInteraction()
                            onScrubFinished(it)
                        },
                        chapters = effectiveChapters,
                    )
                    PlayerBottomActionCapsules(
                        playbackSnapshot = playbackSnapshot,
                        displayedPositionMs = displayedPositionMs,
                        showRemainingTime = showRemainingTime,
                        onRuntimeClick = onRuntimeClick,
                        metrics = metrics,
                        onStreamInfoClick = onStreamInfoClick,
                        onSourcesClick = onSourcesClick,
                        onEpisodesClick = onEpisodesClick,
                        onChaptersClick = onChaptersClick,
                        onNextEpisodeClick = onNextEpisodeClick,
                        onSubmitIntroClick = onSubmitIntroClick,
                        onPartyClick = onPartyClick?.let { partyClick ->
                            {
                                showPlaybackSettingsMenu = false
                                showZoomMenu = false
                                partyClick()
                            }
                        },
                        partyActive = partyActive,
                        onInteraction = onInteraction,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerHeader(
    title: String,
    streamTitle: String,
    providerName: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    episodeTitle: String?,
    metrics: PlayerLayoutMetrics,
    isLocked: Boolean,
    showActions: Boolean,
    onSubmitIntroClick: (() -> Unit)?,
    parentalWarnings: List<ParentalWarning>,
    showParentalGuide: Boolean,
    onParentalGuideAnimationComplete: () -> Unit,
    onLockToggle: () -> Unit,
    sleepTimerRemainingMinutes: Int? = null,
    onCycleSleepTimer: (() -> Unit)? = null,
    onVideoSettingsClick: (() -> Unit)?,
    onOpenInExternalPlayer: (() -> Unit)?,
    onPartyClick: (() -> Unit)?,
    partyActive: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typeScale = MaterialTheme.nuvioTypeScale
    val metadataAlpha by animateFloatAsState(
        targetValue = if (!showParentalGuide && showActions) 1f else 0f,
        animationSpec = tween(durationMillis = if (!showParentalGuide && showActions) 260 else 160),
        label = "playerHeaderMetadataAlpha",
    )
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier.weight(1f),
            ) {
                Column(
                    modifier = Modifier.graphicsLayer { alpha = metadataAlpha },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = typeScale.titleLg.copy(
                            fontSize = metrics.titleSize,
                            lineHeight = metrics.titleSize * 1.16f,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (seasonNumber != null && episodeNumber != null && !episodeTitle.isNullOrBlank()) {
                        val displayEpisodeTitle = localizedEpisodeTitle(episodeTitle, episodeNumber) ?: episodeTitle
                        Text(
                            text = stringResource(
                                Res.string.compose_player_episode_title_format,
                                seasonNumber,
                                episodeNumber,
                                displayEpisodeTitle,
                            ),
                            style = typeScale.bodyMd.copy(
                                fontSize = metrics.episodeInfoSize,
                                lineHeight = metrics.episodeInfoSize * 1.3f,
                            ),
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = streamTitle,
                            style = typeScale.labelSm.copy(
                                fontSize = metrics.metadataSize,
                                lineHeight = metrics.metadataSize * 1.25f,
                            ),
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = providerName,
                            style = typeScale.labelSm.copy(
                                fontSize = metrics.metadataSize,
                                lineHeight = metrics.metadataSize * 1.25f,
                                fontStyle = FontStyle.Italic,
                            ),
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ParentalGuideOverlay(
                    warnings = parentalWarnings,
                    isVisible = showParentalGuide,
                    onAnimationComplete = onParentalGuideAnimationComplete,
                    contentPadding = PaddingValues(0.dp),
                )
            }

            if (showActions) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onSubmitIntroClick != null) {
                        PlayerHeaderIconButton(
                            icon = Icons.Rounded.Flag,
                            contentDescription = stringResource(Res.string.submit_intro_action),
                            buttonSize = metrics.headerIconSize + 16.dp,
                            iconSize = metrics.headerIconSize,
                            onClick = onSubmitIntroClick,
                        )
                    }
                    if (onOpenInExternalPlayer != null) {
                        PlayerHeaderIconButton(
                            icon = Icons.Filled.SwapHoriz,
                            contentDescription = stringResource(Res.string.streams_open_external_player),
                            buttonSize = metrics.headerIconSize + 16.dp,
                            iconSize = metrics.headerIconSize,
                            onClick = onOpenInExternalPlayer,
                        )
                    }
                    if (onPartyClick != null) {
                        PlayerHeaderIconButton(
                            icon = Icons.Rounded.Groups,
                            contentDescription = stringResource(Res.string.party_title),
                            buttonSize = metrics.headerIconSize + 16.dp,
                            iconSize = metrics.headerIconSize,
                            onClick = onPartyClick,
                            tint = if (partyActive) MaterialTheme.colorScheme.primary else Color.White,
                        )
                    }
                    if (LocalAppearanceSettings.current.playerShowLockButton) {
                        PlayerHeaderIconButton(
                            icon = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = if (isLocked) {
                                stringResource(Res.string.compose_player_unlock_controls)
                            } else {
                                stringResource(Res.string.compose_player_lock_controls)
                            },
                            buttonSize = metrics.headerIconSize + 16.dp,
                            iconSize = metrics.headerIconSize,
                            onClick = onLockToggle,
                        )
                    }
                    if (onVideoSettingsClick != null) {
                        PlayerHeaderIconButton(
                            icon = Icons.Rounded.Build,
                            contentDescription = stringResource(Res.string.player_action_video_settings),
                            buttonSize = metrics.headerIconSize + 16.dp,
                            iconSize = metrics.headerIconSize,
                            onClick = onVideoSettingsClick,
                        )
                    }
                    NuvioBackButton(
                        onClick = onBack,
                        containerColor = Color.Black.copy(alpha = 0.35f),
                        contentColor = Color.White,
                        buttonSize = metrics.headerIconSize + 16.dp,
                        iconSize = metrics.headerIconSize,
                        contentDescription = stringResource(Res.string.compose_player_close),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlayerHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    buttonSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    LiquidGlassButton(
        onClick = onClick,
        contentDescription = contentDescription,
        icon = icon,
        size = buttonSize,
        iconSize = iconSize,
        tint = tint,
    )
}

@Composable
internal fun PlayerCenterControls(
    snapshot: PlayerPlaybackSnapshot,
    metrics: PlayerLayoutMetrics,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onTogglePlayback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = LocalAppearanceSettings.current
    val buttonScale = playerButtonSizeScale(appearance.playerButtonSize)
    val sideSize = (58.dp * buttonScale).coerceIn(48.dp, 72.dp)
    val playSize = (90.dp * buttonScale).coerceIn(74.dp, 102.dp)
    val gap = (metrics.centerGap * 0.65f).coerceIn(24.dp, 56.dp)
    val bufferingPercent = if (snapshot.isLoading) {
        (playerLoadingProgressFraction(controllerReady = true, snapshot = snapshot) * 100f)
            .toInt()
            .coerceIn(1, 99)
    } else null

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (appearance.playerShowSeekButtons) {
            LiquidGlassButton(
                onClick = onSeekBack,
                contentDescription = stringResource(Res.string.compose_player_seek_back_10),
                icon = Icons.Rounded.Replay10,
                size = sideSize,
                iconSize = sideSize * 0.46f,
            )
        }

        LiquidGlassCapsule(
            modifier = Modifier.size(playSize),
            shape = CircleShape,
            onClick = onTogglePlayback,
        ) {
            if (snapshot.isLoading) {
                Box(contentAlignment = Alignment.Center) {
                    val ringSize = playSize * 0.54f
                    val sweep = ((bufferingPercent ?: 25).coerceIn(4, 99) / 100f) * 360f
                    Canvas(modifier = Modifier.size(ringSize + 10.dp)) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.18f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    GlassLoadingIndicator(size = ringSize)
                    if (bufferingPercent != null) {
                        Text(
                            text = "$bufferingPercent%",
                            style = MaterialTheme.nuvioTypeScale.labelXs.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = Color.White,
                        )
                    }
                }
            } else {
                Icon(
                    painter = appIconPainter(
                        if (snapshot.isPlaying) AppIconResource.PlayerPause else AppIconResource.PlayerPlay,
                    ),
                    contentDescription = if (snapshot.isPlaying) {
                        stringResource(Res.string.compose_action_pause)
                    } else {
                        stringResource(Res.string.detail_btn_play)
                    },
                    tint = Color.White,
                    modifier = Modifier.size(playSize * 0.46f),
                )
            }
        }

        if (appearance.playerShowSeekButtons) {
            LiquidGlassButton(
                onClick = onSeekForward,
                contentDescription = stringResource(Res.string.compose_player_seek_forward_10),
                icon = Icons.Rounded.Forward10,
                size = sideSize,
                iconSize = sideSize * 0.46f,
            )
        }
    }
}

@Composable
private fun CenterControls(
    snapshot: PlayerPlaybackSnapshot,
    metrics: PlayerLayoutMetrics,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onTogglePlayback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = LocalAppearanceSettings.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(metrics.centerGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (appearance.playerShowSeekButtons) {
            SideControlButton(
                icon = Icons.Rounded.Replay10,
                contentDescription = stringResource(Res.string.compose_player_seek_back_10),
                metrics = metrics,
                onClick = onSeekBack,
            )
        }
        PlayPauseControlButton(
            isPlaying = snapshot.isPlaying,
            isBuffering = snapshot.isLoading,
            bufferingPercent = if (snapshot.isLoading) {
                (playerLoadingProgressFraction(controllerReady = true, snapshot = snapshot) * 100f)
                    .toInt()
                    .coerceIn(1, 99)
            } else null,
            metrics = metrics,
            onClick = onTogglePlayback,
        )
        if (appearance.playerShowSeekButtons) {
            SideControlButton(
                icon = Icons.Rounded.Forward10,
                contentDescription = stringResource(Res.string.compose_player_seek_forward_10),
                metrics = metrics,
                onClick = onSeekForward,
            )
        }
    }
}

@Composable
private fun SideControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    metrics: PlayerLayoutMetrics,
    onClick: () -> Unit,
) {
    val appearance = LocalAppearanceSettings.current
    val buttonScale = playerButtonSizeScale(appearance.playerButtonSize)
    val useGlassPill = appearance.glassEnabled && appearance.playerControlLayout != NavPlayPlayerLayout.LEGACY
    if (useGlassPill) {
        LiquidGlassButton(
            onClick = onClick,
            contentDescription = contentDescription,
            icon = icon,
            size = metrics.playIconSize * buttonScale + metrics.sideButtonPadding * buttonScale * 2,
            iconSize = metrics.playIconSize * buttonScale,
        )
    } else {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .liquidTouch(onClick = onClick)
                .padding(metrics.sideButtonPadding * buttonScale),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(metrics.playIconSize * buttonScale),
            )
        }
    }
}

@Composable
internal fun PlayPauseControlButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    metrics: PlayerLayoutMetrics,
    onClick: () -> Unit,
    bufferingPercent: Int? = null,
) {
    val appearance = LocalAppearanceSettings.current
    val buttonScale = playerButtonSizeScale(appearance.playerButtonSize)
    val useGlassPill = appearance.glassEnabled && appearance.playerControlLayout != NavPlayPlayerLayout.LEGACY
    val playPausePainter = appIconPainter(
        if (isPlaying) AppIconResource.PlayerPause else AppIconResource.PlayerPlay,
    )

    val buttonContent: @Composable () -> Unit = {
        if (isBuffering) {
            Box(contentAlignment = Alignment.Center) {
                GlassLoadingIndicator(
                    size = metrics.playIconSize * buttonScale,
                )
                if (bufferingPercent != null) {
                    Text(
                        text = "$bufferingPercent%",
                        style = MaterialTheme.nuvioTypeScale.labelXs.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                    )
                }
            }
        } else {
            Icon(
                painter = playPausePainter,
                contentDescription = if (isPlaying) {
                    stringResource(Res.string.compose_action_pause)
                } else {
                    stringResource(Res.string.detail_btn_play)
                },
                tint = Color.White,
                modifier = Modifier.size(metrics.playIconSize * buttonScale),
            )
        }
    }

    if (useGlassPill) {
        LiquidGlassCapsule(
            shape = CircleShape,
            onClick = onClick,
            contentPadding = PaddingValues(metrics.playButtonPadding * buttonScale),
        ) {
            buttonContent()
        }
    } else {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .liquidTouch(onClick = onClick)
                .padding(metrics.playButtonPadding * buttonScale),
            contentAlignment = Alignment.Center,
        ) {
            buttonContent()
        }
    }
}

private fun playerButtonSizeScale(size: NavPlayButtonSize): Float = when (size) {
    NavPlayButtonSize.SMALL -> 0.84f
    NavPlayButtonSize.MEDIUM -> 1.0f
    NavPlayButtonSize.LARGE -> 1.18f
}

@Composable
private fun ProgressControls(
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    metrics: PlayerLayoutMetrics,
    resizeMode: PlayerResizeMode,
    onScrubChange: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    onResizeModeClick: () -> Unit,
    onResizeModeSelect: ((PlayerResizeMode) -> Unit)? = null,
    videoZoomScale: Float = 1.0f,
    onVideoZoomScaleChange: ((Float) -> Unit)? = null,
    onSpeedClick: () -> Unit,
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    onSourcesClick: (() -> Unit)? = null,
    onEpisodesClick: (() -> Unit)? = null,
    chapters: List<PlayerChapter> = emptyList(),
    onChaptersClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val aspectRatioPainter = appIconPainter(AppIconResource.PlayerAspectRatio)
    val subtitlesPainter = appIconPainter(AppIconResource.PlayerSubtitles)
    val audioPainter = appIconPainter(AppIconResource.PlayerAudioFilled)
    val sourcePainter = appIconPainter(AppIconResource.PlayerSource)
    val episodesPainter = appIconPainter(AppIconResource.PlayerEpisodes)

    Column(modifier = modifier) {
        PlayerChapterTitle(
            chapters = chapters,
            positionMs = displayedPositionMs,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        PlayerSeekBar(
            durationMs = playbackSnapshot.durationMs,
            displayedPositionMs = displayedPositionMs,
            metrics = metrics,
            onScrubChange = onScrubChange,
            onScrubFinished = onScrubFinished,
            chapters = chapters,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            val appearance = LocalAppearanceSettings.current
            LiquidGlassCapsule(
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerActionPillButton(
                        label = stringResource(resizeMode.labelRes),
                        painter = aspectRatioPainter,
                        onClick = onResizeModeClick,
                    )
                    if (appearance.playerShowSpeedButton) {
                        PlayerActionPillButton(
                            label = formatPlaybackSpeedLabel(playbackSnapshot.playbackSpeed),
                            icon = Icons.Filled.Speed,
                            onClick = onSpeedClick,
                        )
                    }
                    PlayerActionPillButton(
                        label = stringResource(Res.string.compose_player_subs),
                        painter = subtitlesPainter,
                        onClick = onSubtitleClick,
                    )
                    PlayerActionPillButton(
                        label = stringResource(Res.string.compose_player_audio),
                        painter = audioPainter,
                        onClick = onAudioClick,
                    )
                    if (onChaptersClick != null) {
                        PlayerActionPillButton(
                            label = stringResource(Res.string.compose_player_chapters),
                            icon = Icons.AutoMirrored.Rounded.Toc,
                            onClick = onChaptersClick,
                        )
                    }
                    if (onSourcesClick != null) {
                        PlayerActionPillButton(
                            label = stringResource(Res.string.compose_player_sources),
                            painter = sourcePainter,
                            onClick = onSourcesClick,
                        )
                    }
                    if (onEpisodesClick != null) {
                        PlayerActionPillButton(
                            label = stringResource(Res.string.compose_player_episodes),
                            painter = episodesPainter,
                            onClick = onEpisodesClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerSeekBar(
    durationMs: Long,
    displayedPositionMs: Long,
    metrics: PlayerLayoutMetrics,
    onScrubChange: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
    chapters: List<PlayerChapter> = emptyList(),
) {
    val seekDurationMs = durationMs.coerceAtLeast(1L)
    val seekDescription = stringResource(Res.string.player_seek_position)
    val currentFraction = (displayedPositionMs.coerceIn(0L, seekDurationMs).toFloat() / seekDurationMs.toFloat()).coerceIn(0f, 1f)
    val chapterFractions = remember(chapters, durationMs) {
        if (durationMs <= 0L) emptyList()
        else chapters.mapNotNull { ch ->
            val f = ch.startMs.toFloat() / durationMs.toFloat()
            f.takeIf { it > 0f && it < 1f }
        }
    }
    Column(modifier = modifier) {
        LiquidGlassSlider(
            value = currentFraction,
            onValueChange = { fraction -> onScrubChange((fraction * seekDurationMs).toLong()) },
            onValueChangeFinished = { fraction -> onScrubFinished((fraction * seekDurationMs).toLong().coerceIn(0L, seekDurationMs)) },
            enabled = durationMs > 0L,
            touchHeight = metrics.sliderTouchHeight,
            showHandleAlways = true,
            chapterFractions = chapterFractions,
            semanticDescription = seekDescription,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer(scaleY = metrics.sliderScaleY),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(top = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimePill(text = formatPlaybackTime(displayedPositionMs), fontSize = metrics.timeSize)
            TimePill(text = formatPlaybackTime(durationMs), fontSize = metrics.timeSize)
        }
    }
}

@Composable
private fun PlayerProgressTrack(
    sliderState: SliderState,
    chapters: List<PlayerChapter> = emptyList(),
    durationMs: Long = 0L,
) {
    val palette = MaterialTheme.themePalette
    val inactiveTrackColors = SliderDefaults.colors(
        activeTrackColor = Color.Transparent,
        disabledActiveTrackColor = Color.Transparent,
    )
    val activeTrackColors = SliderDefaults.colors(
        activeTrackColor = Color.White,
        inactiveTrackColor = Color.Transparent,
        disabledActiveTrackColor = Color.White,
        disabledInactiveTrackColor = Color.Transparent,
    )

    Box(
        modifier = Modifier.drawWithContent {
            drawContent()
            if (durationMs <= 0L) return@drawWithContent
            val markWidth = 2.dp.toPx()
            chapters.forEach { chapter ->
                val fraction = chapter.startMs.toFloat() / durationMs
                if (fraction <= 0f || fraction >= 1f) return@forEach
                drawRect(
                    color = Color.Black.copy(alpha = 0.6f),
                    topLeft = Offset(size.width * fraction - markWidth / 2f, 0f),
                    size = Size(markWidth, size.height),
                )
            }
        },
    ) {
        SliderDefaults.Track(
            sliderState = sliderState,
            colors = inactiveTrackColors,
        )
        SliderDefaults.Track(
            sliderState = sliderState,
            modifier = Modifier.gradientMask(palette.accentBrush()),
            colors = activeTrackColors,
        )
    }
}

@Composable
internal fun LockedPlayerOverlay(
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    metrics: PlayerLayoutMetrics,
    horizontalSafePadding: androidx.compose.ui.unit.Dp,
    onUnlock: () -> Unit,
    useLegacyLayout: Boolean = false,
    showRemainingTime: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val durationMs = playbackSnapshot.durationMs.coerceAtLeast(1L)
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = Color.White,
        inactiveTrackColor = Color.White.copy(alpha = 0.28f),
        disabledThumbColor = Color.White,
        disabledActiveTrackColor = Color.White,
        disabledInactiveTrackColor = Color.White.copy(alpha = 0.28f),
    )

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.72f),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val holdProgress = remember { Animatable(0f) }
            val holdScope = androidx.compose.runtime.rememberCoroutineScope()
            val haptics = LocalHapticFeedback.current
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                val job = holdScope.launch {
                                    holdProgress.snapTo(0f)
                                    holdProgress.animateTo(1f, tween(750))
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onUnlock()
                                }
                                tryAwaitRelease()
                                if (job.isActive) {
                                    job.cancel()
                                    holdScope.launch { holdProgress.animateTo(0f, tween(150)) }
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(88.dp)) {
                    if (holdProgress.value > 0.01f) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.92f),
                            startAngle = -90f,
                            sweepAngle = 360f * holdProgress.value,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
                LiquidGlassButton(
                    onClick = onUnlock,
                    contentDescription = stringResource(Res.string.compose_player_unlock_controls),
                    icon = Icons.Rounded.Lock,
                    size = 78.dp,
                    iconSize = 34.dp,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Hold to unlock",
                style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.92f),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = horizontalSafePadding + metrics.horizontalPadding)
                .padding(bottom = metrics.sliderBottomOffset),
        ) {
            if (useLegacyLayout) {
                val lockedFraction = (displayedPositionMs.coerceIn(0L, durationMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                LiquidGlassSlider(
                    value = lockedFraction,
                    onValueChange = {},
                    enabled = false,
                    touchHeight = metrics.sliderTouchHeight,
                    showHandleAlways = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer(scaleY = metrics.sliderScaleY),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimePill(text = formatPlaybackTime(displayedPositionMs), fontSize = metrics.timeSize)
                    TimePill(text = formatPlaybackTime(durationMs), fontSize = metrics.timeSize)
                }
            } else {
                PlayerTimeline(
                    snapshot = playbackSnapshot,
                    displayedPositionMs = displayedPositionMs,
                    onScrubChange = {},
                    onScrubFinished = {},
                    enabled = false,
                )
                Text(
                    text = formatPlaybackRuntime(displayedPositionMs, playbackSnapshot.durationMs, showRemainingTime),
                    style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontSize = (metrics.timeSize.value + 2).sp),
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

@Composable
private fun TimePill(
    text: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.34f))
            .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                fontSize = fontSize,
                lineHeight = fontSize * 1.25f,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = Color.White,
        )
    }
}

@Composable
private fun PlayerActionPillButton(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    painter: Painter? = null,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .liquidTouch(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            painter != null -> Icon(
                painter = painter,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )

            icon != null -> Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.nuvioTypeScale.labelSm,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
    }
}
