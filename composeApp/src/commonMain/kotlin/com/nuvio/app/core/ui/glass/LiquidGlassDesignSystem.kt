package com.nuvio.app.core.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.OttSettingsExpandableSection

/**
 * Unified iOS 27 Liquid Water Glass Design System for NavPlay.
 *
 * All components share [LocalGlassStyle], [LiquidGlassPhysics], and [liquidGlassInteractive]
 * so transparency, refraction, reflection, bounce, and deformation settings drive the entire
 * application consistently from a single source of truth.
 *
 * Interaction physics adapted from https://github.com/bilalgursen/liquid-glass
 * MIT License — Copyright (c) 2026 Bilal Abdullah Gürşen
 */

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalGlassStyle.current.cornerRadius,
    tintAlpha: Float = LocalGlassStyle.current.tintOpacity,
    content: @Composable BoxScope.() -> Unit,
) = GlassSurface(
    modifier = modifier,
    shape = RoundedCornerShape(cornerRadius),
    tintAlpha = tintAlpha,
    content = content,
)

@Composable
fun LiquidGlassCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    circular: Boolean = false,
    size: Dp = 24.dp,
) {
    val style = LocalGlassStyle.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val fillProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = LiquidGlassPhysics.Springs.Expand.toFloatSpec(
            intensity = style.animationIntensity,
            bounce = style.bounceStrength,
        ),
        label = "lgCheckboxFill",
    )
    // Clear glass cap swells when pressed (Checkbox.tsx CAP = 1.2x feel)
    val capScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 1.22f else 1f,
        animationSpec = LiquidGlassPhysics.Springs.Press.toFloatSpec(
            intensity = style.animationIntensity,
            bounce = style.bounceStrength,
        ),
        label = "lgCheckboxCapScale",
    )
    val shape = if (circular) CircleShape else RoundedCornerShape(size * 0.30f)
    val rimColor by animateColorAsState(
        targetValue = if (checked) {
            NavPlayOttColors.BrandCyan.copy(alpha = 0.78f)
        } else {
            Color.White.copy(alpha = (0.38f * style.borderIntensity).coerceIn(0.12f, 0.50f))
        },
        animationSpec = tween(160),
        label = "lgCheckboxRim",
    )

    Row(
        modifier = modifier
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = { next ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = capScale
                    scaleY = capScale
                    alpha = if (enabled) 1f else 0.45f
                }
                .clip(shape)
                .background(Color.White.copy(alpha = if (pressed) 0.16f else 0.08f))
                .border(BorderStroke(0.9.dp, rimColor), shape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val r = if (circular) this.size.minDimension * 0.5f else this.size.minDimension * 0.30f
                if (fillProgress > 0.01f) {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(
                                NavPlayOttColors.BrandBlue.copy(alpha = fillProgress.coerceIn(0f, 1f)),
                                NavPlayOttColors.BrandCyan.copy(alpha = (fillProgress * 0.88f).coerceIn(0f, 1f)),
                            ),
                        ),
                        cornerRadius = CornerRadius(r, r),
                    )
                    // Animated checkmark drawn beneath the specular glass sheen
                    val w = this.size.width
                    val h = this.size.height
                    val p = fillProgress.coerceIn(0f, 1f)
                    val path = Path().apply {
                        moveTo(w * 0.25f, h * 0.52f)
                        if (p < 0.45f) {
                            val t = p / 0.45f
                            lineTo(
                                w * (0.25f + 0.18f * t),
                                h * (0.52f + 0.18f * t),
                            )
                        } else {
                            lineTo(w * 0.43f, h * 0.70f)
                            val t = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                            lineTo(
                                w * (0.43f + 0.33f * t),
                                h * (0.70f - 0.36f * t),
                            )
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(
                            width = (w * 0.12f).coerceAtLeast(2f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
                // Crisp clear-water top specular dome reflection
                val refl = style.reflectionIntensity.coerceIn(0f, 1f)
                if (refl > 0.02f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f * refl),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = this.size.height * 0.52f,
                        ),
                        cornerRadius = CornerRadius(r, r),
                    )
                }
            }
        }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) Color.White else NavPlayOttColors.TextMuted,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun LiquidGlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = NavPlayOttColors.BrandCyan,
) {
    val style = LocalGlassStyle.current
    Row(
        modifier = modifier
            .liquidGlassInteractive(maxOffsetDp = 3f, pressScale = 1.04f, maxTiltDegrees = 1.5f)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.18f))
            .border(
                BorderStroke(
                    0.75.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = (0.48f * style.borderIntensity).coerceIn(0.14f, 0.56f)),
                            accentColor.copy(alpha = 0.36f),
                        ),
                    ),
                ),
                CircleShape,
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun LiquidGlassProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    accentColor: Color = NavPlayOttColors.BrandCyan,
) {
    val style = LocalGlassStyle.current
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(
                BorderStroke(0.5.dp, Color.White.copy(alpha = (0.24f * style.borderIntensity).coerceIn(0.08f, 0.32f))),
                CircleShape,
            ),
    ) {
        if (clamped > 0.005f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val fillW = size.width * clamped
                val r = size.height * 0.5f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(NavPlayOttColors.BrandBlue, accentColor),
                        endX = fillW,
                    ),
                    size = androidx.compose.ui.geometry.Size(fillW, size.height),
                    cornerRadius = CornerRadius(r, r),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.45f * style.reflectionIntensity),
                    start = Offset(r, size.height * 0.25f),
                    end = Offset((fillW - r).coerceAtLeast(r), size.height * 0.25f),
                    strokeWidth = (size.height * 0.22f).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
fun LiquidGlassAccordion(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) = OttSettingsExpandableSection(
    title = title,
    expanded = expanded,
    onToggle = onToggle,
    modifier = modifier,
    subtitle = subtitle,
    content = content,
)
