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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private val DarkGlassSurfaceColor = Color(0xFF0C0F1A)
private val LightGlassSurfaceColor = Color(0xFFF4F7FD)

@Composable
internal fun GlassBarSurface(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    glowStrength: Float = 1f,
    forceDark: Boolean = false,
    cornerRadiusDp: Dp? = null,
    material: GlassMaterialMode = GlassMaterialMode.REGULAR,
    tintAlpha: Float? = null,
) {
    val appearance = LocalAppearanceSettings.current
    val isDark = forceDark || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val effectiveGlow = glowStrength * appearance.glassBorderIntensity
    val useGlass = appearance.glassEnabled && !appearance.reduceTransparency
    val resolvedTintAlpha = tintAlpha ?: appearance.glassTintOpacity
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && useGlass && hazeState?.blurEnabled == true && effectiveGlow > 0f) {
        RefractedGlassBar(
            hazeState = hazeState,
            modifier = modifier,
            glowStrength = effectiveGlow,
            isDark = isDark,
            cornerRadiusDp = cornerRadiusDp,
            material = material,
            saturation = appearance.glassSaturation,
        )
    } else {
        val fillAlpha = when {
            material == GlassMaterialMode.CLEAR -> 0.16f
            !isDark -> if (appearance.reduceTransparency || !appearance.glassEnabled) 0.96f else 0.88f
            appearance.reduceTransparency || !appearance.glassEnabled -> 0.94f
            hazeState != null -> resolvedTintAlpha.coerceAtLeast(0.62f)
            else -> 0.84f
        }
        val baseColor = when {
            material == GlassMaterialMode.CLEAR -> Color.Black
            isDark -> DarkGlassSurfaceColor
            else -> LightGlassSurfaceColor
        }
        Box(
            modifier
                .then(
                    if (hazeState != null && useGlass && material == GlassMaterialMode.REGULAR) {
                        Modifier.barBackdrop(hazeState, isDark, material)
                    } else {
                        Modifier
                    },
                )
                .drawWithCache {
                    val fill = baseColor.copy(alpha = fillAlpha)
                    val edge = if (isDark || material == GlassMaterialMode.CLEAR) {
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.05f),
                                Color.White.copy(alpha = 0.24f),
                            ),
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF0F172A).copy(alpha = 0.14f),
                                Color(0xFF0F172A).copy(alpha = 0.04f),
                                Color(0xFF0F172A).copy(alpha = 0.10f),
                            ),
                        )
                    }
                    val width = 0.85.dp.toPx()
                    val radiusPx = cornerRadiusDp?.toPx() ?: ((size.height - width) / 2f)
                    onDrawBehind {
                        drawRect(fill)
                        drawRoundRect(
                            brush = edge,
                            topLeft = Offset(width / 2, width / 2),
                            size = Size(size.width - width, size.height - width),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width),
                            alpha = if (isDark || material == GlassMaterialMode.CLEAR) effectiveGlow else 1f,
                        )
                    }
                },
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun RefractedGlassBar(
    hazeState: HazeState,
    modifier: Modifier,
    glowStrength: Float,
    isDark: Boolean,
    cornerRadiusDp: Dp?,
    material: GlassMaterialMode,
    saturation: Float,
) {
    val shader = remember { RuntimeShader(GlassBarShader) }
    val isClear = material == GlassMaterialMode.CLEAR
    val specBoost = if (isClear) 1.2f else 1.0f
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
                shader.setFloatUniform("cornerRadius", cornerRadiusDp?.toPx() ?: 0f)
                shader.setFloatUniform("specStrength", glowStrength * specBoost)
                shader.setFloatUniform("adaptiveTint", if (isClear) 0f else 1f)
                shader.setFloatUniform("tintColor", 1f, 1f, 1f, if (isClear) 0.08f else 0.14f)
                shader.setFloatUniform("dimAmount", if (isClear) 0.16f else 0f)
                shader.setFloatUniform("satFactor", saturation.coerceIn(0.8f, 1.8f))
                renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
            }
            .barBackdrop(hazeState, isDark, material),
    )
}

private fun Modifier.barBackdrop(
    hazeState: HazeState,
    isDark: Boolean,
    material: GlassMaterialMode,
): Modifier = hazeEffect(state = hazeState) {
    // CLEAR material uses 0.dp blur (crystal-clear optical lens over video)
    blurRadius = if (material == GlassMaterialMode.CLEAR) 0.dp else 20.dp
    backgroundColor = if (isDark) DarkGlassSurfaceColor else LightGlassSurfaceColor
    tints = listOf(HazeTint(Color.Transparent))
    noiseFactor = 0f
}
