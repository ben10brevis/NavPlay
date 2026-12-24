package com.nuvio.app.core.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

@Immutable
data class GlassNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    collapsed: Boolean = false,
    onBack: (() -> Unit)? = null,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val tokens = MaterialTheme.nuvio
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val barHorizontalPad by animateDpAsState(
        targetValue = if (collapsed) 28.dp else 14.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "glassTopBarPad",
    )
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = barHorizontalPad)
            .padding(top = statusTop + 6.dp),
        hazeState = hazeState,
        useBackdropBlur = hazeState != null,
        shape = CircleShape,
        tintAlpha = 0.66f,
        elevation = 12.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onBack != null) {
                GlassIconButton(
                    onClick = onBack,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    size = 38.dp,
                    iconSize = 18.dp,
                    hazeState = null,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = actions,
            )
        }
    }
}

@Composable
fun GlassBottomBar(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    shape: RoundedCornerShape = RoundedCornerShape(30.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = navBottom + 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            hazeState = hazeState,
            useBackdropBlur = hazeState != null,
            shape = shape,
            tintAlpha = 0.58f,
            elevation = 16.dp,
            contentPadding = contentPadding,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                content = content,
            )
        }
    }
}

@Composable
fun GlassNavigationBar(
    items: List<GlassNavItem>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    compact: Boolean = false,
) {
    if (items.isEmpty()) return
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val appearance = LocalAppearanceSettings.current
    val haptics = LocalHapticFeedback.current
    val showLabels = appearance.showNavBarLabels && !compact
    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val barHeight: Dp = if (showLabels) 62.dp else 52.dp

    GlassBottomBar(
        modifier = modifier,
        hazeState = hazeState,
        shape = RoundedCornerShape(32.dp),
        contentPadding = PaddingValues(6.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
        ) {
            val slotWidth = maxWidth / items.size
            val targetOffset = slotWidth * selectedIndex
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = anim.tabMorphSpring(),
                label = "glassNavMorphOffset",
            )
            val isLensTravelling = kotlin.math.abs((indicatorOffset - targetOffset).value) > 2f
            val lensSwell by animateFloatAsState(
                targetValue = if (isLensTravelling) 1f else 0f,
                animationSpec = anim.liquidSquishSpring(),
                label = "glassNavLensSwell",
            )

            // Morphing liquid glass pill indicator (swells into a clear lens while sliding)
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .padding(2.dp)
                    .graphicsLayer {
                        scaleX = 1f + 0.06f * lensSwell
                        scaleY = 1f + 0.08f * lensSwell
                    }
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                tokens.colors.accent.copy(alpha = 0.28f - 0.08f * lensSwell),
                                tokens.colors.accentStrong.copy(alpha = 0.22f - 0.06f * lensSwell),
                            ),
                        ),
                    )
                    .border(
                        BorderStroke(
                            (0.75f + 0.45f * lensSwell).dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.35f + 0.30f * lensSwell),
                                    tokens.colors.accentStrong.copy(alpha = 0.16f + 0.18f * lensSwell),
                                ),
                            ),
                        ),
                        shape = RoundedCornerShape(26.dp),
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEach { item ->
                    val tint by animateColorAsState(
                        targetValue = if (item.selected) tokens.colors.textPrimary else tokens.colors.textMuted,
                        animationSpec = anim.fadeTween(),
                        label = "glassNavItemTint",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (item.selected) 1.08f else 1f,
                        animationSpec = anim.pressSpring(),
                        label = "glassNavItemScale",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .liquidTouch(onClick = {
                                    if (anim.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    item.onClick()
                                }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(if (showLabels) 21.dp else 23.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        if (showLabels) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint,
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
