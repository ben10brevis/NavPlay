package com.nuvio.tv.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Android TV equivalent of `Modifier.liquidTouch`:
 * Renders the iOS 27 Liquid Glass radial glow and chromatic cyan-to-violet rim
 * on focus instead of touch, with a soft spring scale overshoot.
 */
fun Modifier.liquidFocusGlow(
    accent: Color = Color(0xFF00C2FF),
    secondaryAccent: Color = Color(0xFF7A3CFF),
    cornerRadius: Dp = 20.dp,
    focusScale: Float = 1.045f,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 360f),
        label = "tvLiquidFocusScale",
    )
    val glow by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 320f),
        label = "tvLiquidFocusGlow",
    )

    this
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
        .focusable()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (glow > 0.01f) {
                val r = cornerRadius.toPx()
                // Soft inner radial wash
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f * glow),
                            accent.copy(alpha = 0.16f * glow),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.15f),
                        radius = size.maxDimension * 0.9f,
                    ),
                )
                // Chromatic cyan-to-violet focus rim
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.65f * glow),
                            accent.copy(alpha = 0.85f * glow),
                            secondaryAccent.copy(alpha = 0.72f * glow),
                        ),
                    ),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
}
