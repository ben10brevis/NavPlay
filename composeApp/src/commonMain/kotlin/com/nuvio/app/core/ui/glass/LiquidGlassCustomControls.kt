package com.nuvio.app.core.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

/**
 * Custom iOS 27-inspired optical Liquid Glass slider.
 *
 * Features:
 * - Thin transparent glass track with subtle rim border
 * - Smooth active accent track
 * - Circular optical glass thumb with specular edge illumination and reflective highlight
 * - Enlarges & brightens on touch, settles smoothly on release
 * - Current formatted value displayed on the right
 * - Minimum 48dp touch height and full accessibility semantics
 */
@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    valueText: String? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    showValueText: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    val style = LocalGlassStyle.current
    val anim = LocalAnimationTokens.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val externalFraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var isTouching by remember { mutableStateOf(false) }
    var dragFraction by remember(clamped) { mutableFloatStateOf(externalFraction) }
    val targetFraction = if (isTouching) dragFraction else externalFraction
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (isTouching) tween(durationMillis = 0) else spring(
            dampingRatio = 0.85f,
            stiffness = 620f,
        ),
        label = "liquidGlassSliderFraction",
    )

    val thumbScaleX by animateFloatAsState(
        targetValue = if (isTouching && enabled) 1f + 0.36f * style.deformationStrength else 1f,
        animationSpec = if (anim.isMotionActive) {
            LiquidGlassPhysics.Springs.HoverX.toFloatSpec(
                intensity = style.animationIntensity,
                bounce = style.bounceStrength,
            )
        } else {
            tween(0)
        },
        label = "liquidGlassThumbScaleX",
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = if (isTouching && enabled) 1f + 0.22f * style.deformationStrength else 1f,
        animationSpec = if (anim.isMotionActive) {
            LiquidGlassPhysics.Springs.HoverY.toFloatSpec(
                intensity = style.animationIntensity,
                bounce = style.bounceStrength,
            )
        } else {
            tween(0)
        },
        label = "liquidGlassThumbScaleY",
    )
    val thumbScale = (thumbScaleX + thumbScaleY) * 0.5f
    val highlightBoost by animateFloatAsState(
        targetValue = if (isTouching && enabled) 1f else 0f,
        animationSpec = tween(140),
        label = "liquidGlassThumbGlow",
    )

    val formattedValue = valueText ?: "${(targetFraction * 100f).roundToInt()}%"
    val accent = tokens.colors.accent
    val accentStrong = tokens.colors.accentStrong
    val trackFillColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.12f)
    val trackRimColor = if (isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.65f)
    val semanticLabel = label ?: "Slider"

    fun fractionFromX(xPx: Float): Float {
        val raw = (xPx / widthPx).coerceIn(0f, 1f)
        return if (isRtl) 1f - raw else raw
    }

    fun emitFraction(fraction: Float) {
        dragFraction = fraction
        val mapped = valueRange.start + fraction * span
        onValueChange(mapped.coerceIn(valueRange.start, valueRange.endInclusive))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) tokens.colors.textPrimary else tokens.colors.textMuted,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = formattedValue,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) accentStrong else tokens.colors.textMuted,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .semantics {
                        contentDescription = "$semanticLabel: $formattedValue"
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = clamped,
                            range = valueRange,
                        )
                        setProgress { requested ->
                            if (!enabled) return@setProgress false
                            val bounded = requested.coerceIn(valueRange.start, valueRange.endInclusive)
                            onValueChange(bounded)
                            onValueChangeFinished?.invoke()
                            true
                        }
                    }
                    .then(
                        if (enabled) {
                            Modifier
                                .pointerInput(enabled, isRtl, valueRange) {
                                    detectTapGestures(
                                        onPress = { offset ->
                                            isTouching = true
                                            emitFraction(fractionFromX(offset.x))
                                            tryAwaitRelease()
                                            isTouching = false
                                            onValueChangeFinished?.invoke()
                                        },
                                    )
                                }
                                .pointerInput(enabled, isRtl, valueRange) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            isTouching = true
                                            emitFraction(fractionFromX(offset.x))
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            change.consume()
                                            emitFraction(fractionFromX(change.position.x))
                                        },
                                        onDragEnd = {
                                            isTouching = false
                                            onValueChangeFinished?.invoke()
                                        },
                                        onDragCancel = {
                                            isTouching = false
                                        },
                                    )
                                }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
                ) {
                    val thumbBaseRadius = 10.5.dp.toPx()
                    val thumbRadius = thumbBaseRadius * thumbScale
                    val trackPad = thumbBaseRadius * 1.25f
                    val usableWidth = (size.width - trackPad * 2f).coerceAtLeast(1f)
                    val trackHeight = 5.dp.toPx()
                    val trackTop = (size.height - trackHeight) * 0.5f
                    val corner = CornerRadius(trackHeight * 0.5f, trackHeight * 0.5f)

                    // Thin transparent glass track
                    drawRoundRect(
                        color = trackFillColor,
                        topLeft = Offset(trackPad, trackTop),
                        size = Size(usableWidth, trackHeight),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = trackRimColor,
                        topLeft = Offset(trackPad, trackTop),
                        size = Size(usableWidth, trackHeight),
                        cornerRadius = corner,
                        style = Stroke(width = 0.75.dp.toPx()),
                    )

                    val fraction = animatedFraction.coerceIn(0f, 1f)
                    val visualStart = if (isRtl) trackPad + usableWidth * (1f - fraction) else trackPad
                    val activeWidth = usableWidth * fraction
                    val thumbCenterX = if (isRtl) {
                        trackPad + usableWidth * (1f - fraction)
                    } else {
                        trackPad + activeWidth
                    }
                    val thumbCenterY = size.height * 0.5f

                    // Clear water meniscus active track + specular shimmer
                    if (activeWidth > 1f) {
                        val waterStart = if (isDark) Color.White.copy(alpha = 0.34f) else accent.copy(alpha = 0.45f)
                        val waterEnd = if (isDark) Color.White.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.90f)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(waterStart, waterEnd),
                                startX = visualStart,
                                endX = visualStart + activeWidth,
                            ),
                            topLeft = Offset(visualStart, trackTop),
                            size = Size(activeWidth, trackHeight),
                            cornerRadius = corner,
                        )
                    }

                    // Clear water specular halo glow on touch
                    if (highlightBoost > 0.01f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.38f * highlightBoost),
                                    Color.Transparent,
                                ),
                                center = Offset(thumbCenterX, thumbCenterY),
                                radius = thumbRadius * 2.15f,
                            ),
                            radius = thumbRadius * 2.15f,
                            center = Offset(thumbCenterX, thumbCenterY),
                        )
                    }

                    // Subtle pill shadow (only clear/elevated lens casts deeper shadow)
                    val thumbWidth = thumbBaseRadius * thumbScaleX * (2.30f + 0.62f * highlightBoost)
                    val thumbHeight = thumbBaseRadius * thumbScaleY * (1.50f + 0.28f * highlightBoost)
                    val thumbLeft = thumbCenterX - thumbWidth * 0.5f
                    val thumbTop = thumbCenterY - thumbHeight * 0.5f
                    val thumbCorner = CornerRadius(thumbHeight * 0.5f, thumbHeight * 0.5f)

                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.24f + 0.10f * highlightBoost),
                        topLeft = Offset(thumbLeft, thumbTop + 1.4.dp.toPx()),
                        size = Size(thumbWidth, thumbHeight),
                        cornerRadius = thumbCorner,
                    )

                    // Frosted resting pill -> Clear refracting lens on touch/drag (pressedLens)
                    val frostAmount = (1f - highlightBoost * 0.85f).coerceIn(0.10f, 1f)
                    val thumbCoreAlpha = if (style.enabled) {
                        (0.24f + 0.68f * frostAmount * (1f - style.transparency * 0.25f)).coerceIn(0.20f, 0.94f)
                    } else {
                        0.92f
                    }
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.38f + 0.58f * frostAmount).coerceAtMost(0.98f)),
                                (if (isDark) Color(0xFF1A2236) else Color(0xFFF3F6FC)).copy(alpha = thumbCoreAlpha),
                                Color.White.copy(alpha = 0.28f + 0.36f * frostAmount),
                            ),
                            startY = thumbTop,
                            endY = thumbTop + thumbHeight,
                        ),
                        topLeft = Offset(thumbLeft, thumbTop),
                        size = Size(thumbWidth, thumbHeight),
                        cornerRadius = thumbCorner,
                    )

                    // Optical reflective highlight inside lens (top-left glint)
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.72f + 0.22f * highlightBoost) * (0.4f + 0.6f * style.reflectionIntensity)),
                                Color.White.copy(alpha = 0.14f * style.reflectionIntensity),
                                Color.Transparent,
                            ),
                            center = Offset(thumbCenterX - thumbWidth * 0.18f, thumbCenterY - thumbHeight * 0.20f),
                            radius = thumbWidth * 0.55f,
                        ),
                        topLeft = Offset(thumbLeft, thumbTop),
                        size = Size(thumbWidth, thumbHeight),
                        cornerRadius = thumbCorner,
                    )

                    // Specular edge illumination rim
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.92f),
                                accentStrong.copy(alpha = 0.34f + 0.42f * highlightBoost),
                                Color.White.copy(alpha = 0.48f + 0.24f * highlightBoost),
                            ),
                            start = Offset(thumbLeft, thumbTop),
                            end = Offset(thumbLeft + thumbWidth, thumbTop + thumbHeight),
                        ),
                        topLeft = Offset(thumbLeft, thumbTop),
                        size = Size(thumbWidth, thumbHeight),
                        cornerRadius = thumbCorner,
                        style = Stroke(width = (1.10f + 0.55f * highlightBoost).dp.toPx()),
                    )
                }
            }

            if (label.isNullOrBlank() && showValueText) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = formattedValue,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) accentStrong else tokens.colors.textMuted,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(48.dp),
                )
            }
        }
    }
}

/**
 * iOS 27-inspired Liquid Glass pill toggle switch.
 */
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescriptionText: String? = null,
) {
    com.nuvio.app.core.ui.ott.OttToggleSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier.semantics {
            if (!contentDescriptionText.isNullOrBlank()) {
                contentDescription = contentDescriptionText
            }
        },
    )
}

@Composable
private fun LegacyUnusedLiquidGlassToggleStub(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescriptionText: String? = null,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val haptics = LocalHapticFeedback.current
    val style = LocalGlassStyle.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (anim.isMotionActive) {
            spring(dampingRatio = 0.72f, stiffness = 480f)
        } else {
            tween(0)
        },
        label = "liquidGlassToggleProgress",
    )
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> tokens.colors.accent.copy(alpha = if (style.enabled) 0.90f else 0.96f)
            isDark -> Color.White.copy(alpha = 0.16f)
            else -> Color(0xFF0F172A).copy(alpha = 0.16f)
        },
        animationSpec = tween(160),
        label = "liquidGlassToggleTrack",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) {
            Color.White.copy(alpha = (0.48f * style.borderIntensity.coerceAtLeast(0.35f)).coerceIn(0.08f, 0.65f))
        } else {
            Color.White.copy(alpha = if (isDark) (0.24f * style.borderIntensity.coerceAtLeast(0.25f)) else 0.60f)
        },
        animationSpec = tween(160),
        label = "liquidGlassToggleBorder",
    )

    val trackWidth = 54.dp
    val trackHeight = 30.dp
    val thumbWidth = 28.dp
    val thumbHeight = 24.dp
    val thumbPad = 3.dp
    val isTravelling = thumbProgress > 0.05f && thumbProgress < 0.95f
    val lensMorph by animateFloatAsState(
        targetValue = if (isTravelling) 1f else 0f,
        animationSpec = anim.liquidSquishSpring(),
        label = "liquidGlassToggleLens",
    )

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(CircleShape)
            .background(trackColor)
            .border(BorderStroke(0.85.dp, borderColor), CircleShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = { next ->
                    if (anim.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onCheckedChange(next)
                },
            )
            .semantics {
                if (!contentDescriptionText.isNullOrBlank()) {
                    contentDescription = contentDescriptionText
                }
            }
            .padding(thumbPad),
        contentAlignment = Alignment.CenterStart,
    ) {
        val travelDp = trackWidth - thumbWidth - thumbPad * 2
        val knobFrost = (1f - lensMorph * 0.65f).coerceIn(0.30f, 1f)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (travelDp * thumbProgress).roundToPx(),
                        y = 0,
                    )
                }
                .graphicsLayer {
                    scaleX = 1f + 0.14f * lensMorph
                    scaleY = 1f + 0.10f * lensMorph
                }
                .size(width = thumbWidth, height = thumbHeight)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = knobFrost),
                            Color(0xFFE6EEFA).copy(alpha = knobFrost * 0.92f),
                        ),
                    ),
                )
                .border(
                    BorderStroke((0.75f + 0.55f * lensMorph).dp, Color.White.copy(alpha = 0.88f)),
                    CircleShape,
                ),
        )
    }
}

@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    style: GlassStyle = LocalGlassStyle.current,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    tintColor: Color = style.backgroundTint,
    tintAlpha: Float = style.tintOpacity,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        style = style,
        hazeState = hazeState,
        shape = shape,
        tintColor = tintColor,
        tintAlpha = tintAlpha,
        useBackdropBlur = style.blurRadius > 0.dp && hazeState != null,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true,
    selected: Boolean = false,
    tint: Color = if (selected) MaterialTheme.nuvio.colors.accentStrong else MaterialTheme.nuvio.colors.textPrimary,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
) {
    GlassIconButton(
        onClick = onClick,
        icon = icon,
        contentDescription = contentDescription,
        modifier = modifier,
        size = size,
        iconSize = iconSize,
        enabled = enabled,
        selected = selected,
        tint = tint,
        hazeState = hazeState,
    )
}

@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    actions: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        hazeState = hazeState,
        actions = actions,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiquidGlassBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    showDragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    NuvioModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        showDragHandle = showDragHandle,
        content = content,
    )
}
