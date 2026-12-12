package com.nuvio.app.core.ui.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private val DarkGlassSurfaceColor = Color(0xFF0C0F1A)
private val LightGlassSurfaceColor = Color(0xFFF4F7FD)

private data class CachedLensKey(
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
    val cornerRadiusPx: Float,
    val shape1: Rect?,
    val shape2: Rect?,
    val radius2Px: Float,
    val blendKPx: Float,
    val specStrength: Float,
    val isClear: Boolean,
    val isLightMode: Boolean,
    val satFactor: Float,
)

@Composable
internal fun GlassBarSurface(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    glowStrength: Float = 1f,
    forceDark: Boolean = false,
    cornerRadiusDp: Dp? = null,
    material: GlassMaterialMode = GlassMaterialMode.REGULAR,
    tintAlpha: Float? = null,
    shape1Rect: Rect? = null,
    shape2Rect: Rect? = null,
    radius2Dp: Dp? = null,
    blendKDp: Dp = 0.dp,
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
            shape1Rect = shape1Rect,
            shape2Rect = shape2Rect,
            radius2Dp = radius2Dp,
            blendKDp = blendKDp,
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
    shape1Rect: Rect?,
    shape2Rect: Rect?,
    radius2Dp: Dp?,
    blendKDp: Dp,
) {
    val shader = remember { RuntimeShader(GlassBarShader) }
    val densityObj = LocalDensity.current
    val density = densityObj.density
    val outsetPx = with(densityObj) { 20.dp.roundToPx() }
    val isClear = material == GlassMaterialMode.CLEAR
    val specBoost = if (isClear) 1.2f else 1.0f
    val isLightMode = !isDark && !isClear
    val cornerRadiusPx = with(densityObj) { cornerRadiusDp?.toPx() ?: 0f }
    val radius2Px = with(densityObj) { radius2Dp?.toPx() ?: 0f }
    val blendKPx = with(densityObj) { blendKDp.toPx() }
    val specStrength = glowStrength * specBoost
    val satFactor = saturation.coerceIn(0.8f, 1.8f)

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val key = remember(
        boxSize,
        density,
        cornerRadiusPx,
        shape1Rect,
        shape2Rect,
        radius2Px,
        blendKPx,
        specStrength,
        isClear,
        isLightMode,
        satFactor,
    ) {
        CachedLensKey(
            widthPx = boxSize.width,
            heightPx = boxSize.height,
            density = density,
            cornerRadiusPx = cornerRadiusPx,
            shape1 = shape1Rect,
            shape2 = shape2Rect,
            radius2Px = radius2Px,
            blendKPx = blendKPx,
            specStrength = specStrength,
            isClear = isClear,
            isLightMode = isLightMode,
            satFactor = satFactor,
        )
    }

    // Cache RenderEffect so static glass bars incur zero per-frame shader allocations
    val cachedRenderEffect: ComposeRenderEffect? = remember(key) {
        if (key.widthPx <= 0 || key.heightPx <= 0) {
            null
        } else {
            shader.setFloatUniform("resolution", key.widthPx.toFloat(), key.heightPx.toFloat())
            shader.setFloatUniform("density", key.density)
            shader.setFloatUniform("outset", outsetPx.toFloat())
            shader.setFloatUniform("cornerRadius", key.cornerRadiusPx)
            if (key.shape1 != null) {
                val r = key.shape1
                shader.setFloatUniform("shape1", r.center.x, r.center.y, r.width * 0.5f, r.height * 0.5f)
            } else {
                shader.setFloatUniform("shape1", 0f, 0f, 0f, 0f)
            }
            if (key.shape2 != null) {
                val r = key.shape2
                shader.setFloatUniform("shape2", r.center.x, r.center.y, r.width * 0.5f, r.height * 0.5f)
            } else {
                shader.setFloatUniform("shape2", 0f, 0f, 0f, 0f)
            }
            shader.setFloatUniform("radius2", key.radius2Px)
            shader.setFloatUniform("blendK", key.blendKPx)
            shader.setFloatUniform("specStrength", key.specStrength)
            shader.setFloatUniform("adaptiveTint", if (key.isClear) 0f else 1f)
            shader.setFloatUniform("tintColor", 1f, 1f, 1f, if (key.isClear) 0.08f else 0.14f)
            shader.setFloatUniform("dimAmount", if (key.isClear) 0.16f else 0f)
            shader.setFloatUniform("satFactor", key.satFactor)
            shader.setFloatUniform("isLightMode", if (key.isLightMode) 1f else 0f)
            RenderEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
        }
    }

    Box(
        modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.offset(outsetPx * 2, outsetPx * 2))
                layout(placeable.width - outsetPx * 2, placeable.height - outsetPx * 2) {
                    placeable.place(-outsetPx, -outsetPx)
                }
            }
            .onSizeChanged { boxSize = it }
            .graphicsLayer {
                renderEffect = cachedRenderEffect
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
