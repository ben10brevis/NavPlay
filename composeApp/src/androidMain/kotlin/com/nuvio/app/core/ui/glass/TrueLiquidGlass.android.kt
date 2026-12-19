package com.nuvio.app.core.ui.glass

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val liveBlurEnabled = if (material == GlassMaterialMode.CLEAR) {
        appearance.playerControlsLiveBlurEnabled
    } else {
        appearance.liveBlurEverywhereEnabled
    }
    // Optical refraction is not the same setting as backdrop blur. Keep the
    // AGSL glass lens available with 0.dp blur so the content remains sharp.
    // The live-blur preferences continue to control blur in the fallback path.
    val useShader = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        appearance.glassEnabled &&
        appearance.liquidGlass.enabled &&
        !appearance.reduceTransparency &&
        hazeState?.blurEnabled == true

    if (useShader) {
        Box(modifier = modifier.clip(shape)) {
            GlassBarSurface(
                hazeState = hazeState,
                modifier = Modifier.matchParentSize(),
                glowStrength = glowStrength,
                forceDark = material == GlassMaterialMode.CLEAR,
                cornerRadiusDp = cornerRadius,
                material = material,
                tintAlpha = tintAlpha,
            )
        }
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .colorOsLiveBlurGlass(
                    shape = shape,
                    tintAlpha = tintAlpha,
                    borderWidth = 0.85.dp,
                    hazeState = hazeState,
                    forceLiveBlur = liveBlurEnabled,
                ),
        )
    }
}
