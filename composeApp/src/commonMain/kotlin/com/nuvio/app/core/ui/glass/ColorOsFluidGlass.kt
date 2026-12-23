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
        (forceLiveBlur ?: (appearance.playerControlsLiveBlurEnabled || appearance.liveBlurEverywhereEnabled))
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

    val activeHazeState = hazeState
    val blurModifier = if (canBlur && activeHazeState != null) {
        Modifier.hazeEffect(
            state = activeHazeState,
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

    val rimAlpha = if (style.enabled && lg.edgeGlow > 0.02f) {
        (0.34f * lg.edgeGlow * (0.5f + 0.5f * lg.glassStrength)).coerceIn(0.04f, 0.52f)
    } else {
        0f
    }
    val rimBrush = remember(rimAlpha) {
        if (rimAlpha > 0f) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = rimAlpha),
                    Color.White.copy(alpha = rimAlpha * 0.25f),
                    Color.White.copy(alpha = rimAlpha * 0.65f),
                ),
            )
        } else {
            null
        }
    }
    val specularBorder = if (rimBrush != null) {
        Modifier.border(
            width = borderWidth,
            brush = rimBrush,
            shape = shape,
        )
    } else {
        Modifier
    }

    val fillBrush = remember(tintColor, effectiveAlpha) {
        Brush.verticalGradient(
            colors = listOf(
                tintColor.copy(alpha = effectiveAlpha),
                tintColor.copy(alpha = (effectiveAlpha + 0.08f).coerceAtMost(0.92f)),
            ),
        )
    }

    return this
        .then(blurModifier)
        .background(
            brush = fillBrush,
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
): Modifier = liquidGlassInteractive(
    maxOffsetDp = maxOffsetDp,
    pressScale = pressScale,
    maxTiltDegrees = maxTiltDegrees,
    reflectionEnabled = true,
)
