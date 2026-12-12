package com.nuvio.app.core.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    Box(
        modifier = modifier
            .clip(shape)
            .colorOsLiveBlurGlass(
                shape = shape,
                tintAlpha = tintAlpha,
                borderWidth = 0.85.dp,
                hazeState = hazeState,
            ),
    )
}
