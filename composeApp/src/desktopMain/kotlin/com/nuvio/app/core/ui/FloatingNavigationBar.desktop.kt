package com.nuvio.app.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.glass.GlassSurface
import com.nuvio.app.core.ui.glass.colorOsFluidDragMotion
import dev.chrisbanes.haze.HazeState
import org.jetbrains.compose.resources.painterResource

internal actual val floatingNavigationGlowSupported: Boolean = true

@Composable
internal actual fun FloatingNavigationBar(
    items: List<FloatingNavigationItem>,
    modifier: Modifier,
    scrollState: NuvioNavBarScrollState?,
    hazeState: HazeState?,
    contentPadding: PaddingValues,
    compactSize: Boolean,
    glowEnabled: Boolean,
) {
    if (items.isEmpty()) return
    val anim = LocalAnimationTokens.current
    val appearance = LocalAppearanceSettings.current
    val tokens = MaterialTheme.nuvio
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f

    val rawLabelFraction by animateFloatAsState(
        targetValue = scrollState?.labelVisibility ?: 1f,
        animationSpec = anim.iosSpring(),
        label = "desktop_nav_label_fraction",
    )
    val labelFraction = rawLabelFraction.coerceIn(0f, 1f)
    val baseHeight = if (compactSize) 48.dp else 52.dp
    val expandedExtra = if (compactSize) 6.dp else 14.dp
    val barHeight = baseHeight + expandedExtra * labelFraction
    val barMaxWidth = (440.dp + 100.dp * labelFraction) * appearance.navBarWidthFraction.coerceIn(0.72f, 1f)

    val detachedItem = if (appearance.navBarDynamicIslandEnabled && !compactSize && items.size >= 2) {
        items.firstOrNull { it.isSearch }
    } else {
        null
    }
    val mainItems = if (detachedItem != null) items.filterNot { it === detachedItem } else items
    val selectedMainIndex = mainItems.indexOfFirst { it.selected }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .graphicsLayer {
                translationY = 4.dp.toPx() * (1f - labelFraction)
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = barMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .colorOsFluidDragMotion(maxOffsetDp = 4f, pressScale = 0.99f, maxTiltDegrees = 1f),
                hazeState = null,
                useBackdropBlur = false,
                shape = CircleShape,
                tintAlpha = if (isLight) 0.88f else 0.78f,
                contentPadding = PaddingValues(4.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val slotWidth = maxWidth / mainItems.size.coerceAtLeast(1)
                    if (selectedMainIndex >= 0) {
                        val indicatorOffset by animateDpAsState(
                            targetValue = slotWidth * selectedMainIndex,
                            animationSpec = anim.tabMorphSpring(),
                            label = "desktopNavPillOffset",
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = indicatorOffset)
                                .width(slotWidth)
                                .fillMaxHeight()
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        if (isLight) {
                                            listOf(
                                                tokens.colors.accent.copy(alpha = 0.16f),
                                                tokens.colors.accentStrong.copy(alpha = 0.12f),
                                            )
                                        } else {
                                            listOf(
                                                Color.White.copy(alpha = 0.15f),
                                                tokens.colors.accent.copy(alpha = 0.22f),
                                            )
                                        },
                                    ),
                                )
                                .border(
                                    BorderStroke(
                                        0.75.dp,
                                        Color.White.copy(alpha = if (isLight) 0.7f else 0.24f),
                                    ),
                                    CircleShape,
                                ),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        mainItems.forEach { item ->
                            DesktopIosNavItem(
                                item = item,
                                labelFraction = labelFraction,
                                isLight = isLight,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }

            if (detachedItem != null) {
                val orbSelected = detachedItem.selected
                GlassSurface(
                    modifier = Modifier
                        .size(barHeight)
                        .colorOsFluidDragMotion(maxOffsetDp = 5f, pressScale = 0.92f, maxTiltDegrees = 2f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = detachedItem.onClick,
                        ),
                    hazeState = null,
                    useBackdropBlur = false,
                    shape = CircleShape,
                    tintColor = if (orbSelected) tokens.colors.accent else if (isLight) Color(0xFFFCFDFF) else Color(0xFF0E1320),
                    tintAlpha = if (orbSelected) 0.85f else if (isLight) 0.88f else 0.78f,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val tint = if (orbSelected) {
                            Color.White
                        } else if (isLight) {
                            tokens.colors.textPrimary
                        } else {
                            Color.White.copy(alpha = 0.86f)
                        }
                        when {
                            detachedItem.icon != null -> Icon(
                                imageVector = detachedItem.icon,
                                contentDescription = detachedItem.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                            detachedItem.drawable != null -> Icon(
                                painter = painterResource(detachedItem.drawable),
                                contentDescription = detachedItem.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopIosNavItem(
    item: FloatingNavigationItem,
    labelFraction: Float,
    isLight: Boolean,
    modifier: Modifier = Modifier,
) {
    val anim = LocalAnimationTokens.current
    val tokens = MaterialTheme.nuvio
    val targetTint = when {
        item.selected && isLight -> tokens.colors.accent
        item.selected -> Color.White
        isLight -> tokens.colors.textSecondary
        else -> Color.White.copy(alpha = 0.68f)
    }
    val tint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = anim.fadeTween(),
        label = "desktopNavTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (item.selected) 1.08f else 1f,
        animationSpec = anim.iosBouncySpring(),
        label = "desktopNavScale",
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = item.onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides tint) {
            val itemContent = item.content
            if (itemContent != null) {
                itemContent(item.onClick)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val iconMod = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                    when {
                        item.icon != null -> Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = iconMod,
                        )
                        item.drawable != null -> Icon(
                            painter = painterResource(item.drawable),
                            contentDescription = item.label,
                            tint = tint,
                            modifier = iconMod,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(13.dp * labelFraction)
                            .clipToBounds()
                            .alpha(labelFraction),
                    ) {
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
