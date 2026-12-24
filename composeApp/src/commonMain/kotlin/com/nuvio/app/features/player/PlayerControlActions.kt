package com.nuvio.app.features.player
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.AppIconResource
import com.nuvio.app.core.ui.appIconPainter
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.glass.colorOsFluidDragMotion
import com.nuvio.app.core.ui.nuvioTypeScale
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun PlayerTopToolbar(
    title: String,
    episodeLabel: String?,
    onBack: () -> Unit,
    onResizeModeClick: () -> Unit,
    onOpenInExternalPlayer: (() -> Unit)?,
    onSwitchEngineClick: (() -> Unit)?,
    gestureController: PlayerGestureController?,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionBridge = rememberPlayerActionBridge()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top-left cluster: circular Close button + horizontal Clear Liquid Glass utility capsule
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassButton(
                    onClick = onBack,
                    contentDescription = stringResource(Res.string.compose_player_close),
                    icon = Icons.Rounded.Close,
                    size = 44.dp,
                    iconSize = 21.dp,
                )

                LiquidGlassCapsule(
                    modifier = Modifier.height(44.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Screen mode / Picture-in-Picture
                        PlayerCapsuleIconHitTarget(
                            description = stringResource(Res.string.compose_player_resize_fit),
                            icon = if (actionBridge.canEnterPip) Icons.Rounded.PictureInPictureAlt else Icons.Rounded.AspectRatio,
                            onClick = {
                                onInteraction()
                                if (!actionBridge.canEnterPip || !actionBridge.enterPip()) {
                                    onResizeModeClick()
                                }
                            },
                        )

                        // Cast / External display
                        val castAction = onOpenInExternalPlayer ?: onSwitchEngineClick
                        if (castAction != null) {
                            PlayerCapsuleIconHitTarget(
                                description = stringResource(
                                    if (onOpenInExternalPlayer != null) {
                                        Res.string.streams_open_external_player
                                    } else {
                                        Res.string.cd_switch_player_engine
                                    },
                                ),
                                icon = Icons.Rounded.Cast,
                                onClick = {
                                    onInteraction()
                                    castAction()
                                },
                            )
                        }

                        // Share
                        if (actionBridge.canShare) {
                            PlayerCapsuleIconHitTarget(
                                description = "Share",
                                icon = Icons.Rounded.Share,
                                onClick = {
                                    onInteraction()
                                    actionBridge.shareMedia(title = title, episodeLabel = episodeLabel)
                                },
                            )
                        }
                    }
                }
            }

            // Top-right: floating Clear Liquid Glass Volume control capsule
            if (gestureController != null) {
                PlayerVolumeCapsule(
                    gestureController = gestureController,
                    onInteraction = onInteraction,
                )
            }
        }
    }
}

@Composable
private fun PlayerCapsuleIconHitTarget(
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    iconSize: Dp = 20.dp,
    tint: Color = Color.White,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(42.dp)
            .colorOsFluidDragMotion(maxOffsetDp = 4f, pressScale = 0.90f, maxTiltDegrees = 2.5f),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun PlayerVolumeCapsule(
    gestureController: PlayerGestureController,
    onInteraction: () -> Unit,
) {
    var volumeFraction by remember {
        mutableFloatStateOf(gestureController.currentVolume()?.fraction?.coerceIn(0f, 1f) ?: 0.7f)
    }
    var lastNonZeroVolume by remember { mutableFloatStateOf(volumeFraction.takeIf { it > 0.02f } ?: 0.65f) }

    LaunchedEffect(gestureController) {
        gestureController.currentVolume()?.fraction?.let { current ->
            val clamped = current.coerceIn(0f, 1f)
            volumeFraction = clamped
            if (clamped > 0.02f) lastNonZeroVolume = clamped
        }
    }

    fun applyVolume(target: Float) {
        val clamped = target.coerceIn(0f, 1f)
        val applied = gestureController.setVolume(clamped)?.fraction?.coerceIn(0f, 1f) ?: clamped
        volumeFraction = applied
        if (applied > 0.02f) lastNonZeroVolume = applied
        onInteraction()
    }

    LiquidGlassCapsule(
        modifier = Modifier
            .height(44.dp)
            .width(164.dp),
        dragMotionEnabled = false,
        contentPadding = PaddingValues(start = 14.dp, end = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassSlider(
                value = volumeFraction,
                onValueChange = ::applyVolume,
                onValueChangeFinished = ::applyVolume,
                trackHeight = 5.dp,
                activeTrackHeight = 7.dp,
                touchHeight = 32.dp,
                showHandleAlways = false,
                semanticDescription = "${stringResource(Res.string.compose_player_volume)} level",
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    if (volumeFraction <= 0.02f) {
                        applyVolume(lastNonZeroVolume)
                    } else {
                        applyVolume(0f)
                    }
                },
                modifier = Modifier
                    .size(34.dp)
                    .colorOsFluidDragMotion(maxOffsetDp = 4f, pressScale = 0.90f, maxTiltDegrees = 2.5f),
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
internal fun PlayerBottomToolbar(
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    onZoomClick: () -> Unit,
    zoomExpanded: Boolean,
    videoZoomScale: Float,
    resizeMode: PlayerResizeMode,
    onSettingsClick: () -> Unit,
    settingsExpanded: Boolean,
    qualityLabel: String = "Default",
    qualityExpanded: Boolean = false,
    qualitySupported: Boolean = false,
    onQualityClick: (() -> Unit)? = null,
    onPartyClick: (() -> Unit)? = null,
    partyActive: Boolean = false,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoomActive = zoomExpanded || videoZoomScale > 1.01f || resizeMode != PlayerResizeMode.Fit
    LiquidGlassCapsule(
        modifier = modifier.height(44.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerCapsuleIconHitTarget(
                description = stringResource(Res.string.compose_player_subtitles),
                icon = Icons.Rounded.ClosedCaption,
                iconSize = 21.dp,
                onClick = {
                    onInteraction()
                    onSubtitleClick()
                },
            )
            PlayerCapsuleIconHitTarget(
                description = stringResource(Res.string.compose_player_audio),
                icon = Icons.Rounded.GraphicEq,
                iconSize = 20.dp,
                onClick = {
                    onInteraction()
                    onAudioClick()
                },
            )
            PlayerCapsuleIconHitTarget(
                description = "Zoom",
                icon = Icons.Rounded.ZoomIn,
                iconSize = 21.dp,
                tint = if (zoomActive) Color.White else Color.White.copy(alpha = 0.92f),
                onClick = {
                    onInteraction()
                    onZoomClick()
                },
            )
            if (onQualityClick != null) {
                PlayerQualityToolbarPill(
                    label = qualityLabel,
                    expanded = qualityExpanded,
                    supported = qualitySupported,
                    onClick = {
                        onInteraction()
                        onQualityClick()
                    },
                )
            }
            if (onPartyClick != null) {
                PlayerCapsuleIconHitTarget(
                    description = stringResource(Res.string.party_title),
                    icon = Icons.Rounded.Groups,
                    iconSize = 21.dp,
                    tint = if (partyActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.92f),
                    onClick = {
                        onInteraction()
                        onPartyClick()
                    },
                )
            }
            PlayerCapsuleIconHitTarget(
                description = stringResource(Res.string.compose_player_speed),
                icon = Icons.Rounded.Speed,
                iconSize = 20.dp,
                tint = if (settingsExpanded) Color.White else Color.White.copy(alpha = 0.92f),
                onClick = {
                    onInteraction()
                    onSettingsClick()
                },
            )
        }
    }
}

@Composable
private fun PlayerQualityToolbarPill(
    label: String,
    expanded: Boolean,
    supported: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = when {
        expanded -> Color.White
        supported -> Color.White.copy(alpha = 0.96f)
        else -> Color.White.copy(alpha = 0.78f)
    }
    Row(
        modifier = Modifier
            .height(32.dp)
            .colorOsFluidDragMotion(maxOffsetDp = 4f, pressScale = 0.92f, maxTiltDegrees = 2f)
            .clip(CircleShape)
            .background(if (expanded) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
            .border(
                0.75.dp,
                Color.White.copy(alpha = if (expanded) 0.34f else 0.14f),
                CircleShape,
            )
            .liquidTouch(role = Role.Button, onClick = onClick)
            .padding(horizontal = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.HighQuality,
            contentDescription = stringResource(Res.string.compose_player_video_quality),
            tint = contentColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.nuvioTypeScale.labelXs.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun QualityGlassMenu(
    visible: Boolean,
    qualities: List<VideoQualityOption>,
    isAutoQuality: Boolean,
    selectedQualityId: String?,
    currentVideoHeight: Int,
    onSelectQuality: (String?) -> Unit,
    onDismiss: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
    sleepTimerRemainingMinutes: Int? = null,
    onCycleSleepTimer: (() -> Unit)? = null,
    audioOnlyMode: Boolean = false,
    onToggleAudioOnlyMode: (() -> Unit)? = null,
) {
    val supported = qualities.size >= 2
    val accentColor = MaterialTheme.colorScheme.primary
    val autoBaseLabel = stringResource(Res.string.compose_player_quality_auto_adaptive)
    val autoDisplayLabel = if (currentVideoHeight > 0 && isAutoQuality) {
        "$autoBaseLabel · ${currentVideoHeight}p"
    } else {
        autoBaseLabel
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.92f),
        exit = fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.94f),
        modifier = modifier,
    ) {
        LiquidGlassCapsule(
            shape = RoundedCornerShape(22.dp),
            dragMotionEnabled = false,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.widthIn(min = 224.dp, max = 276.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.compose_player_video_quality),
                        style = MaterialTheme.nuvioTypeScale.labelSm.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.90f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(Res.string.compose_player_close),
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .liquidTouch{
                                onInteraction()
                                onDismiss()
                            },
                    )
                }

                if (supported) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        QualityOptionRow(
                            label = autoDisplayLabel,
                            selected = isAutoQuality || selectedQualityId == null,
                            accentColor = accentColor,
                            onClick = {
                                onInteraction()
                                onSelectQuality(null)
                                onDismiss()
                            },
                        )
                        qualities.forEach { option ->
                            val selected = !isAutoQuality && option.id == selectedQualityId
                            QualityOptionRow(
                                label = option.label,
                                selected = selected,
                                accentColor = accentColor,
                                onClick = {
                                    onInteraction()
                                    onSelectQuality(option.id)
                                    onDismiss()
                                },
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QualityOptionRow(
                            label = stringResource(Res.string.compose_player_quality_default),
                            selected = true,
                            accentColor = accentColor,
                            onClick = {
                                onInteraction()
                                onDismiss()
                            },
                        )
                        Text(
                            text = stringResource(Res.string.compose_player_quality_unsupported_note),
                            style = MaterialTheme.nuvioTypeScale.labelXs.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                            ),
                            color = Color.White.copy(alpha = 0.60f),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityOptionRow(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .liquidTouch(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 12.sp,
            ),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ZoomGlassMenu(
    visible: Boolean,
    resizeMode: PlayerResizeMode,
    videoZoomScale: Float,
    onResizeModeSelect: ((PlayerResizeMode) -> Unit)?,
    onResizeModeClick: () -> Unit,
    onVideoZoomScaleChange: ((Float) -> Unit)?,
    onDismiss: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
    sleepTimerRemainingMinutes: Int? = null,
    onCycleSleepTimer: (() -> Unit)? = null,
    audioOnlyMode: Boolean = false,
    onToggleAudioOnlyMode: (() -> Unit)? = null,
) {
    val zoomPresets = remember { listOf(1.0f, 1.15f, 1.25f, 1.5f, 1.75f, 2.0f) }
    val clampedScale = videoZoomScale.coerceIn(1.0f, 2.5f)
    val sliderFraction = ((clampedScale - 1.0f) / 1.5f).coerceIn(0f, 1f)
    val scaleLabel = "${formatZoomScale(clampedScale)}x"

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.92f),
        exit = fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.94f),
        modifier = modifier,
    ) {
        LiquidGlassCapsule(
            shape = RoundedCornerShape(22.dp),
            dragMotionEnabled = false,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.widthIn(min = 260.dp, max = 340.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Screen & Zoom",
                        style = MaterialTheme.nuvioTypeScale.labelSm.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = scaleLabel,
                            style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = Color.White,
                        )
                        if (clampedScale > 1.01f || resizeMode != PlayerResizeMode.Fit) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .liquidTouch{
                                        onInteraction()
                                        onVideoZoomScaleChange?.invoke(1.0f)
                                        if (onResizeModeSelect != null) {
                                            onResizeModeSelect(PlayerResizeMode.Fit)
                                        } else if (resizeMode != PlayerResizeMode.Fit) {
                                            onResizeModeClick()
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.nuvioTypeScale.labelXs.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                // Aspect / Resize Mode presets (Fit, Fill, Zoom)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PlayerResizeMode.entries.forEach { mode ->
                        val selected = resizeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else Color.White.copy(alpha = 0.10f))
                                .border(
                                    0.75.dp,
                                    Color.White.copy(alpha = if (selected) 0.9f else 0.18f),
                                    CircleShape,
                                )
                                .liquidTouch{
                                    onInteraction()
                                    if (onResizeModeSelect != null) {
                                        onResizeModeSelect(mode)
                                    } else {
                                        onResizeModeClick()
                                    }
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(mode.labelRes),
                                style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                ),
                                color = if (selected) Color.Black else Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Custom Zoom Scale slider (1.00x to 2.50x) with - / + fine controls
                if (onVideoZoomScaleChange != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .liquidTouch{
                                    onInteraction()
                                    onVideoZoomScaleChange((clampedScale - 0.05f).coerceIn(1.0f, 2.5f))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomOut,
                                contentDescription = "Zoom out",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LiquidGlassSlider(
                            value = sliderFraction,
                            onValueChange = { frac ->
                                onInteraction()
                                val target = 1.0f + frac.coerceIn(0f, 1f) * 1.5f
                                onVideoZoomScaleChange((target * 20f).roundToInt() / 20f)
                            },
                            trackHeight = 5.dp,
                            activeTrackHeight = 7.dp,
                            touchHeight = 30.dp,
                            showHandleAlways = true,
                            semanticDescription = "Custom zoom level",
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .liquidTouch{
                                    onInteraction()
                                    onVideoZoomScaleChange((clampedScale + 0.05f).coerceIn(1.0f, 2.5f))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = "Zoom in",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    // Quick custom zoom scale chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        zoomPresets.forEach { preset ->
                            val selected = abs(clampedScale - preset) < 0.025f
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White else Color.White.copy(alpha = 0.10f))
                                    .border(
                                        0.75.dp,
                                        Color.White.copy(alpha = if (selected) 0.9f else 0.18f),
                                        CircleShape,
                                    )
                                    .liquidTouch{
                                        onInteraction()
                                        onVideoZoomScaleChange(preset)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "${formatZoomScale(preset)}x",
                                    style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (selected) Color.Black else Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatZoomScale(scale: Float): String {
    val hundredths = (scale * 100f).roundToInt()
    val whole = hundredths / 100
    val frac = hundredths % 100
    return if (frac % 10 == 0) {
        "$whole.${frac / 10}"
    } else {
        "$whole.${frac.toString().padStart(2, '0')}"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaybackSettingsGlassMenu(
    visible: Boolean,
    playbackSnapshot: PlayerPlaybackSnapshot,
    resizeMode: PlayerResizeMode,
    isLocked: Boolean,
    partyActive: Boolean,
    onSpeedClick: () -> Unit,
    onSpeedSelect: ((Float) -> Unit)?,
    onResizeModeClick: () -> Unit,
    onSourcesClick: (() -> Unit)?,
    onSwitchEngineClick: (() -> Unit)?,
    onPartyClick: (() -> Unit)?,
    onLockToggle: () -> Unit,
    onVideoSettingsClick: (() -> Unit)?,
    onDismiss: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
    sleepTimerRemainingMinutes: Int? = null,
    onCycleSleepTimer: (() -> Unit)? = null,
    audioOnlyMode: Boolean = false,
    onToggleAudioOnlyMode: (() -> Unit)? = null,
) {
    val appearance = LocalAppearanceSettings.current
    val speeds = remember { listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.92f),
        exit = fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.94f),
        modifier = modifier,
    ) {
        LiquidGlassCapsule(
            shape = RoundedCornerShape(22.dp),
            dragMotionEnabled = false,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.widthIn(min = 240.dp, max = 330.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(Res.string.compose_player_speed),
                    style = MaterialTheme.nuvioTypeScale.labelSm.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.78f),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    speeds.forEach { speed ->
                        val selected = abs(playbackSnapshot.playbackSpeed - speed) < 0.02f
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) Color.White else Color.White.copy(alpha = 0.10f),
                                )
                                .border(
                                    0.75.dp,
                                    Color.White.copy(alpha = if (selected) 0.9f else 0.18f),
                                    CircleShape,
                                )
                                .liquidTouch{
                                    onInteraction()
                                    if (onSpeedSelect != null) {
                                        onSpeedSelect(speed)
                                    } else {
                                        onSpeedClick()
                                    }
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = formatPlaybackSpeedLabel(speed),
                                style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                ),
                                color = if (selected) Color.Black else Color.White,
                            )
                        }
                    }
                }

                // Real NavPlay playback & quality options
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaybackSettingsMenuRow(
                        icon = Icons.Rounded.AspectRatio,
                        label = stringResource(resizeMode.labelRes),
                        onClick = {
                            onInteraction()
                            onResizeModeClick()
                        },
                    )
                    if (onSourcesClick != null) {
                        PlaybackSettingsMenuRow(
                            icon = Icons.Rounded.Dns,
                            label = stringResource(Res.string.compose_player_sources),
                            onClick = {
                                onInteraction()
                                onDismiss()
                                onSourcesClick()
                            },
                        )
                    }
                    if (onSwitchEngineClick != null) {
                        PlaybackSettingsMenuRow(
                            icon = Icons.Rounded.SwapHoriz,
                            label = stringResource(Res.string.cd_switch_player_engine),
                            onClick = {
                                onInteraction()
                                onDismiss()
                                onSwitchEngineClick()
                            },
                        )
                    }
                    if (onPartyClick != null) {
                        PlaybackSettingsMenuRow(
                            icon = Icons.Rounded.Groups,
                            label = stringResource(Res.string.party_title),
                            highlighted = partyActive,
                            onClick = {
                                onInteraction()
                                onDismiss()
                                onPartyClick()
                            },
                        )
                    }
                    if (appearance.playerShowLockButton) {
                        PlaybackSettingsMenuRow(
                            icon = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            label = stringResource(
                                if (isLocked) Res.string.compose_player_unlock_controls else Res.string.compose_player_lock_controls,
                            ),
                            onClick = {
                                onInteraction()
                                onDismiss()
                                onLockToggle()
                            },
                        )
                    }
                    if (onVideoSettingsClick != null) {
                        PlaybackSettingsMenuRow(
                            icon = Icons.Rounded.Tune,
                            label = stringResource(Res.string.player_action_video_settings),
                            onClick = {
                                onInteraction()
                                onDismiss()
                                onVideoSettingsClick()
                            },
                        )
                    }
                    if (onCycleSleepTimer != null) {
                        val timerLabel = sleepTimerRemainingMinutes?.let { "Sleep Timer: ${it}m" } ?: "Sleep Timer: Off"
                        PlaybackSettingsMenuRow(
                            icon = Icons.Rounded.Timer,
                            label = timerLabel,
                            highlighted = sleepTimerRemainingMinutes != null,
                            onClick = {
                                onInteraction()
                                onCycleSleepTimer()
                            },
                        )
                    }
                    if (onToggleAudioOnlyMode != null) {
                        PlaybackSettingsMenuRow(
                            icon = Icons.Rounded.GraphicEq,
                            label = if (audioOnlyMode) "Audio-Only Mode: On" else "Audio-Only Mode: Off",
                            highlighted = audioOnlyMode,
                            onClick = {
                                onInteraction()
                                onDismiss()
                                onToggleAudioOnlyMode()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackSettingsMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (highlighted) 0.16f else 0.06f))
            .liquidTouch(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class PlayerActionCapsuleSpec(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val active: Boolean = false,
)

@Composable
internal fun PlayerBottomActionCapsules(
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    showRemainingTime: Boolean,
    onRuntimeClick: () -> Unit,
    metrics: PlayerLayoutMetrics,
    onStreamInfoClick: () -> Unit,
    onSourcesClick: (() -> Unit)?,
    onEpisodesClick: (() -> Unit)?,
    onChaptersClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onSubmitIntroClick: (() -> Unit)?,
    onPartyClick: (() -> Unit)? = null,
    partyActive: Boolean = false,
    onInteraction: () -> Unit,
) {
    val infoLabel = stringResource(Res.string.cd_stream_info)
    val sourcesLabel = stringResource(Res.string.compose_player_sources)
    val episodesLabel = stringResource(Res.string.compose_player_episodes)
    val chaptersLabel = stringResource(Res.string.compose_player_chapters)
    val nextLabel = stringResource(Res.string.player_next_episode)
    val partyLabel = stringResource(Res.string.party_title)
    val introLabel = stringResource(Res.string.submit_intro_action)

    val actionCapsules = buildList {
        add(PlayerActionCapsuleSpec(label = infoLabel, onClick = onStreamInfoClick))
        onSourcesClick?.let { add(PlayerActionCapsuleSpec(label = sourcesLabel, onClick = it)) }
        onEpisodesClick?.let { add(PlayerActionCapsuleSpec(label = episodesLabel, onClick = it)) }
        onChaptersClick?.let { add(PlayerActionCapsuleSpec(label = chaptersLabel, onClick = it)) }
        onNextEpisodeClick?.let { add(PlayerActionCapsuleSpec(label = nextLabel, onClick = it)) }
        onPartyClick?.let {
            add(
                PlayerActionCapsuleSpec(
                    label = partyLabel,
                    onClick = it,
                    icon = Icons.Rounded.Groups,
                    active = partyActive,
                ),
            )
        }
        onSubmitIntroClick?.let { add(PlayerActionCapsuleSpec(label = introLabel, onClick = it)) }
    }
    val scrollState = rememberScrollState()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PlayerTimelineContentInset, vertical = 4.dp),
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
                actionCapsules.forEach { item ->
                    val contentColor = if (item.active) MaterialTheme.colorScheme.primary else Color.White
                    LiquidGlassCapsule(
                        modifier = Modifier.height(36.dp),
                        onClick = {
                            onInteraction()
                            item.onClick()
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (item.icon != null) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                ),
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            LiquidGlassCapsule(
                modifier = Modifier.height(36.dp),
                onClick = {
                    onRuntimeClick()
                    onInteraction()
                },
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text(
                    text = formatPlaybackRuntime(displayedPositionMs, playbackSnapshot.durationMs, showRemainingTime),
                    style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                        fontSize = metrics.timeSize,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 1,
                )
            }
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
            painter = appIconPainter(AppIconResource.PlayerSubtitles),
        ),
        PlayerControlAction(
            stringResource(Res.string.compose_player_audio), onAudioClick,
            painter = appIconPainter(AppIconResource.PlayerAudioFilled),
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
                painter = appIconPainter(AppIconResource.PlayerSource),
            )
        },
        onEpisodesClick?.let {
            PlayerControlAction(
                stringResource(Res.string.compose_player_episodes), it,
                painter = appIconPainter(AppIconResource.PlayerEpisodes),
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
            painter = appIconPainter(AppIconResource.PlayerAspectRatio),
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
