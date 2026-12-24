package com.nuvio.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun NuvioProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = NuvioTokens.Space.s4,
    trackColor: Color = Color.White.copy(alpha = 0.16f),
    fillColor: Color = MaterialTheme.nuvio.colors.accent,
) {
    val tokens = MaterialTheme.nuvio
    val clampedProgress = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(tokens.shapes.chip)
            .background(trackColor)
            .border(0.5.dp, Color.White.copy(alpha = 0.22f), tokens.shapes.chip),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clampedProgress)
                .height(height)
                .clip(tokens.shapes.chip)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            fillColor,
                            tokens.colors.accentStrong,
                            Color.White.copy(alpha = 0.92f),
                        ),
                    ),
                ),
        )
    }
}
