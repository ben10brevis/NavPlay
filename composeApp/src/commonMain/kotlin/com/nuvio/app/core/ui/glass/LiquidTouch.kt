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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.AppearanceSettings
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayHapticStrength
import kotlinx.coroutines.launch
import kotlin.math.hypot

internal object AppHaptics {
    fun performClick(haptics: HapticFeedback, appearance: AppearanceSettings) {
        if (!appearance.hapticFeedbackEnabled) return
        val type = when (appearance.hapticStrength) {
            NavPlayHapticStrength.OFF -> return
            NavPlayHapticStrength.LIGHT -> HapticFeedbackType.TextHandleMove
            NavPlayHapticStrength.MEDIUM -> HapticFeedbackType.TextHandleMove
            NavPlayHapticStrength.STRONG -> HapticFeedbackType.LongPress
        }
        haptics.performHapticFeedback(type)
        if (appearance.hapticStrength == NavPlayHapticStrength.STRONG) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun performLongClick(haptics: HapticFeedback, appearance: AppearanceSettings) {
        if (!appearance.hapticFeedbackEnabled || appearance.hapticStrength == NavPlayHapticStrength.OFF) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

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
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val appearance = LocalAppearanceSettings.current
    val animationsEnabled = appearance.animationsEnabled
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by resolvedInteractionSource.collectIsPressedAsState()

    var touchPoint by remember { mutableStateOf(Offset.Zero) }
    var componentCenter by remember { mutableStateOf(Offset.Zero) }
    var hasTouchPoint by remember { mutableStateOf(false) }
    var lastNormalizedTouch by remember { mutableStateOf(Offset.Zero) }
    var waveOrigin by remember { mutableStateOf(Offset.Zero) }
    val waveProgress = remember { Animatable(0f) }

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
            interactionSource = resolvedInteractionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onLongClickLabel = onLongClickLabel,
            onLongClick = {
                AppHaptics.performLongClick(haptics, appearance)
                onLongClick()
            },
            onClick = {
                AppHaptics.performClick(haptics, appearance)
                onClick()
            },
        )
    } else {
        Modifier.clickable(
            interactionSource = resolvedInteractionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = {
                AppHaptics.performClick(haptics, appearance)
                onClick()
            },
        )
    }

    this
        .then(minTargetModifier)
        .then(semanticsModifier)
        .pointerInput(enabled, animationsEnabled, showWave) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    componentCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                    if (change.pressed) {
                        val wasPressed = hasTouchPoint
                        touchPoint = change.position
                        hasTouchPoint = true
                        if (!wasPressed) {
                            waveOrigin = change.position
                            if (animationsEnabled && showWave) {
                                scope.launch {
                                    waveProgress.snapTo(0f)
                                    waveProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 450),
                                    )
                                }
                            }
                        }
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
            val progress = waveProgress.value
            val bloomAlpha = glowAlpha.coerceIn(0f, 1f)
            val showBloom = hasTouchPoint && bloomAlpha > 0.01f
            val showRippleWave = showWave && progress in 0.001f..0.999f
            if (!showBloom && !showRippleWave) return@drawWithContent
            val drawOverlay: DrawScope.() -> Unit = {
                if (showBloom) {
                    val bloomRadius = (size.maxDimension * 0.62f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.24f * bloomAlpha),
                                secondaryAccent.copy(alpha = 0.12f * bloomAlpha),
                                Color.Transparent,
                            ),
                            center = touchPoint,
                            radius = bloomRadius,
                        ),
                        center = touchPoint,
                        radius = bloomRadius,
                    )
                }
                if (showRippleWave) {
                    val maxRadius = hypot(size.width, size.height).coerceAtLeast(1f)
                    val currentRadius = (maxRadius * (0.08f + 0.92f * progress)).coerceAtLeast(1f)
                    val waveAlpha = (1f - progress) * 0.55f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = waveAlpha * 0.24f),
                                accent.copy(alpha = waveAlpha * 0.16f),
                                Color.Transparent,
                            ),
                            center = waveOrigin,
                            radius = currentRadius,
                        ),
                        center = waveOrigin,
                        radius = currentRadius,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = waveAlpha * 0.72f),
                        center = waveOrigin,
                        radius = currentRadius,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                    )
                    if (progress > 0.14f) {
                        val p2 = ((progress - 0.14f) / 0.86f).coerceIn(0f, 1f)
                        val r2 = (maxRadius * (0.08f + 0.85f * p2)).coerceAtLeast(1f)
                        val a2 = (1f - p2) * 0.36f
                        drawCircle(
                            color = Color.White.copy(alpha = a2),
                            center = waveOrigin,
                            radius = r2,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.1.dp.toPx()),
                        )
                    }
                }
            }
            if (clipShape != null) {
                val outline = clipShape.createOutline(size, layoutDirection, this)
                val path = Path().apply { addOutline(outline) }
                clipPath(path) { drawOverlay() }
            } else {
                clipRect { drawOverlay() }
            }
        }
        .then(clickModifier)
}
