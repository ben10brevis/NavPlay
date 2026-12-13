package com.nuvio.app.core.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import dev.chrisbanes.haze.HazeState

@Composable
internal actual fun TrueLiquidGlassSurface(
    modifier: Modifier,
    shape: Shape,
    hazeState: HazeState?,
    tintAlpha: Float,
    glowStrength: Float,
    cornerRadius: Dp?,
    material: GlassMaterialMode,
) {
    val appearance = LocalAppearanceSettings.current
    val effectiveAlpha = tintAlpha.coerceIn(0.45f, 0.90f)
    val rimAlpha = (0.24f * appearance.glassBorderIntensity).coerceIn(0.06f, 0.36f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                color = Color(0xFF0C111D).copy(alpha = effectiveAlpha),
                shape = shape,
            )
            .border(
                width = 0.85.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = rimAlpha),
                        Color.White.copy(alpha = rimAlpha * 0.35f),
                    ),
                ),
                shape = shape,
            ),
    )
}
