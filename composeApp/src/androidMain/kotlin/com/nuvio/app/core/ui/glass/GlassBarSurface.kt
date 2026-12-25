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

private val DarkGlassSurfaceColor = Color(0xFF0A0D16)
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
    val refractionStrength: Float,
    val glassStrength: Float,
    val dimAmount: Float,
    val blurRadiusPx: Float,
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
    material: GlassMaterialMode = GlassMaterialMode.CLEAR,
    tintAlpha: Float? = null,
    shape1Rect: Rect? = null,
    shape2Rect: Rect? = null,
    radius2Dp: Dp? = null,
    blendKDp: Dp = 0.dp,
    morphGeometry: ((totalWidthPx: Float, totalHeightPx: Float, density: Float) -> GlassMorphGeometry)? = null,
) {
    val appearance = LocalAppearanceSettings.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val powerThrottled = remember(context) {
        runCatching {
            val pm = context.getSystemService(android.os.PowerManager::class.java)
            val saveMode = pm?.isPowerSaveMode == true
            val thermalHigh = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (pm?.currentThermalStatus ?: android.os.PowerManager.THERMAL_STATUS_NONE) >= android.os.PowerManager.THERMAL_STATUS_SEVERE
            saveMode || thermalHigh
        }.getOrDefault(false)
    }
    val lg = appearance.liquidGlass
    val isDark = forceDark || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val useGlass = appearance.glassEnabled && lg.enabled && !appearance.reduceTransparency
    val effectiveGlow = if (useGlass) glowStrength * lg.edgeGlow else 0f
    val resolvedTintAlpha = tintAlpha ?: (1f - lg.transparency)
    val blurRadiusDp = if (powerThrottled) {
        0.dp
    } else if (useGlass && material != GlassMaterialMode.CLEAR && lg.backgroundBlur > 0.005f) {
        (lg.backgroundBlur * 22f).dp
    } else if (useGlass && material == GlassMaterialMode.CLEAR && lg.backgroundBlur > 0.005f) {
        (lg.backgroundBlur * 18f).dp
    } else {
        0.dp
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && useGlass && !powerThrottled && hazeState?.blurEnabled == true) {
        RefractedGlassBar(
            hazeState = hazeState,
            modifier = modifier,
            glowStrength = effectiveGlow,
            isDark = isDark,
            cornerRadiusDp = cornerRadiusDp,
            material = material,
            blurRadiusDp = blurRadiusDp,
            saturation = appearance.glassSaturation,
            refractionStrength = lg.refraction,
            glassStrength = lg.glassStrength,
            dimAmount = (resolvedTintAlpha * 0.78f).coerceIn(0f, 0.86f),
            shape1Rect = shape1Rect,
            shape2Rect = shape2Rect,
            radius2Dp = radius2Dp,
            blendKDp = blendKDp,
            morphGeometry = morphGeometry,
        )
    } else {
        val fillAlpha = when {
            !useGlass -> if (isDark) 0.94f else 0.96f
            material == GlassMaterialMode.CLEAR -> resolvedTintAlpha.coerceIn(0.10f, 0.85f)
            !isDark -> resolvedTintAlpha.coerceIn(0.18f, 0.92f)
            else -> resolvedTintAlpha.coerceIn(0.10f, 0.88f)
        }
        val baseColor = when {
            material == GlassMaterialMode.CLEAR && useGlass -> Color.Black
            isDark -> DarkGlassSurfaceColor
            else -> LightGlassSurfaceColor
        }
        val fill = baseColor.copy(alpha = fillAlpha)
        val strokeAlpha = if (!useGlass) 0.25f else effectiveGlow.coerceIn(0.38f, 1f)
        val edge = if (!useGlass) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (isDark) 0.14f else 0.12f),
                    Color.White.copy(alpha = if (isDark) 0.08f else 0.08f),
                ),
            )
        } else if (isDark || material == GlassMaterialMode.CLEAR) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = (0.55f * (0.6f + 0.4f * lg.glassStrength)).coerceAtMost(0.78f)),
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = (0.36f * (0.6f + 0.4f * lg.glassStrength)).coerceAtMost(0.56f)),
                ),
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.82f),
                    Color(0xFF0F172A).copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.45f),
                ),
            )
        }
        val fallbackDrawModifier = if (morphGeometry != null || shape1Rect != null) {
            Modifier.drawBehind {
                val strokeWidth = if (useGlass) (0.75f + 0.45f * lg.glassStrength).dp.toPx() else 0.75.dp.toPx()
                val geom = morphGeometry?.invoke(size.width, size.height, density)
                val r1 = geom?.shape1 ?: shape1Rect ?: Rect(0f, 0f, size.width, size.height)
                val r2 = geom?.shape2 ?: shape2Rect
                val radius1 = (geom?.cornerRadiusPx ?: cornerRadiusDp?.toPx() ?: (r1.height * 0.5f))
                    .coerceAtLeast(0f)
                val radius2 = (geom?.radius2Px ?: radius2Dp?.toPx() ?: (r2?.height ?: r1.height) * 0.5f)
                    .coerceAtLeast(0f)
                drawFallbackCapsule(r1, radius1, fill, edge, strokeWidth, strokeAlpha, useGlass, lg.glassStrength)
                if (r2 != null && (r2.left > r1.right - 0.5f || r2.right < r1.left + 0.5f)) {
                    drawFallbackCapsule(r2, radius2, fill, edge, strokeWidth, strokeAlpha, useGlass, lg.glassStrength)
                }
            }
        } else {
            Modifier.drawWithCache {
                val width = if (useGlass) (0.75f + 0.45f * lg.glassStrength).dp.toPx() else 0.75.dp.toPx()
                val radiusPx = cornerRadiusDp?.toPx() ?: ((size.height - width) / 2f)
                val topSheen = if (useGlass) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = (0.14f * lg.glassStrength).coerceIn(0f, 0.22f)),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.48f,
                    )
                } else {
                    null
                }
                onDrawBehind {
                    drawRoundRect(
                        color = fill,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                    if (topSheen != null) {
                        drawRoundRect(
                            brush = topSheen,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                    }
                    if (strokeAlpha > 0.01f) {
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
        }
        Box(
            modifier = modifier
                .then(
                    if (hazeState != null && useGlass && blurRadiusDp > 0.dp && morphGeometry == null && shape1Rect == null) {
                        Modifier.barBackdrop(hazeState, isDark, blurRadiusDp)
                    } else {
                        Modifier
                    },
                )
                .then(fallbackDrawModifier),
        )
    }
}

private data class CachedActiveLensKey(
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
    val lensCenterX: Float,
    val lensCenterY: Float,
    val lensHalfW: Float,
    val lensHalfH: Float,
    val cornerRadiusPx: Float,
    val liftAmount: Float,
    val travelSpeed: Float,
    val refractionStrength: Float,
    val specStrength: Float,
    val glowArgb: Int,
    val isLightMode: Boolean,
)

private class ActiveLensEffectCache(val shader: RuntimeShader) {
    var lastKey: CachedActiveLensKey? = null
    var lastEffect: ComposeRenderEffect? = null
}

@Composable
internal fun Modifier.activeLiquidLensEffect(
    enabled: Boolean,
    lensRectProvider: (widthPx: Float, heightPx: Float, density: Float) -> Rect,
    cornerRadiusPxProvider: (Rect, Float) -> Float,
    liftAmountProvider: () -> Float,
    travelSpeedProvider: () -> Float,
    refractionStrength: Float,
    specStrength: Float,
    glowColor: Color,
    isLightMode: Boolean,
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val effectCache = remember { ActiveLensEffectCache(RuntimeShader(ActiveLensShader)) }
    val density = LocalDensity.current.density
    val glowArgb = android.graphics.Color.argb(
        (glowColor.alpha * 255f).roundToInt().coerceIn(0, 255),
        (glowColor.red * 255f).roundToInt().coerceIn(0, 255),
        (glowColor.green * 255f).roundToInt().coerceIn(0, 255),
        (glowColor.blue * 255f).roundToInt().coerceIn(0, 255),
    )

    return graphicsLayer {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) {
            renderEffect = null
            return@graphicsLayer
        }
        val rect = lensRectProvider(w, h, density)
        val radius = cornerRadiusPxProvider(rect, density)
        val lift = liftAmountProvider().coerceIn(0f, 1f)
        val speed = travelSpeedProvider().coerceIn(-1f, 1f)
        val key = CachedActiveLensKey(
            widthPx = w.roundToInt(),
            heightPx = h.roundToInt(),
            density = density,
            lensCenterX = (rect.center.x * 2f).roundToInt() / 2f,
            lensCenterY = (rect.center.y * 2f).roundToInt() / 2f,
            lensHalfW = (rect.width * 0.5f * 2f).roundToInt() / 2f,
            lensHalfH = (rect.height * 0.5f * 2f).roundToInt() / 2f,
            cornerRadiusPx = (radius * 2f).roundToInt() / 2f,
            liftAmount = (lift * 40f).roundToInt() / 40f,
            travelSpeed = (speed * 20f).roundToInt() / 20f,
            refractionStrength = (refractionStrength * 50f).roundToInt() / 50f,
            specStrength = (specStrength * 50f).roundToInt() / 50f,
            glowArgb = glowArgb,
            isLightMode = isLightMode,
        )
        if (key != effectCache.lastKey || effectCache.lastEffect == null) {
            val shader = effectCache.shader
            shader.setFloatUniform("resolution", w, h)
            shader.setFloatUniform("density", density)
            shader.setFloatUniform("lensRect", key.lensCenterX, key.lensCenterY, key.lensHalfW, key.lensHalfH)
            shader.setFloatUniform("cornerRadius", key.cornerRadiusPx)
            shader.setFloatUniform("liftAmount", key.liftAmount)
            shader.setFloatUniform("travelSpeed", key.travelSpeed)
            shader.setFloatUniform("refractionStrength", refractionStrength)
            shader.setFloatUniform("specStrength", specStrength)
            shader.setFloatUniform("glowColor", glowColor.red, glowColor.green, glowColor.blue, glowColor.alpha)
            shader.setFloatUniform("isLightMode", if (isLightMode) 1f else 0f)
            effectCache.lastKey = key
            effectCache.lastEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
        renderEffect = effectCache.lastEffect
    }
}

private fun DrawScope.drawFallbackCapsule(
    rect: Rect,
    radiusPx: Float,
    fill: Color,
    edge: Brush,
    strokeWidth: Float,
    strokeAlpha: Float,
    useGlass: Boolean,
    glassStrength: Float,
) {
    if (rect.width <= 0f || rect.height <= 0f) return
    val halfStroke = strokeWidth * 0.5f
    drawRoundRect(
        color = fill,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
    )
    if (useGlass && glassStrength > 0.05f) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.12f * glassStrength).coerceIn(0f, 0.20f)),
                    Color.Transparent,
                ),
                startY = rect.top,
                endY = rect.top + rect.height * 0.50f,
            ),
            topLeft = rect.topLeft,
            size = rect.size,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
        )
    }
    if (strokeAlpha > 0.01f) {
        drawRoundRect(
            brush = edge,
            topLeft = Offset(rect.left + halfStroke, rect.top + halfStroke),
            size = Size((rect.width - strokeWidth).coerceAtLeast(0f), (rect.height - strokeWidth).coerceAtLeast(0f)),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(strokeWidth),
            alpha = strokeAlpha,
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
    blurRadiusDp: Dp,
    saturation: Float,
    refractionStrength: Float,
    glassStrength: Float,
    dimAmount: Float,
    shape1Rect: Rect?,
    shape2Rect: Rect?,
    radius2Dp: Dp?,
    blendKDp: Dp,
    morphGeometry: ((totalWidthPx: Float, totalHeightPx: Float, density: Float) -> GlassMorphGeometry)?,
) {
    val effectCache = remember { LensEffectCache(RuntimeShader(GlassBarShader)) }
    val densityObj = LocalDensity.current
    val density = densityObj.density
    val outsetPx = if (morphGeometry != null) with(densityObj) { 20.dp.roundToPx() } else 0
    val isClear = material == GlassMaterialMode.CLEAR
    val specBoost = if (isClear) 1.15f else 1.0f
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
                    cornerRadiusPx = (resolvedCornerRadiusPx * 2f).roundToInt() / 2f,
                    shape1 = resolvedShape1?.quantized(),
                    shape2 = resolvedShape2?.quantized(),
                    radius2Px = (resolvedRadius2Px * 2f).roundToInt() / 2f,
                    blendKPx = (resolvedBlendKPx * 2f).roundToInt() / 2f,
                    specStrength = (specStrength * 50f).roundToInt() / 50f,
                    isClear = isClear,
                    isLightMode = isLightMode,
                    satFactor = (satFactor * 50f).roundToInt() / 50f,
                    refractionStrength = (refractionStrength * 50f).roundToInt() / 50f,
                    glassStrength = (glassStrength * 50f).roundToInt() / 50f,
                    dimAmount = (dimAmount * 50f).roundToInt() / 50f,
                    blurRadiusPx = (with(densityObj) { blurRadiusDp.toPx() } * 2f).roundToInt() / 2f,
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
                    shader.setFloatUniform("tintColor", 0.04f, 0.06f, 0.10f, if (key.isClear) 0.10f else 0.14f)
                    shader.setFloatUniform("dimAmount", key.dimAmount)
                    shader.setFloatUniform("satFactor", key.satFactor)
                    shader.setFloatUniform("isLightMode", if (key.isLightMode) 1f else 0f)
                    shader.setFloatUniform("refractionStrength", key.refractionStrength)
                    shader.setFloatUniform("glassStrength", key.glassStrength)
                    effectCache.lastKey = key
                    effectCache.lastEffect = RenderEffect.createRuntimeShaderEffect(shader, "backdrop").asComposeRenderEffect()
                }
                renderEffect = effectCache.lastEffect
            }
            .barBackdrop(hazeState, isDark, blurRadiusDp),
    )
}

private fun Rect.quantized(): Rect = Rect(
    left = (left * 2f).roundToInt() / 2f,
    top = (top * 2f).roundToInt() / 2f,
    right = (right * 2f).roundToInt() / 2f,
    bottom = (bottom * 2f).roundToInt() / 2f,
)

private fun Modifier.barBackdrop(
    hazeState: HazeState,
    isDark: Boolean,
    blurRadiusDp: Dp,
): Modifier = if (blurRadiusDp <= 0.dp) {
    this
} else {
    hazeEffect(state = hazeState) {
        blurRadius = blurRadiusDp
        backgroundColor = if (isDark) DarkGlassSurfaceColor else LightGlassSurfaceColor
        tints = listOf(HazeTint(Color.Transparent))
        noiseFactor = 0f
    }
}
