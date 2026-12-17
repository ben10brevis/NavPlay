package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayDragMotionQuality
import com.nuvio.app.isDesktopPlatform
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * ColorOS 17-inspired live backdrop blur + luminous specular glass border for player controls
 * and floating glass pills. Never consumes clicks or alters layout size.
 */
@Composable
fun Modifier.colorOsLiveBlurGlass(
    shape: Shape,
    tintColor: Color = Color(0xFF0A0F1A),
    tintAlpha: Float,
    borderWidth: Dp = 0.85.dp,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    forceLiveBlur: Boolean? = null,
): Modifier {
    val appearance = LocalAppearanceSettings.current
    val style = LocalGlassStyle.current
    val lg = appearance.liquidGlass
    val blurWanted = !isDesktopPlatform &&
        (forceLiveBlur ?: (appearance.playerControlsLiveBlurEnabled && appearance.liveBlurEverywhereEnabled))
    val resolvedBlurDp = if (lg.backgroundBlur > 0.005f) {
        (lg.backgroundBlur * 20f).dp
    } else {
        0.dp
    }
    val canBlur = blurWanted &&
        style.enabled &&
        !style.reduceTransparency &&
        hazeState != null &&
        resolvedBlurDp > 0.dp

    val effectiveAlpha = if (!style.enabled || style.reduceTransparency) {
        0.90f
    } else if (canBlur) {
        (tintAlpha * (0.40f + 0.45f * (1f - lg.transparency))).coerceIn(0.10f, 0.78f)
    } else {
        (tintAlpha * (0.45f + 0.55f * (1f - lg.transparency))).coerceIn(0.12f, 0.84f)
    }

    val blurModifier = if (canBlur) {
        Modifier.hazeEffect(
            state = hazeState!!,
            style = HazeStyle(
                backgroundColor = tintColor,
                tints = listOf(HazeTint(tintColor.copy(alpha = effectiveAlpha * 0.45f))),
                blurRadius = resolvedBlurDp,
                noiseFactor = 0f,
            ),
        )
    } else {
        Modifier
    }

    val specularBorder = if (style.enabled && lg.edgeGlow > 0.02f) {
        val rimAlpha = (0.34f * lg.edgeGlow * (0.5f + 0.5f * lg.glassStrength)).coerceIn(0.04f, 0.52f)
        Modifier.border(
            width = borderWidth,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = rimAlpha),
                    Color.White.copy(alpha = rimAlpha * 0.25f),
                    Color.White.copy(alpha = rimAlpha * 0.65f),
                ),
            ),
            shape = shape,
        )
    } else {
        Modifier
    }

    return this
        .then(blurModifier)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    tintColor.copy(alpha = effectiveAlpha),
                    tintColor.copy(alpha = (effectiveAlpha + 0.08f).coerceAtMost(0.92f)),
                ),
            ),
            shape = shape,
        )
        .then(specularBorder)
}

/**
 * ColorOS 17-inspired fluid spring press & drag-follow elasticity.
 * Observes pointer events passively in [PointerEventPass.Initial] so `clickable` and `Slider`
 * continue receiving every tap/drag normally.
 */
fun Modifier.colorOsFluidDragMotion(
    maxOffsetDp: Float = 8f,
    pressScale: Float = 0.94f,
    maxTiltDegrees: Float = 4f,
): Modifier = composed {
    val appearance = LocalAppearanceSettings.current
    val quality = appearance.dragMotionQuality
    val animFactor = appearance.liquidGlass.animationIntensity.coerceIn(0f, 1f)
    if (!appearance.animationsEnabled || quality == NavPlayDragMotionQuality.OFF || animFactor <= 0.02f) {
        return@composed this
    }

    var isPressed by remember { mutableStateOf(false) }
    var targetDx by remember { mutableFloatStateOf(0f) }
    var targetDy by remember { mutableFloatStateOf(0f) }

    val springSpec = spring<Float>(
        dampingRatio = if (quality == NavPlayDragMotionQuality.COLOROS_FLUID) 0.52f else Spring.DampingRatioNoBouncy,
        stiffness = if (quality == NavPlayDragMotionQuality.COLOROS_FLUID) 360f else 520f,
    )

    val resolvedPressScale = 1f - ((1f - pressScale) * (0.35f + 0.65f * animFactor))
    val scale by animateFloatAsState(
        targetValue = if (isPressed) resolvedPressScale else 1f,
        animationSpec = springSpec,
        label = "colorOsScale",
    )
    val dx by animateFloatAsState(
        targetValue = if (quality == NavPlayDragMotionQuality.COLOROS_FLUID) targetDx else 0f,
        animationSpec = springSpec,
        label = "colorOsDx",
    )
    val dy by animateFloatAsState(
        targetValue = if (quality == NavPlayDragMotionQuality.COLOROS_FLUID) targetDy else 0f,
        animationSpec = springSpec,
        label = "colorOsDy",
    )

    val maxPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        maxOffsetDp.dp.toPx()
    } * (0.3f + 0.7f * animFactor)
    this
        .pointerInput(quality, maxPx) {
            awaitPointerEventScope {
                var downPos: Offset? = null
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull()
                    if (change == null) {
                        isPressed = false
                        targetDx = 0f
                        targetDy = 0f
                        downPos = null
                        continue
                    }
                    if (change.pressed) {
                        if (!isPressed) {
                            isPressed = true
                            downPos = change.position
                        }
                        val origin = downPos ?: change.position
                        val delta = change.position - origin
                        targetDx = (delta.x * 0.28f).coerceIn(-maxPx, maxPx)
                        targetDy = (delta.y * 0.28f).coerceIn(-maxPx, maxPx)
                    } else {
                        isPressed = false
                        targetDx = 0f
                        targetDy = 0f
                        downPos = null
                    }
                }
            }
        }
        .graphicsLayer {
            val stretch = if (quality == NavPlayDragMotionQuality.COLOROS_FLUID && maxPx > 0f) {
                (kotlin.math.abs(dx) - kotlin.math.abs(dy)) / maxPx * 0.045f
            } else {
                0f
            }
            scaleX = (scale + stretch).coerceIn(0.86f, 1.08f)
            scaleY = (scale - stretch * 0.65f).coerceIn(0.86f, 1.08f)
            translationX = dx
            translationY = dy
            if (quality == NavPlayDragMotionQuality.COLOROS_FLUID && maxPx > 0f) {
                rotationZ = (dx / maxPx) * maxTiltDegrees
            }
        }
}
