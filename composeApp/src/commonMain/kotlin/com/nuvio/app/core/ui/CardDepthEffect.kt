package com.nuvio.app.core.ui

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp

val LocalCardDepthStyle = staticCompositionLocalOf { CardDepthStyleUiState() }

@Composable
fun rememberCardDepthStyleUiState(): CardDepthStyleUiState = LocalCardDepthStyle.current

@Composable
fun Modifier.nuvioCardDepth(
    shape: Shape,
    surface: NuvioCardDepthSurface,
    fallbackBorderAlpha: Float = 0f,
): Modifier {
    val state = LocalCardDepthStyle.current
    if (!state.isEnabledFor(surface)) {
        return if (fallbackBorderAlpha > 0f) {
            border(
                width = 1.dp,
                color = Color.White.copy(alpha = fallbackBorderAlpha),
                shape = shape,
            )
        } else {
            this
        }
    }

    return cardDepthVisual(
        shape = shape,
        edgeStrength = state.edgeStrength.toFloat(),
        sheenStrength = state.sheenStrength.toFloat(),
        edgeCoverage = state.edgeCoverage.toFloat(),
    )
}

fun Modifier.cardDepthVisual(
    shape: Shape,
    edgeStrength: Float,
    sheenStrength: Float,
    edgeCoverage: Float = DefaultCardDepthEdgeCoverage.toFloat(),
): Modifier {
    val edgeTop = edgeStrength.coerceIn(0f, 100f) / 100f
    val sheen = sheenStrength.coerceIn(0f, 100f) / 100f
    val coverage = edgeCoverage.coerceIn(0f, 100f) / 100f

    if (edgeTop <= 0f && sheen <= 0f) return this

    return drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val shapePath = if (sheen > 0f) outline.toPath() else null
        val edgeStrokePx = 1.dp.toPx()
        val edgeBrush = if (edgeTop > 0f) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = edgeTop),
                    Color.White.copy(alpha = edgeTop * (0.33f + 0.67f * coverage)),
                    Color.White.copy(alpha = edgeTop * coverage),
                ),
            )
        } else {
            null
        }
        val sheenHeight = if (sheen > 0f) size.height * 0.22f else 0f
        val sheenBrush = if (sheen > 0f && sheenHeight > 0f) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = sheen),
                    Color.Transparent,
                ),
                startY = 0f,
                endY = sheenHeight,
            )
        } else {
            null
        }

        onDrawWithContent {
            drawContent()
            if (sheenBrush != null && shapePath != null && sheenHeight > 0f) {
                clipPath(shapePath) {
                    drawRect(
                        brush = sheenBrush,
                        size = Size(size.width, sheenHeight),
                    )
                }
            }
            if (edgeBrush != null) {
                drawOutline(
                    outline = outline,
                    brush = edgeBrush,
                    style = Stroke(width = edgeStrokePx),
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.Outline.toPath(): androidx.compose.ui.graphics.Path = when (this) {
    is androidx.compose.ui.graphics.Outline.Rectangle -> androidx.compose.ui.graphics.Path().apply { addRect(rect) }
    is androidx.compose.ui.graphics.Outline.Rounded -> androidx.compose.ui.graphics.Path().apply { addRoundRect(roundRect) }
    is androidx.compose.ui.graphics.Outline.Generic -> path
}

