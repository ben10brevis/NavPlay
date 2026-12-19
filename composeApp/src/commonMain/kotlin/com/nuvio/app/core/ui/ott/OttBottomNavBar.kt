package com.nuvio.app.core.ui.ott

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.FloatingNavigationItem
import org.jetbrains.compose.resources.painterResource

/**
 * JioHotstar-inspired docked bottom navigation bar with a curved top arch
 * and an animated sapphire-cyan luminous glow peak tracking beneath the active tab.
 */
@Composable
internal fun OttCurvedBottomNavBar(
    items: List<FloatingNavigationItem>,
    showLabels: Boolean = true,
    glowEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val rawSelectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val visualSelectedIndex = if (isRtl) (items.lastIndex - rawSelectedIndex) else rawSelectedIndex
    val targetFraction = (visualSelectedIndex + 0.5f) / items.size.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f),
        label = "ottBottomNavGlowX",
    )

    Box(modifier = modifier.fillMaxWidth()) {
        // Subtle fade above the curved lip so scrolling content tucks cleanly behind
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            NavPlayOttColors.NavBarBackground.copy(alpha = 0.55f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        ) {
            OttBottomNavCurveBackdrop(
                activeFraction = if (glowEnabled) animatedFraction else 0.5f,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = navBottom + 6.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                items.forEach { item ->
                    OttBottomNavTabItem(
                        item = item,
                        showLabel = showLabels,
                        glowEnabled = glowEnabled,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            item.onClick()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun OttBottomNavTabItem(
    item: FloatingNavigationItem,
    showLabel: Boolean,
    glowEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint by animateColorAsState(
        targetValue = if (item.selected) Color.White else NavPlayOttColors.TextMuted,
        animationSpec = tween(180),
        label = "ottNavTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (item.selected) 1.08f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "ottNavIconScale",
    )

    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .then(
                    if (item.selected && glowEnabled) {
                        Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(
                                    NavPlayOttColors.BrandBlue.copy(alpha = 0.34f),
                                    Color.Transparent,
                                ),
                            ),
                            CircleShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
            contentAlignment = Alignment.Center,
        ) {
            val customContent = item.content
            when {
                customContent != null -> customContent(onClick)
                item.icon != null -> Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = tint,
                    modifier = Modifier.size(23.dp),
                )
                item.drawable != null -> Icon(
                    painter = painterResource(item.drawable),
                    contentDescription = item.label,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = item.label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                color = if (item.selected) Color.White else NavPlayOttColors.TextMuted.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
