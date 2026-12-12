package com.nuvio.app.core.ui.glass

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import dev.chrisbanes.haze.HazeState

/**
 * Renders a True Liquid Glass background surface behind floating player controls and pill bars.
 * On Android 13+ (API 33+), uses a live RuntimeShader with chromatic edge refraction,
 * specular highlights, and Haze backdrop blur. Falls back to ColorOS live-blur glass on
 * older Android versions and other platforms.
 */
@Composable
internal expect fun TrueLiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    tintAlpha: Float = 0.62f,
    glowStrength: Float = 1f,
)
