package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Unified iOS 27 Liquid Glass touch modifier.
 *
 * Replaces Material ripple everywhere with:
 * - Spring press scale (`0.94` -> overshoot `~1.04` on release -> `1.0`),
 *   using `dampingRatio = 0.55f, stiffness = 380f`.
 * - Subtle finger-following tilt and micro-translation toward the touch point.
 * - Radial accent bloom originating at the exact touch point + soft outer glow.
 * - Expanding cyan-to-violet wave that fades out over 450 ms.
 * - Light haptic feedback on press.
 * - Accessibility: `Role.Button`, optional 48dp minimum target, optional contentDescription.
 * - Respects reduced-motion settings (`!appearance.animationsEnabled`): opacity change only.
 */
fun Modifier.liquidTouch(
    enabled: Boolean = true,
    accent: Color = LiquidTokens.Colors.AccentCyan,
    secondaryAccent: Color = LiquidTokens.Colors.AccentViolet,
    role: Role = Role.Button,
    contentDescription: String? = null,
    enforceMinTouchTarget: Boolean = false,
    onClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    maxTiltDegrees: Float = 3.5f,
    maxShiftPx: Float = 6f,
    pressScale: Float = LiquidTokens.Motion.TouchPressScale,
    clipShape: Shape? = null,
    showWave: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val appearance = LocalAppearanceSettings.current
    val animationsEnabled = appearance.animationsEnabled
    val hapticsEnabled = appearance.hapticFeedbackEnabled
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    var touchPoint by remember { mutableStateOf(Offset.Zero) }
    var componentCenter by remember { mutableStateOf(Offset.Zero) }
    var hasTouchPoint by remember { mutableStateOf(false) }
    var lastNormalizedTouch by remember { mutableStateOf(Offset.Zero) }

    val waveProgress = remember { Animatable(1f) }
    val scaleTarget = if (isPressed && enabled) pressScale else 1f
    val animatedPressScale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = if (animationsEnabled) LiquidTokens.Motion.touchScaleSpring() else tween(0),
        label = "liquidTouchScale",
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (!animationsEnabled && isPressed && enabled) 0.72f else 1f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 0 else 100),
        label = "liquidTouchAlpha",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed && enabled && animationsEnabled) 1f else 0f,
        animationSpec = if (animationsEnabled) LiquidTokens.Motion.touchScaleSpring() else tween(0),
        label = "liquidTouchGlow",
    )

    androidx.compose.runtime.LaunchedEffect(isPressed, enabled, animationsEnabled, showWave) {
        if (isPressed && enabled && animationsEnabled && showWave) {
            waveProgress.snapTo(0f)
            waveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(LiquidTokens.Motion.TouchWaveDurationMs),
            )
        }
    }

    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    val minTargetModifier = if (enforceMinTouchTarget) {
        Modifier.defaultMinSize(
            minWidth = LiquidTokens.Motion.MinTouchTarget,
            minHeight = LiquidTokens.Motion.MinTouchTarget,
        )
    } else {
        Modifier
    }

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onLongClickLabel = onLongClickLabel,
            onLongClick = {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onLongClick()
            },
            onClick = {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        )
    }

    this
        .then(minTargetModifier)
        .then(semanticsModifier)
        .pointerInput(enabled, animationsEnabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    componentCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                    if (change.pressed) {
                        touchPoint = change.position
                        hasTouchPoint = true
                        if (componentCenter.x > 0f && componentCenter.y > 0f) {
                            lastNormalizedTouch = Offset(
                                x = ((change.position.x - componentCenter.x) / componentCenter.x).coerceIn(-1f, 1f),
                                y = ((change.position.y - componentCenter.y) / componentCenter.y).coerceIn(-1f, 1f),
                            )
                        }
                    } else {
                        hasTouchPoint = false
                    }
                }
            }
        }
        .graphicsLayer {
            alpha = pressAlpha
            if (animationsEnabled) {
                scaleX = animatedPressScale
                scaleY = animatedPressScale
                val tiltFactor = glowAlpha.coerceIn(0f, 1.25f)
                if (tiltFactor > 0.005f) {
                    val nx = lastNormalizedTouch.x
                    val ny = lastNormalizedTouch.y
                    translationX = nx * maxShiftPx * tiltFactor
                    translationY = ny * maxShiftPx * tiltFactor
                    rotationY = nx * maxTiltDegrees * tiltFactor
                    rotationX = -ny * maxTiltDegrees * tiltFactor
                    cameraDistance = 12f * density
                } else {
                    translationX = 0f
                    translationY = 0f
                    rotationX = 0f
                    rotationY = 0f
                }
            }
        }
        .drawWithContent {
            drawContent()
            if (!animationsEnabled || !enabled) return@drawWithContent
            val center = if (hasTouchPoint) touchPoint else Offset(size.width * 0.5f, size.height * 0.5f)
            val maxDim = hypot(size.width, size.height).coerceAtLeast(1f)

            val drawWaterEffects: DrawScope.() -> Unit = {
                // 1. Soft optical water droplet sheen blooming from touch point (circular, fades cleanly to transparent)
                if (glowAlpha > 0.01f) {
                    val sheenRadius = (maxDim * 0.55f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = 0.20f * glowAlpha),
                                0.45f to Color.White.copy(alpha = 0.07f * glowAlpha),
                                1.0f to Color.Transparent,
                            ),
                            center = center,
                            radius = sheenRadius,
                        ),
                        radius = sheenRadius,
                        center = center,
                    )
                }

                // 2. Double concentric clear water caustic ripples fading out over 450ms
                val wp = waveProgress.value
                if (wp < 0.995f) {
                    val r1 = (maxDim * 0.08f + maxDim * 0.78f * wp).coerceAtLeast(1f)
                    val fade1 = (1f - wp) * (1f - wp)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.48f * fade1),
                        radius = r1,
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = (2.0f - 1.0f * wp).coerceAtLeast(0.8f).dp.toPx()),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f * fade1),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = r1,
                        ),
                        radius = r1,
                        center = center,
                    )

                    val wp2 = ((wp - 0.14f) / 0.86f).coerceIn(0f, 1f)
                    if (wp2 > 0.01f && wp2 < 0.99f) {
                        val r2 = (maxDim * 0.06f + maxDim * 0.68f * wp2).coerceAtLeast(1f)
                        val fade2 = (1f - wp2) * (1f - wp2)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.32f * fade2),
                            radius = r2,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.1.dp.toPx()),
                        )
                    }
                }
            }

            if (clipShape != null) {
                val path = Path().apply {
                    addOutline(clipShape.createOutline(size, layoutDirection, this@drawWithContent))
                }
                clipPath(path) { drawWaterEffects() }
            } else {
                clipRect { drawWaterEffects() }
            }
        }
        .then(clickModifier)
}
