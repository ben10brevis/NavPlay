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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt

private val DarkGlassSurfaceColor = Color(0xFF0C0F1A)
private val LightGlassSurfaceColor = Color(0xFFF4F7FD)

internal data class GlassMorphGeometry(
    val cornerRadiusPx: Float = 0f,
    val shape1: Rect? = null,
    val shape2: Rect? = null,
    val radius2Px: Float = 0f,
    val blendKPx: Float = 0f,
)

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

private class LensEffectCache(val shader: RuntimeShader) {
    var lastKey: CachedLensKey? = null
    var lastEffect: ComposeRenderEffect? = null
}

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
    morphGeometry: ((totalWidthPx: Float, totalHeightPx: Float, density: Float) -> GlassMorphGeometry)? = null,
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
            morphGeometry = morphGeometry,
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
        val fill = baseColor.copy(alpha = fillAlpha)
        val strokeAlpha = if (isDark || material == GlassMaterialMode.CLEAR) effectiveGlow else 1f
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
        val fallbackDrawModifier = if (morphGeometry != null || shape1Rect != null) {
            Modifier.drawBehind {
                val strokeWidth = 0.85.dp.toPx()
                val geom = morphGeometry?.invoke(size.width, size.height, density)
                val r1 = geom?.shape1 ?: shape1Rect ?: Rect(0f, 0f, size.width, size.height)
                val r2 = geom?.shape2 ?: shape2Rect
                val radius1 = (geom?.cornerRadiusPx ?: cornerRadiusDp?.toPx() ?: (r1.height * 0.5f))
                    .coerceAtLeast(0f)
                val radius2 = (geom?.radius2Px ?: radius2Dp?.toPx() ?: (r2?.height ?: r1.height) * 0.5f)
                    .coerceAtLeast(0f)
                drawFallbackCapsule(r1, radius1, fill, edge, strokeWidth, strokeAlpha)
                if (r2 != null && r2.left > r1.right - 0.5f) {
                    drawFallbackCapsule(r2, radius2, fill, edge, strokeWidth, strokeAlpha)
                }
            }
        } else {
            Modifier.drawWithCache {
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
                        alpha = strokeAlpha,
                    )
                }
            }
        }
        Box(
            modifier
                .then(
                    if (hazeState != null && useGlass && material == GlassMaterialMode.REGULAR && morphGeometry == null && shape1Rect == null) {
                        Modifier.barBackdrop(hazeState, isDark, material)
                    } else {
                        Modifier
                    },
                )
                .then(fallbackDrawModifier),
        )
    }
}

private fun DrawScope.drawFallbackCapsule(
    rect: Rect,
    radiusPx: Float,
    fill: Color,
    edge: Brush,
    strokeWidth: Float,
    strokeAlpha: Float,
) {
    if (rect.width <= 0f || rect.height <= 0f) return
    val halfStroke = strokeWidth * 0.5f
    drawRoundRect(
        color = fill,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
    )
    drawRoundRect(
        brush = edge,
        topLeft = Offset(rect.left + halfStroke, rect.top + halfStroke),
        size = Size((rect.width - strokeWidth).coerceAtLeast(0f), (rect.height - strokeWidth).coerceAtLeast(0f)),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(strokeWidth),
        alpha = strokeAlpha,
    )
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
    morphGeometry: ((totalWidthPx: Float, totalHeightPx: Float, density: Float) -> GlassMorphGeometry)?,
) {
    val effectCache = remember { LensEffectCache(RuntimeShader(GlassBarShader)) }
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

    Box(
        modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.offset(outsetPx * 2, outsetPx * 2))
                layout(placeable.width - outsetPx * 2, placeable.height - outsetPx * 2) {
                    placeable.place(-outsetPx, -outsetPx)
                }
            }
            .graphicsLayer {
                val boxW = size.width
                val boxH = size.height
                if (boxW <= 0f || boxH <= 0f) {
                    renderEffect = null
                    return@graphicsLayer
                }
                val outsetF = outsetPx.toFloat()
                val logicalW = (boxW - outsetF * 2f).coerceAtLeast(1f)
                val logicalH = (boxH - outsetF * 2f).coerceAtLeast(1f)
                val geom = morphGeometry?.invoke(logicalW, logicalH, density)
                val resolvedCornerRadiusPx = geom?.cornerRadiusPx ?: cornerRadiusPx
                val resolvedShape1 = geom?.shape1 ?: shape1Rect
                val resolvedShape2 = geom?.shape2 ?: shape2Rect
                val resolvedRadius2Px = geom?.radius2Px ?: radius2Px
                val resolvedBlendKPx = geom?.blendKPx ?: blendKPx
                val key = CachedLensKey(
                    widthPx = boxW.roundToInt(),
                    heightPx = boxH.roundToInt(),
                    density = density,
                    cornerRadiusPx = resolvedCornerRadiusPx,
                    shape1 = resolvedShape1,
                    shape2 = resolvedShape2,
                    radius2Px = resolvedRadius2Px,
                    blendKPx = resolvedBlendKPx,
                    specStrength = specStrength,
                    isClear = isClear,
                    isLightMode = isLightMode,
                    satFactor = satFactor,
                )
                if (key != effectCache.lastKey || effectCache.lastEffect == null) {
                    val shader = effectCache.shader
                    shader.setFloatUniform("resolution", boxW, boxH)
                    shader.setFloatUniform("density", key.density)
                    shader.setFloatUniform("outset", outsetF)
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
                    effectCache.lastKey = key
                    effectCache.lastEffect = RenderEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
                }
                renderEffect = effectCache.lastEffect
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
