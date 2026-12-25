package com.nuvio.app.features.details.components
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.AppIconResource
import com.nuvio.app.core.ui.appIconPainter
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.backdropControlColor
import com.nuvio.app.core.ui.glass.GlassMaterialMode
import com.nuvio.app.core.ui.glass.GlassSurface
import com.nuvio.app.core.ui.glass.LocalNavPlayHazeState
import com.nuvio.app.core.ui.glass.TrueLiquidGlassSurface
import com.nuvio.app.core.ui.glass.liquidGlassInteractive
import com.nuvio.app.core.ui.nuvio
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_play
import nuvio.composeapp.generated.resources.details_actions_menu_label
import nuvio.composeapp.generated.resources.hero_add_to_library
import nuvio.composeapp.generated.resources.hero_mark_unwatched
import nuvio.composeapp.generated.resources.hero_mark_watched
import nuvio.composeapp.generated.resources.hero_remove_from_library
import nuvio.composeapp.generated.resources.playback_unavailable
import nuvio.composeapp.generated.resources.random_episode_title
import nuvio.composeapp.generated.resources.shuffle_stop
import org.jetbrains.compose.resources.stringResource

data class DetailSecondaryAction(
    val label: String,
    val icon: ImageVector,
    val isActive: Boolean = false,
    val onClick: () -> Unit = {},
    val onLongClick: (() -> Unit)? = null,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailActionButtons(
    modifier: Modifier = Modifier,
    playLabel: String = stringResource(Res.string.action_play),
    playEnabled: Boolean = true,
    pinnedAction: DetailSecondaryAction? = null,
    secondaryActions: List<DetailSecondaryAction> = emptyList(),
    actionsMenuLabel: String = stringResource(Res.string.details_actions_menu_label),
    isTablet: Boolean = false,
    onPlayClick: () -> Unit = {},
    onPlayLongClick: (() -> Unit)? = null,
) {
    val playPainter = appIconPainter(AppIconResource.PlayerPlay)
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && !appearance.reduceTransparency
    val hazeState = LocalNavPlayHazeState.current
    val accentColor = appearance.liquidGlass.resolvedNavbarAccentColor(
        com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue,
    )
    val buttonHeight = if (isTablet) 54.dp else 50.dp
    val playShape = CircleShape
    val actionTileShape = RoundedCornerShape(16.dp)
    val hapticFeedback = LocalHapticFeedback.current
    val allActions = buildList {
        if (pinnedAction != null) add(pinnedAction)
        addAll(secondaryActions)
    }

    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .widthIn(max = if (isTablet) 520.dp else 460.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Luminous optical glass Watch Now / Play pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(buttonHeight)
                .liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 0.97f, maxTiltDegrees = 1.5f)
                .clip(playShape)
                .background(
                    brush = if (playEnabled) {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (useGlass) 0.95f else 1f),
                                Color(0xFFEAF0FA).copy(alpha = if (useGlass) 0.88f else 0.96f),
                            ),
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.10f),
                                Color.White.copy(alpha = 0.06f),
                            ),
                        )
                    },
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (playEnabled) 0.95f else 0.24f),
                            Color.White.copy(alpha = if (playEnabled) 0.45f else 0.08f),
                        ),
                    ),
                    shape = playShape,
                )
                .liquidTouch(enabled = playEnabled, onClick = onPlayClick, onLongClick = onPlayLongClick, role = Role.Button),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Icon(
                    painter = playPainter,
                    contentDescription = null,
                    tint = if (playEnabled) Color(0xFF08090D) else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(if (isTablet) 20.dp else 18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = playLabel,
                    color = if (playEnabled) Color(0xFF08090D) else Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Liquid glass action tiles row
        if (allActions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                allActions.forEach { action ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 0.94f, maxTiltDegrees = 2f)
                            .clip(actionTileShape)
                            .then(
                                if (!useGlass) {
                                    Modifier.background(
                                        if (action.isActive) accentColor.copy(alpha = 0.16f)
                                        else com.nuvio.app.core.ui.ott.NavPlayOttColors.Card,
                                        actionTileShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .liquidTouch(
                                onClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    action.onClick()
                                },
                                onLongClick = action.onLongClick?.let { lc ->
                                    {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        lc()
                                    }
                                },
                                role = Role.Button,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (useGlass) {
                            TrueLiquidGlassSurface(
                                modifier = Modifier.matchParentSize(),
                                shape = actionTileShape,
                                hazeState = hazeState,
                                tintAlpha = if (action.isActive) 0.46f else 0.34f,
                                glowStrength = if (action.isActive) 1.0f else 0.80f,
                                cornerRadius = 16.dp,
                                material = GlassMaterialMode.CLEAR,
                            )
                        }
                        androidx.compose.foundation.layout.Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = if (action.isActive) accentColor else Color.White.copy(alpha = 0.94f),
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = action.label,
                                color = if (action.isActive) accentColor else Color.White.copy(alpha = 0.82f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailActions(
    playLabel: String,
    playEnabled: Boolean,
    isSaved: Boolean,
    isWatched: Boolean,
    isTablet: Boolean,
    shuffleEnabled: Boolean,
    onPlayClick: () -> Unit,
    onPlayLongClick: (() -> Unit)?,
    onShuffleClick: (() -> Unit)?,
    onWatchedClick: () -> Unit,
    onSaveClick: () -> Unit,
    onSaveLongClick: (() -> Unit)?,
    onDownloadClick: (() -> Unit)? = null,
    onRateClick: (() -> Unit)? = null,
    userRatingLabel: String? = null,
    onTrailerClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
) {
    val shuffleAction = onShuffleClick?.let { onClick ->
        DetailSecondaryAction(
            label = stringResource(if (shuffleEnabled) Res.string.shuffle_stop else Res.string.random_episode_title),
            icon = Icons.Default.Shuffle,
            isActive = shuffleEnabled,
            onClick = onClick,
        )
    }
    val saveAction = DetailSecondaryAction(
        label = stringResource(if (isSaved) Res.string.hero_remove_from_library else Res.string.hero_add_to_library),
        icon = if (isSaved) Icons.Default.Check else Icons.Default.Add,
        isActive = isSaved,
        onClick = onSaveClick,
        onLongClick = onSaveLongClick,
    )
    androidx.compose.foundation.layout.Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DetailActionButtons(
            playLabel = if (playEnabled) playLabel else stringResource(Res.string.playback_unavailable),
            playEnabled = playEnabled,
            pinnedAction = if (shuffleEnabled && shuffleAction != null) shuffleAction else saveAction,
            secondaryActions = buildList {
                if (!shuffleEnabled) shuffleAction?.let(::add)
                if (shuffleEnabled) add(saveAction)
                onDownloadClick?.let { download ->
                    add(
                        DetailSecondaryAction(
                            label = "Download",
                            icon = Icons.Rounded.Download,
                            onClick = download,
                        ),
                    )
                }
                add(
                    DetailSecondaryAction(
                        label = stringResource(if (isWatched) Res.string.hero_mark_unwatched else Res.string.hero_mark_watched),
                        icon = if (isWatched) Icons.Default.CheckCircle else Icons.Default.CheckCircleOutline,
                        isActive = isWatched,
                        onClick = onWatchedClick,
                    ),
                )
            },
            isTablet = isTablet,
            onPlayClick = onPlayClick,
            onPlayLongClick = onPlayLongClick,
        )

        val quickOptions = buildList {
            onRateClick?.let { rate ->
                add(
                    DetailSecondaryAction(
                        label = userRatingLabel ?: "Rate",
                        icon = if (userRatingLabel != null) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        isActive = userRatingLabel != null,
                        onClick = rate,
                    ),
                )
            }
            onTrailerClick?.let { trailer ->
                add(
                    DetailSecondaryAction(
                        label = "Trailer",
                        icon = Icons.Rounded.Movie,
                        onClick = trailer,
                    ),
                )
            }
            onShareClick?.let { share ->
                add(
                    DetailSecondaryAction(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        onClick = share,
                    ),
                )
            }
        }
        if (quickOptions.isNotEmpty()) {
            DetailQuickGlassChipsRow(
                options = quickOptions,
                isTablet = isTablet,
            )
        }
    }
}

@Composable
private fun DetailQuickGlassChipsRow(
    options: List<DetailSecondaryAction>,
    isTablet: Boolean,
) {
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && !appearance.reduceTransparency
    val hazeState = LocalNavPlayHazeState.current
    val accentColor = appearance.liquidGlass.resolvedNavbarAccentColor(
        com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue,
    )
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .widthIn(max = if (isTablet) 520.dp else 460.dp)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            Box(
                modifier = Modifier
                    .liquidGlassInteractive(maxOffsetDp = 3f, pressScale = 0.94f, maxTiltDegrees = 1.5f)
                    .clip(CircleShape)
                    .then(
                        if (!useGlass) {
                            Modifier
                                .background(Color.White.copy(alpha = 0.08f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .liquidTouch(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            option.onClick()
                        },
                        role = Role.Button,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (useGlass) {
                    TrueLiquidGlassSurface(
                        modifier = Modifier.matchParentSize(),
                        shape = CircleShape,
                        hazeState = hazeState,
                        tintAlpha = if (option.isActive) 0.44f else 0.30f,
                        glowStrength = 0.85f,
                        material = GlassMaterialMode.CLEAR,
                    )
                }
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = option.label,
                        tint = if (option.isActive) accentColor else Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = option.label,
                        color = if (option.isActive) accentColor else Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailIconAction(
    label: String,
    icon: ImageVector,
    active: Boolean,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp,
    onLongClick: (() -> Unit)? = null,
) {
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && !appearance.reduceTransparency
    val hazeState = LocalNavPlayHazeState.current
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                alpha = progress
                scaleX = 0.86f + (0.14f * progress)
                scaleY = 0.86f + (0.14f * progress)
            }
            .liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 0.90f, maxTiltDegrees = 2f)
            .clip(CircleShape)
            .then(
                if (active) {
                    Modifier.background(MaterialTheme.colorScheme.onBackground, CircleShape)
                } else if (!useGlass) {
                    Modifier.background(
                        backdropControlColor(MaterialTheme.colorScheme.surfaceVariant),
                        CircleShape,
                    )
                } else {
                    Modifier
                },
            )
            .liquidTouch(onClick = onClick, onLongClick = onLongClick, role = Role.Button),
        contentAlignment = Alignment.Center,
    ) {
        if (useGlass && !active) {
            TrueLiquidGlassSurface(
                modifier = Modifier.matchParentSize(),
                shape = CircleShape,
                hazeState = hazeState,
                tintAlpha = 0.44f,
                glowStrength = 1.0f,
                material = GlassMaterialMode.CLEAR,
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) MaterialTheme.colorScheme.background else Color.White,
            modifier = Modifier.size(21.dp),
        )
    }
}
