package com.nuvio.app.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val labelFraction by animateFloatAsState(
        targetValue = scrollState?.labelVisibility ?: 1f,
        animationSpec = tween(
            durationMillis = NuvioTokens.Motion.sheetEnterMillis,
            easing = NuvioTokens.Motion.standard,
        ),
        label = "desktop_nav_label_fraction",
    )
    val baseHeight = if (compactSize) 48.dp else 50.dp
    val expandedExtra = if (compactSize) 6.dp else 14.dp
    val barHeight = baseHeight + expandedExtra * labelFraction
    val barMaxWidth = (460.dp + 100.dp * labelFraction)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .graphicsLayer {
                translationY = 4.dp.toPx() * (1f - labelFraction)
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = barMaxWidth)
                .height(barHeight),
            shape = RoundedCornerShape(32.dp),
            color = Color(0xCC111622),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val tint = if (item.selected) Color.White else Color.White.copy(alpha = 0.65f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = item.onClick)
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides tint) {
                            val itemContent = item.content
                            if (itemContent != null) {
                                itemContent(item.onClick)
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    when {
                                        item.icon != null -> Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                            tint = tint,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        item.drawable != null -> Icon(
                                            painter = painterResource(item.drawable),
                                            contentDescription = item.label,
                                            tint = tint,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(14.dp * labelFraction)
                                            .clipToBounds()
                                            .alpha(labelFraction),
                                    ) {
                                        Text(text = item.label, color = tint, fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
