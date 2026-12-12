package com.nuvio.app.core.ui.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings

private val DarkGlassSurfaceColor = Color(0xFF0C0F1A)
private val LightGlassSurfaceColor = Color(0xFFF4F7FD)

@Composable
internal fun GlassBarSurface(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    glowStrength: Float = 1f,
    forceDark: Boolean = false,
) {
    val appearance = LocalAppearanceSettings.current
    val isDark = forceDark || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val effectiveGlow = glowStrength * appearance.glassBorderIntensity
    val useGlass = appearance.glassEnabled && !appearance.reduceTransparency
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && useGlass && hazeState?.blurEnabled == true && effectiveGlow > 0f && isDark) {
        RefractedGlassBar(hazeState, modifier, effectiveGlow, isDark = true)
    } else {
        val fillAlpha = when {
            !isDark -> if (appearance.reduceTransparency || !appearance.glassEnabled) 0.96f else 0.88f
            appearance.reduceTransparency || !appearance.glassEnabled -> 0.94f
            hazeState != null -> appearance.glassTintOpacity.coerceAtLeast(0.62f)
            else -> 0.84f
        }
        val baseColor = if (isDark) DarkGlassSurfaceColor else LightGlassSurfaceColor
        Box(
            modifier
                .then(if (hazeState != null && useGlass) Modifier.barBackdrop(hazeState, isDark) else Modifier)
                .drawWithCache {
                    val fill = baseColor.copy(alpha = fillAlpha)
                    val edge = if (isDark) {
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.27f), Color.White.copy(alpha = 0.02f)),
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(Color(0xFF0F172A).copy(alpha = 0.10f), Color(0xFF0F172A).copy(alpha = 0.06f)),
                        )
                    }
                    val width = 0.75.dp.toPx()
                    onDrawBehind {
                        drawRect(fill)
                        drawRoundRect(
                            brush = edge,
                            topLeft = Offset(width / 2, width / 2),
                            size = Size(size.width - width, size.height - width),
                            cornerRadius = CornerRadius((size.height - width) / 2),
                            style = Stroke(width),
                            alpha = if (isDark) effectiveGlow else 1f,
                        )
                    }
                },
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun RefractedGlassBar(hazeState: HazeState, modifier: Modifier, glowStrength: Float, isDark: Boolean) {
    val shader = remember { RuntimeShader(GlassBarShader) }
    Box(
        modifier
            .layout { measurable, constraints ->
                val outset = 24.dp.roundToPx()
                val placeable = measurable.measure(constraints.offset(outset * 2, outset * 2))
                layout(placeable.width - outset * 2, placeable.height - outset * 2) {
                    placeable.place(-outset, -outset)
                }
            }
            .graphicsLayer {
                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("density", density)
                shader.setFloatUniform("outset", 24.dp.roundToPx().toFloat())
                shader.setFloatUniform("glowStrength", glowStrength)
                renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
            }
            .barBackdrop(hazeState, isDark),
    )
}

private fun Modifier.barBackdrop(hazeState: HazeState, isDark: Boolean): Modifier = hazeEffect(state = hazeState) {
    blurRadius = 24.dp
    backgroundColor = if (isDark) DarkGlassSurfaceColor else LightGlassSurfaceColor
    tints = listOf(HazeTint(if (isDark) Color.Transparent else LightGlassSurfaceColor.copy(alpha = 0.65f)))
    noiseFactor = 0f
}
