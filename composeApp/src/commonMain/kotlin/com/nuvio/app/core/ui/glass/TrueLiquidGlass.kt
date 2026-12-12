package com.nuvio.app.core.ui.glass

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeState

internal enum class GlassMaterialMode {
    REGULAR,
    CLEAR,
}

/**
 * Renders an iOS 27 True Liquid Glass background surface behind floating controls, cards, and bars.
 * On Android 13+ (API 33+), uses a live AGSL Optical Lens RuntimeShader with SDF refraction,
 * 3-channel chromatic dispersion, directional specular rim lighting, vibrancy saturation, and
 * Haze backdrop blur. Falls back to ColorOS live-blur glass on older Android and other platforms.
 */
@Composable
internal expect fun TrueLiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    tintAlpha: Float = 0.62f,
    glowStrength: Float = 1f,
    cornerRadius: Dp? = null,
    material: GlassMaterialMode = GlassMaterialMode.CLEAR,
)
