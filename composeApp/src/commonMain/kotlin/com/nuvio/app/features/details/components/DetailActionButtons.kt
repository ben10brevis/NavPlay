package com.nuvio.app.features.details.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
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
    val buttonHeight = if (isTablet) 52.dp else 48.dp
    val playShape = RoundedCornerShape(10.dp)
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
        // High-contrast crisp solid white OTT Watch Now / Play button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(buttonHeight)
                .clip(playShape)
                .background(
                    if (playEnabled) Color.White else com.nuvio.app.core.ui.ott.NavPlayOttColors.Elevated,
                )
                .combinedClickable(
                    enabled = playEnabled,
                    onClick = onPlayClick,
                    onLongClick = onPlayLongClick,
                    role = Role.Button,
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = playPainter,
                contentDescription = null,
                tint = if (playEnabled) Color(0xFF08090D) else com.nuvio.app.core.ui.ott.NavPlayOttColors.TextMuted,
                modifier = Modifier.size(if (isTablet) 20.dp else 18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = playLabel,
                color = if (playEnabled) Color(0xFF08090D) else com.nuvio.app.core.ui.ott.NavPlayOttColors.TextMuted,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Directly visible clean JioHotstar-style labeled action row (Watchlist / Shuffle / Watched)
        if (allActions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                allActions.forEach { action ->
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(com.nuvio.app.core.ui.ott.NavPlayOttColors.Card)
                            .combinedClickable(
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
                            )
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = action.label,
                            tint = if (action.isActive) {
                                com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = action.label,
                            color = if (action.isActive) {
                                com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan
                            } else {
                                com.nuvio.app.core.ui.ott.NavPlayOttColors.TextSecondary
                            },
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
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                role = Role.Button,
            ),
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
