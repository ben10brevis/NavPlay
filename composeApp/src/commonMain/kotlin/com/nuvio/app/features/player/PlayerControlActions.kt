package com.nuvio.app.features.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayPlayerLayout
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.TrueLiquidGlassSurface
import com.nuvio.app.core.ui.glass.colorOsFluidDragMotion
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.glass.GlassMaterialMode
import com.nuvio.app.core.ui.AppIconResource
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.appIconPainter
import com.nuvio.app.core.ui.nuvioTypeScale
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlayerTopBar(
    isLocked: Boolean,
    onLockToggle: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPartyClick: (() -> Unit)? = null,
    partyActive: Boolean = false,
    onSwitchEngineClick: (() -> Unit)? = null,
    onOpenInExternalPlayer: (() -> Unit)? = null,
    onVideoSettingsClick: (() -> Unit)? = null,
    gestureController: PlayerGestureController? = null,
    onInteraction: () -> Unit = {},
) {
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && appearance.playerControlLayout != NavPlayPlayerLayout.LEGACY
    val glassAlpha = (appearance.playerGlassOpacity * 0.72f).coerceIn(0.24f, 0.86f)
    val hasUtilityActions = onSwitchEngineClick != null ||
        onOpenInExternalPlayer != null ||
        onPartyClick != null ||
        appearance.playerShowLockButton ||
        onVideoSettingsClick != null

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top-left cluster matching Image 1: circular [X] button + utility pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .colorOsFluidDragMotion(maxOffsetDp = 5f, pressScale = 0.92f, maxTiltDegrees = 2.5f)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    if (useGlass) {
                        TrueLiquidGlassSurface(
                            modifier = Modifier.matchParentSize(),
                            shape = CircleShape,
                            tintAlpha = glassAlpha,
                            material = GlassMaterialMode.CLEAR,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(Res.string.compose_player_close),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                if (hasUtilityActions) {
                    Box(
                        modifier = Modifier
                            .colorOsFluidDragMotion(maxOffsetDp = 6f, pressScale = 0.96f, maxTiltDegrees = 2f)
                            .height(44.dp)
                            .clip(CircleShape),
                    ) {
                        if (useGlass) {
                            TrueLiquidGlassSurface(
                                modifier = Modifier.matchParentSize(),
                                shape = CircleShape,
                                tintAlpha = glassAlpha,
                                material = GlassMaterialMode.CLEAR,
                            )
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (onSwitchEngineClick != null) {
                                PlayerAction(
                                    description = stringResource(Res.string.cd_switch_player_engine),
                                    icon = Icons.Rounded.SwapHoriz,
                                    iconSize = 22.dp,
                                    buttonSize = 40.dp,
                                    onClick = {
                                        onInteraction()
                                        onSwitchEngineClick()
                                    },
                                )
                            }
                            if (onOpenInExternalPlayer != null) {
                                PlayerAction(
                                    description = stringResource(Res.string.streams_open_external_player),
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    iconSize = 20.dp,
                                    buttonSize = 40.dp,
                                    onClick = {
                                        onInteraction()
                                        onOpenInExternalPlayer()
                                    },
                                )
                            }
                            if (onPartyClick != null) {
                                PlayerAction(
                                    description = stringResource(Res.string.party_title),
                                    icon = Icons.Rounded.Groups,
                                    iconSize = 22.dp,
                                    buttonSize = 40.dp,
                                    onClick = {
                                        onInteraction()
                                        onPartyClick()
                                    },
                                    tint = if (partyActive) MaterialTheme.colorScheme.primary else Color.White,
                                )
                            }
                            if (appearance.playerShowLockButton) {
                                PlayerAction(
                                    description = stringResource(
                                        if (isLocked) Res.string.compose_player_unlock_controls else Res.string.compose_player_lock_controls,
                                    ),
                                    icon = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    iconSize = 20.dp,
                                    buttonSize = 40.dp,
                                    onClick = {
                                        onInteraction()
                                        onLockToggle()
                                    },
                                )
                            }
                            if (onVideoSettingsClick != null) {
                                PlayerAction(
                                    description = stringResource(Res.string.player_action_video_settings),
                                    icon = Icons.Rounded.Tune,
                                    iconSize = 20.dp,
                                    buttonSize = 40.dp,
                                    onClick = {
                                        onInteraction()
                                        onVideoSettingsClick()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Top-right cluster matching Image 1: Clear Liquid Glass Volume bar pill
            if (gestureController != null) {
                PlayerVolumePill(
                    gestureController = gestureController,
                    useGlass = useGlass,
                    glassAlpha = glassAlpha,
                    onInteraction = onInteraction,
                )
            }
        }
    }
}

@Composable
private fun PlayerVolumePill(
    gestureController: PlayerGestureController,
    useGlass: Boolean,
    glassAlpha: Float,
    onInteraction: () -> Unit,
) {
    var volumeFraction by remember {
        mutableFloatStateOf(gestureController.currentVolume()?.fraction?.coerceIn(0f, 1f) ?: 0.7f)
    }
    var lastNonZeroVolume by remember { mutableFloatStateOf(volumeFraction.takeIf { it > 0.02f } ?: 0.6f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(gestureController) {
        gestureController.currentVolume()?.fraction?.let { current ->
            val clamped = current.coerceIn(0f, 1f)
            volumeFraction = clamped
            if (clamped > 0.02f) lastNonZeroVolume = clamped
        }
    }

    fun applyVolume(newLevel: Float) {
        val clamped = newLevel.coerceIn(0f, 1f)
        val applied = gestureController.setVolume(clamped)?.fraction?.coerceIn(0f, 1f) ?: clamped
        volumeFraction = applied
        if (applied > 0.02f) lastNonZeroVolume = applied
        onInteraction()
    }

    Box(
        modifier = Modifier
            .colorOsFluidDragMotion(maxOffsetDp = 5f, pressScale = 0.97f, maxTiltDegrees = 2f)
            .height(44.dp)
            .width(156.dp)
            .clip(CircleShape),
    ) {
        if (useGlass) {
            TrueLiquidGlassSurface(
                modifier = Modifier.matchParentSize(),
                shape = CircleShape,
                tintAlpha = glassAlpha,
                material = GlassMaterialMode.CLEAR,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(start = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(gestureController) {
                        detectTapGestures { offset ->
                            applyVolume(offset.x / trackWidthPx)
                        }
                    }
                    .pointerInput(gestureController) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            applyVolume(change.position.x / trackWidthPx)
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(volumeFraction.coerceIn(0.02f, 1f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (volumeFraction <= 0.02f) {
                            applyVolume(lastNonZeroVolume)
                        } else {
                            applyVolume(0f)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (volumeFraction <= 0.02f) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = stringResource(Res.string.compose_player_volume),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
internal fun PlayerQuickTrackPill(
    playbackSnapshot: PlayerPlaybackSnapshot,
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    onSpeedClick: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && appearance.playerControlLayout != NavPlayPlayerLayout.LEGACY
    val glassAlpha = (appearance.playerGlassOpacity * 0.72f).coerceIn(0.24f, 0.86f)
    Box(
        modifier = modifier
            .colorOsFluidDragMotion(maxOffsetDp = 5f, pressScale = 0.96f, maxTiltDegrees = 2f)
            .height(44.dp)
            .clip(CircleShape),
    ) {
        if (useGlass) {
            TrueLiquidGlassSurface(
                modifier = Modifier.matchParentSize(),
                shape = CircleShape,
                tintAlpha = glassAlpha,
                material = GlassMaterialMode.CLEAR,
            )
        }
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerAction(
                description = stringResource(Res.string.compose_player_subtitles),
                icon = Icons.Rounded.ClosedCaption,
                iconSize = 21.dp,
                buttonSize = 40.dp,
                onClick = {
                    onInteraction()
                    onSubtitleClick()
                },
            )
            PlayerAction(
                description = stringResource(Res.string.compose_player_audio),
                icon = Icons.Rounded.Language,
                iconSize = 20.dp,
                buttonSize = 40.dp,
                onClick = {
                    onInteraction()
                    onAudioClick()
                },
            )
            if (appearance.playerShowSpeedButton) {
                PlayerAction(
                    description = "${stringResource(Res.string.compose_player_speed)} ${formatPlaybackSpeedLabel(playbackSnapshot.playbackSpeed)}",
                    icon = Icons.Rounded.Speed,
                    iconSize = 20.dp,
                    buttonSize = 40.dp,
                    onClick = {
                        onInteraction()
                        onSpeedClick()
                    },
                )
            }
        }
    }
}

@Composable
internal fun PlayerBottomPillRow(
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    showRemainingTime: Boolean,
    onRuntimeClick: () -> Unit,
    metrics: PlayerLayoutMetrics,
    resizeMode: PlayerResizeMode,
    onSourcesClick: (() -> Unit)?,
    onEpisodesClick: (() -> Unit)?,
    onChaptersClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onResizeModeClick: () -> Unit,
    onStreamInfoClick: () -> Unit,
    onSubmitIntroClick: (() -> Unit)?,
    onInteraction: () -> Unit,
) {
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && appearance.playerControlLayout != NavPlayPlayerLayout.LEGACY
    val glassAlpha = (appearance.playerGlassOpacity * 0.72f).coerceIn(0.24f, 0.86f)
    val scrollState = rememberScrollState()
    val resizeLabel = stringResource(resizeMode.labelRes)
    val infoLabel = stringResource(Res.string.cd_stream_info)
    val serversLabel = stringResource(Res.string.compose_player_sources)
    val episodesLabel = stringResource(Res.string.compose_player_episodes)
    val chaptersLabel = stringResource(Res.string.compose_player_chapters)
    val nextLabel = stringResource(Res.string.player_next_episode)
    val introLabel = stringResource(Res.string.submit_intro_action)

    val bottomPills = buildList {
        add(Triple(infoLabel, Icons.Rounded.Info, onStreamInfoClick))
        onSourcesClick?.let { add(Triple(serversLabel, Icons.Rounded.Dns, it)) }
        onEpisodesClick?.let { add(Triple(episodesLabel, Icons.AutoMirrored.Rounded.PlaylistPlay, it)) }
        onChaptersClick?.let { add(Triple(chaptersLabel, Icons.AutoMirrored.Rounded.Toc, it)) }
        add(Triple(resizeLabel, Icons.Rounded.AspectRatio, onResizeModeClick))
        onNextEpisodeClick?.let { add(Triple(nextLabel, Icons.Rounded.SkipNext, it)) }
        onSubmitIntroClick?.let { add(Triple(introLabel, Icons.Rounded.Flag, it)) }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PlayerTimelineContentInset, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                bottomPills.forEach { (label, icon, onClick) ->
                    Box(
                        modifier = Modifier
                            .colorOsFluidDragMotion(maxOffsetDp = 4f, pressScale = 0.95f, maxTiltDegrees = 2f)
                            .height(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                onInteraction()
                                onClick()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (useGlass) {
                            TrueLiquidGlassSurface(
                                modifier = Modifier.matchParentSize(),
                                shape = CircleShape,
                                tintAlpha = glassAlpha,
                                material = GlassMaterialMode.CLEAR,
                            )
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .height(36.dp)
                    .widthIn(min = 52.dp)
                    .colorOsFluidDragMotion(maxOffsetDp = 4f, pressScale = 0.96f, maxTiltDegrees = 2f)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(
                            if (showRemainingTime) Res.string.compose_player_show_elapsed_time else Res.string.compose_player_show_remaining_time,
                        ),
                        onClick = {
                            onRuntimeClick()
                            onInteraction()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (useGlass) {
                    TrueLiquidGlassSurface(
                        modifier = Modifier.matchParentSize(),
                        shape = CircleShape,
                        tintAlpha = glassAlpha,
                        material = GlassMaterialMode.CLEAR,
                    )
                }
                Text(
                    text = formatPlaybackRuntime(displayedPositionMs, playbackSnapshot.durationMs, showRemainingTime),
                    style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                        fontSize = (metrics.timeSize.value + 1).sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}

@Composable
internal fun PlayerToolbar(
    isLocked: Boolean,
    onLockToggle: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPartyClick: (() -> Unit)? = null,
    partyActive: Boolean = false,
    onSwitchEngineClick: (() -> Unit)? = null,
) {
    PlayerTopBar(
        isLocked = isLocked,
        onLockToggle = onLockToggle,
        onBack = onBack,
        modifier = modifier,
        onPartyClick = onPartyClick,
        partyActive = partyActive,
        onSwitchEngineClick = onSwitchEngineClick,
    )
}

@Composable
internal fun PlayerControlActions(
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    showRemainingTime: Boolean,
    onRuntimeClick: () -> Unit,
    metrics: PlayerLayoutMetrics,
    resizeMode: PlayerResizeMode,
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    onSourcesClick: (() -> Unit)?,
    onEpisodesClick: (() -> Unit)?,
    onChaptersClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onSpeedClick: () -> Unit,
    onResizeModeClick: () -> Unit,
    onVideoSettingsClick: (() -> Unit)?,
    onOpenInExternalPlayer: (() -> Unit)?,
    onStreamInfoClick: () -> Unit,
    onSubmitIntroClick: (() -> Unit)?,
    onInteraction: () -> Unit,
) {
    val actions = playerControlActions(
        playbackSnapshot = playbackSnapshot,
        resizeMode = resizeMode,
        onSubtitleClick = onSubtitleClick,
        onAudioClick = onAudioClick,
        onSourcesClick = onSourcesClick,
        onEpisodesClick = onEpisodesClick,
        onChaptersClick = onChaptersClick,
        onNextEpisodeClick = onNextEpisodeClick,
        onSpeedClick = onSpeedClick,
        onResizeModeClick = onResizeModeClick,
        onVideoSettingsClick = onVideoSettingsClick,
        onOpenInExternalPlayer = onOpenInExternalPlayer,
        onStreamInfoClick = onStreamInfoClick,
        onSubmitIntroClick = onSubmitIntroClick,
    )
    val appearance = LocalAppearanceSettings.current
    val useGlassPill = appearance.glassEnabled && appearance.playerControlLayout != NavPlayPlayerLayout.LEGACY
    val glassAlpha = (appearance.playerGlassOpacity * 0.72f).coerceIn(0.24f, 0.86f)
    val hasOverflow = actions.size > 5
    var expanded by remember(hasOverflow) { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val startOffset = if (onNextEpisodeClick != null) (-13).dp else (-12).dp
    LaunchedEffect(expanded, scrollState.maxValue) {
        if (expanded) scrollState.animateScrollTo(scrollState.maxValue) else scrollState.scrollTo(0)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PlayerTimelineContentInset),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = if (useGlassPill) {
                        Modifier
                            .colorOsFluidDragMotion(maxOffsetDp = 6f, pressScale = 0.98f, maxTiltDegrees = 2f)
                            .clip(CircleShape)
                    } else {
                        Modifier
                    },
                ) {
                    if (useGlassPill) {
                        TrueLiquidGlassSurface(
                            modifier = Modifier.matchParentSize(),
                            shape = CircleShape,
                            tintAlpha = glassAlpha,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .then(if (useGlassPill) Modifier.padding(horizontal = 4.dp) else Modifier.offset(x = startOffset))
                            .horizontalScroll(scrollState),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        actions.take(if (expanded) actions.size else 5).forEach { action ->
                            PlayerAction(
                                description = action.description,
                                onClick = {
                                    onInteraction()
                                    action.onClick()
                                },
                                icon = action.icon,
                                painter = action.painter,
                                iconSize = action.iconSize,
                            )
                        }
                        if (hasOverflow) {
                            PlayerAction(
                                description = stringResource(
                                    if (expanded) Res.string.compose_player_fewer_actions else Res.string.compose_player_more_actions,
                                ),
                                onClick = {
                                    expanded = !expanded
                                    onInteraction()
                                },
                                icon = if (expanded) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 48.dp)
                    .then(
                        if (useGlassPill) {
                            Modifier
                                .colorOsFluidDragMotion(maxOffsetDp = 5f, pressScale = 0.96f, maxTiltDegrees = 2f)
                                .clip(CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(
                            if (showRemainingTime) Res.string.compose_player_show_elapsed_time else Res.string.compose_player_show_remaining_time,
                        ),
                        onClick = {
                            onRuntimeClick()
                            onInteraction()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (useGlassPill) {
                    TrueLiquidGlassSurface(
                        modifier = Modifier.matchParentSize(),
                        shape = CircleShape,
                        tintAlpha = glassAlpha,
                    )
                }
                Text(
                    text = formatPlaybackRuntime(displayedPositionMs, playbackSnapshot.durationMs, showRemainingTime),
                    style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontSize = (metrics.timeSize.value + 2).sp),
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    modifier = if (useGlassPill) Modifier.padding(horizontal = 14.dp) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun PlayerAction(
    description: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    painter: Painter? = null,
    iconSize: Dp = 24.dp,
    buttonSize: Dp = 48.dp,
    tint: Color = Color.White,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(buttonSize)) {
        if (painter != null) {
            Icon(painter, description, tint = tint, modifier = Modifier.size(iconSize))
        } else if (icon != null) {
            Icon(icon, description, tint = tint, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
internal fun playerControlActions(
    playbackSnapshot: PlayerPlaybackSnapshot,
    resizeMode: PlayerResizeMode,
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    onSourcesClick: (() -> Unit)?,
    onEpisodesClick: (() -> Unit)?,
    onChaptersClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onSpeedClick: () -> Unit,
    onResizeModeClick: () -> Unit,
    onVideoSettingsClick: (() -> Unit)?,
    onOpenInExternalPlayer: (() -> Unit)?,
    onStreamInfoClick: () -> Unit,
    onSubmitIntroClick: (() -> Unit)?,
): List<PlayerControlAction> =
    listOfNotNull(
        onNextEpisodeClick?.let {
            PlayerControlAction(
                stringResource(Res.string.player_next_episode), it,
                icon = Icons.Rounded.SkipNext, iconSize = 40.dp,
            )
        },
        PlayerControlAction(
            stringResource(Res.string.compose_player_subtitles), onSubtitleClick,
            icon = Icons.Rounded.ClosedCaption,
        ),
        PlayerControlAction(
            stringResource(Res.string.compose_player_audio), onAudioClick,
            icon = Icons.Rounded.Language,
        ),
        onChaptersClick?.let {
            PlayerControlAction(
                stringResource(Res.string.compose_player_chapters), it,
                icon = Icons.AutoMirrored.Rounded.Toc,
            )
        },
        onSourcesClick?.let {
            PlayerControlAction(
                stringResource(Res.string.compose_player_sources), it,
                icon = Icons.Rounded.Dns,
            )
        },
        onEpisodesClick?.let {
            PlayerControlAction(
                stringResource(Res.string.compose_player_episodes), it,
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
            )
        },
        if (LocalAppearanceSettings.current.playerShowSpeedButton) {
            PlayerControlAction(
                "${stringResource(Res.string.compose_player_speed)} ${formatPlaybackSpeedLabel(playbackSnapshot.playbackSpeed)}",
                onSpeedClick, icon = Icons.Rounded.Speed,
            )
        } else {
            null
        },
        PlayerControlAction(
            stringResource(resizeMode.labelRes), onResizeModeClick,
            icon = Icons.Rounded.AspectRatio,
        ),
        onOpenInExternalPlayer?.let {
            PlayerControlAction(
                stringResource(Res.string.streams_open_external_player), it,
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
            )
        },
        PlayerControlAction(
            stringResource(Res.string.cd_stream_info), onStreamInfoClick,
            icon = Icons.Rounded.Info,
        ),
        onVideoSettingsClick?.let {
            PlayerControlAction(
                stringResource(Res.string.player_action_video_settings), it,
                icon = Icons.Rounded.Tune,
            )
        },
        onSubmitIntroClick?.let {
            PlayerControlAction(
                stringResource(Res.string.submit_intro_action), it,
                icon = Icons.Rounded.Flag,
            )
        },
    )

internal data class PlayerControlAction(
    val description: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val painter: Painter? = null,
    val iconSize: Dp = 24.dp,
)
