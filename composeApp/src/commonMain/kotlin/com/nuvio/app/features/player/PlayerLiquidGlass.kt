package com.nuvio.app.features.player
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.glass.liquidGlassInteractive

/**
 * Pure 0dp-blur Clear Liquid Glass capsule surface.
 * Uses transparent glass depth, delicate top internal specular highlight, and a thin
 * reflective border (15-25% white) so live video remains sharply visible underneath.
 */
@Composable
internal fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    dragMotionEnabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val glassStyle = com.nuvio.app.core.ui.glass.LocalGlassStyle.current
    val appearance = com.nuvio.app.core.ui.appearance.LocalAppearanceSettings.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val animFactor = if (glassStyle.enabled) (0.35f + 0.65f * glassStyle.animationIntensity) else 0.5f
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && enabled) 1f - (0.06f * animFactor) else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 500f),
        label = "liquidGlassScale",
    )
    val clarity = appearance.playerGlassClarity.coerceIn(0.04f, 0.40f)
    val rimPref = appearance.playerGlassRimIntensity.coerceIn(0.15f, 0.90f)
    val dragFactor = appearance.playerGlassDragIntensity.coerceIn(0.0f, 1.50f)

    val baseHighlight = if (glassStyle.enabled) ((clarity + 0.06f) * glassStyle.glassStrength).coerceIn(0.04f, 0.40f) else 0f
    val highlightAlpha by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && enabled) (baseHighlight + 0.10f).coerceAtMost(0.46f) else baseHighlight,
        animationSpec = tween(120),
        label = "liquidGlassHighlight",
    )

    val rimAlpha = if (glassStyle.enabled) (rimPref * (0.65f + 0.35f * glassStyle.borderIntensity)).coerceIn(0.12f, 0.85f) else 0.18f
    val borderBrush = remember(rimAlpha) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = rimAlpha),
                Color.White.copy(alpha = rimAlpha * 0.36f),
                Color.White.copy(alpha = rimAlpha * 0.78f),
            ),
        )
    }

    val tintFloor = if (glassStyle.enabled) ((1f - glassStyle.transparency) * 0.16f).coerceIn(0.02f, 0.22f) else 0.72f
    val bodyBrush = remember(isPressed, glassStyle.enabled, tintFloor, glassStyle.glassStrength, clarity) {
        if (!glassStyle.enabled) {
            Brush.verticalGradient(listOf(Color(0xFF141822).copy(alpha = 0.78f), Color(0xFF0A0C12).copy(alpha = 0.84f)))
        } else {
            val strength = glassStyle.glassStrength.coerceIn(0.25f, 1f)
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isPressed) (clarity + 0.10f).coerceAtMost(0.45f) else (clarity * strength).coerceIn(0.04f, 0.36f)),
                    Color.White.copy(alpha = (clarity * 0.35f * strength).coerceIn(0.01f, 0.14f)),
                    Color.Black.copy(alpha = tintFloor),
                ),
            )
        }
    }

    Box(
        modifier = modifier
            .then(
                if (dragMotionEnabled && enabled && dragFactor > 0.01f) {
                    Modifier.liquidGlassInteractive(
                        maxOffsetDp = 7f * dragFactor,
                        pressScale = 0.94f,
                        maxTiltDegrees = 3.5f * dragFactor,
                    )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.22f),
            )
            .clip(shape)
            .background(bodyBrush)
            .drawWithCache {
                val topHighlight = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = highlightAlpha),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.40f,
                )
                val bottomRim = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.06f),
                    ),
                    startY = size.height * 0.72f,
                    endY = size.height,
                )
                onDrawBehind {
                    drawRect(brush = topHighlight)
                    drawRect(brush = bottomRim)
                }
            }
            .border(BorderStroke(0.85.dp, borderBrush), shape)
            .then(
                if (onClick != null) {
                    Modifier.liquidTouch(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Circular or pill Clear Liquid Glass icon button with 0dp blur and crisp white icon contrast.
 */
@Composable
internal fun LiquidGlassButton(
    onClick: () -> Unit,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    icon: ImageVector? = null,
    painter: Painter? = null,
    tint: Color = Color.White,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    dragMotionEnabled: Boolean = true,
) {
    LiquidGlassCapsule(
        modifier = modifier.size(size),
        shape = shape,
        onClick = onClick,
        enabled = enabled,
        dragMotionEnabled = dragMotionEnabled,
    ) {
        when {
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
            painter != null -> Icon(
                painter = painter,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Clear Liquid Glass horizontal slider supporting tap-to-seek/set, smooth drag,
 * optional buffered track, optional chapter marks, and animated handle.
 */
@Composable
internal fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    bufferedFraction: Float = 0f,
    enabled: Boolean = true,
    trackHeight: Dp = 6.dp,
    activeTrackHeight: Dp = 8.dp,
    touchHeight: Dp = 32.dp,
    showHandleAlways: Boolean = false,
    chapterFractions: List<Float> = emptyList(),
    semanticDescription: String? = null,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    val displayFraction = if (isDragging) dragFraction else value.coerceIn(0f, 1f)

    val animatedTrackHeight by animateDpAsState(
        targetValue = if (isDragging) activeTrackHeight else trackHeight,
        animationSpec = tween(140),
        label = "liquidGlassTrackHeight",
    )
    val thumbRadius by animateDpAsState(
        targetValue = when {
            isDragging -> 7.5.dp
            showHandleAlways -> 5.dp
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f),
        label = "liquidGlassThumbRadius",
    )
    val glowRadius by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 0.dp,
        animationSpec = tween(140),
        label = "liquidGlassThumbGlow",
    )

    val latestOnValueChange = rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished = rememberUpdatedState(onValueChangeFinished)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(touchHeight)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .semantics {
                    if (!semanticDescription.isNullOrBlank()) {
                        contentDescription = semanticDescription
                    }
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = displayFraction,
                        range = 0f..1f,
                    )
                    if (enabled) {
                        setProgress { targetValue ->
                            val clamped = targetValue.coerceIn(0f, 1f)
                            latestOnValueChange.value(clamped)
                            latestOnValueChangeFinished.value?.invoke(clamped)
                            true
                        }
                    }
                }
                .then(
                    if (enabled) {
                        Modifier
                            .pointerInput(enabled) {
                                detectTapGestures { offset ->
                                    val target = (offset.x / widthPx).coerceIn(0f, 1f)
                                    latestOnValueChange.value(target)
                                    latestOnValueChangeFinished.value?.invoke(target)
                                }
                            }
                            .pointerInput(enabled) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        isDragging = true
                                        val target = (offset.x / widthPx).coerceIn(0f, 1f)
                                        dragFraction = target
                                        latestOnValueChange.value(target)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val target = (change.position.x / widthPx).coerceIn(0f, 1f)
                                        dragFraction = target
                                        latestOnValueChange.value(target)
                                    },
                                    onDragEnd = {
                                        val finalFraction = dragFraction
                                        isDragging = false
                                        latestOnValueChangeFinished.value?.invoke(finalFraction)
                                    },
                                    onDragCancel = {
                                        val finalFraction = dragFraction
                                        isDragging = false
                                        latestOnValueChangeFinished.value?.invoke(finalFraction)
                                    },
                                )
                            }
                    } else {
                        Modifier
                    },
                )
                .drawBehind {
                    val h = animatedTrackHeight.toPx()
                    val y = (size.height - h) / 2f
                    val r = CornerRadius(h / 2f, h / 2f)

                    // Base glass track
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.24f),
                        topLeft = Offset(0f, y),
                        size = Size(size.width, h),
                        cornerRadius = r,
                    )

                    // Subtle buffered track
                    val buf = bufferedFraction.coerceIn(0f, 1f)
                    if (buf > 0f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.36f),
                            topLeft = Offset(0f, y),
                            size = Size(size.width * buf, h),
                            cornerRadius = r,
                        )
                    }

                    // Bright white water-flow played progress with specular highlight
                    val fillW = (size.width * displayFraction).coerceIn(0f, size.width)
                    if (fillW > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.88f),
                                    Color.White,
                                    Color(0xFFD8F3FF),
                                ),
                                startX = 0f,
                                endX = fillW.coerceAtLeast(1f),
                            ),
                            topLeft = Offset(0f, y),
                            size = Size(fillW, h),
                            cornerRadius = r,
                        )
                    }

                    // Optional chapter tick marks
                    if (chapterFractions.isNotEmpty()) {
                        val markW = 2.dp.toPx()
                        chapterFractions.forEach { frac ->
                            if (frac > 0f && frac < 1f) {
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.50f),
                                    topLeft = Offset(size.width * frac - markW / 2f, y),
                                    size = Size(markW, h),
                                )
                            }
                        }
                    }

                    // Refractive water-drop thumb
                    val thumbR = thumbRadius.toPx()
                    if (thumbR > 0.1f) {
                        val center = Offset(fillW.coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR)), size.height / 2f)
                        val gR = glowRadius.toPx()
                        if (gR > 0.1f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.34f),
                                        Color.Transparent,
                                    ),
                                    center = center,
                                    radius = gR,
                                ),
                                radius = gR,
                                center = center,
                            )
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White,
                                    Color(0xFFE0F4FF).copy(alpha = 0.92f),
                                ),
                                center = Offset(center.x - thumbR * 0.25f, center.y - thumbR * 0.25f),
                                radius = thumbR * 1.4f,
                            ),
                            radius = thumbR,
                            center = center,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = thumbR,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                },
        )
    }
}
