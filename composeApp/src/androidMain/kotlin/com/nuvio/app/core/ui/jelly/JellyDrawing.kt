package com.nuvio.app.core.ui.jelly

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

internal fun DrawScope.drawJellyGlow(
    frame: JellyFrame,
    color: Color,
    intensity: Float = 1f,
) {
    val activeGlow = (frame.glowOpacity * 0.55f + 0.45f) * intensity.coerceIn(0f, 1.5f)
    if (activeGlow <= 0.005f || color.alpha <= 0.005f) return
    val alpha = (0.16f * activeGlow * color.alpha).coerceIn(0f, 0.35f)
    drawRect(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = alpha),
            0.48f to color.copy(alpha = alpha * 0.42f),
            1f to color.copy(alpha = 0f),
            center = Offset(frame.originX.dp.toPx(), frame.glowY.dp.toPx()),
            radius = 260.dp.toPx(),
        ),
        topLeft = Offset(-48.dp.toPx(), -16.dp.toPx()),
        size = Size(size.width + 96.dp.toPx(), size.height + 32.dp.toPx()),
    )
}

internal fun jellyLensVerticalOutsetDp(
    frame: JellyFrame,
    glassEnabled: Boolean,
    lensIntensity: Float,
): Float {
    if (!glassEnabled) return 0f
    val clamped = lensIntensity.coerceIn(0f, 1f)
    return (1.6f * clamped) + (frame.lensLift * 3.4f * clamped) + (abs(frame.travelSpeed) * 1.6f)
}

internal fun DrawScope.jellyPillRect(
    frame: JellyFrame,
    count: Int,
    verticalOutsetDp: Float = 1.5f,
): Rect {
    val safeCount = count.coerceAtLeast(1)
    val inset = 4.dp.toPx()
    val tabWidth = ((size.width - 2f * inset) / safeCount).coerceAtLeast(1f)
    val itemHeight = (size.height - 2f * inset).coerceAtLeast(1f)
    val centerX = inset + (frame.position + 0.5f) * tabWidth
    val halfWidth = (tabWidth * frame.pillScaleX * 0.5f + 2.dp.toPx()).coerceAtLeast(1f)
    val halfHeight = (itemHeight * frame.pillScaleY * 0.5f + verticalOutsetDp.dp.toPx()).coerceAtLeast(1f)
    val centerY = size.height * 0.5f
    return Rect(
        left = centerX - halfWidth,
        top = centerY - halfHeight,
        right = centerX + halfWidth,
        bottom = centerY + halfHeight,
    )
}

internal fun DrawScope.jellyPillPath(
    frame: JellyFrame,
    count: Int,
    cornerRatio: Float = 1f,
    verticalOutsetDp: Float = 1.5f,
): Path {
    val rect = jellyPillRect(frame, count, verticalOutsetDp)
    val maxR = min(rect.width, rect.height) * 0.5f
    val minR = min(10.dp.toPx(), maxR)
    val r = minR + (maxR - minR) * cornerRatio.coerceIn(0f, 1f)
    return Path().apply {
        addRoundRect(
            RoundRect(
                left = rect.left,
                top = rect.top,
                right = rect.right,
                bottom = rect.bottom,
                cornerRadius = CornerRadius(r, r),
            ),
        )
    }
}

internal fun DrawScope.drawJellyPill(
    frame: JellyFrame,
    count: Int,
    surfaceColor: Color,
    glowColor: Color,
    glassEnabled: Boolean = true,
    isLightMode: Boolean = false,
    lensIntensity: Float = 0.75f,
    lensGlow: Float = 0.55f,
    edgeGlow: Float = 0.65f,
    refraction: Float = 0.60f,
    glassStrength: Float = 0.70f,
    cornerRatio: Float = 1f,
    content: () -> Unit,
) {
    val verticalOutset = jellyLensVerticalOutsetDp(frame, glassEnabled, lensIntensity)
    val lensRect = jellyPillRect(frame, count, verticalOutset)
    val lensPath = jellyPillPath(frame, count, cornerRatio, verticalOutset)
    val maxR = min(lensRect.width, lensRect.height) * 0.5f
    val minR = min(10.dp.toPx(), maxR)
    val r = minR + (maxR - minR) * cornerRatio.coerceIn(0f, 1f)

    if (!glassEnabled) {
        clipPath(lensPath) {
            drawRect(
                color = surfaceColor,
                topLeft = Offset(-48.dp.toPx(), -16.dp.toPx()),
                size = Size(size.width + 96.dp.toPx(), size.height + 32.dp.toPx()),
            )
            content()
        }
        return
    }

    // 1. Soft optical aura around the illuminated active lens
    if (lensGlow > 0.01f && glowColor.alpha > 0.01f) {
        val auraAlpha = (0.24f * lensGlow * (0.6f + 0.4f * lensIntensity)).coerceIn(0f, 0.38f)
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = auraAlpha),
                    glowColor.copy(alpha = auraAlpha * 0.35f),
                    Color.Transparent,
                ),
                center = lensRect.center,
                radius = (lensRect.width * 0.85f).coerceAtLeast(1f),
            ),
            topLeft = Offset(lensRect.left - 18.dp.toPx(), lensRect.top - 12.dp.toPx()),
            size = Size(lensRect.width + 36.dp.toPx(), lensRect.height + 24.dp.toPx()),
            cornerRadius = CornerRadius(r + 12.dp.toPx(), r + 12.dp.toPx()),
        )
    }

    // 2. Luminous iOS 27 electric-blue active glass capsule + active icon & label content
    clipPath(lensPath) {
        val accentBase = if (glowColor.alpha > 0.01f) glowColor else Color(0xFF2F80FF)
        val li = lensIntensity.coerceIn(0f, 1f)
        val topFill = if (isLightMode) {
            accentBase.copy(alpha = (0.92f * li).coerceIn(0.04f, 0.96f))
        } else {
            accentBase.copy(alpha = (0.88f * li).coerceIn(0.04f, 0.94f))
        }
        val midFill = if (isLightMode) {
            accentBase.copy(alpha = (0.80f * li).coerceIn(0.03f, 0.88f))
        } else {
            Color(
                red = (accentBase.red * 0.72f).coerceIn(0f, 1f),
                green = (accentBase.green * 0.74f).coerceIn(0f, 1f),
                blue = (accentBase.blue * 0.94f).coerceIn(0f, 1f),
                alpha = (0.76f * li).coerceIn(0.03f, 0.86f),
            )
        }
        val bottomFill = if (isLightMode) {
            Color(0xFF1D4ED8).copy(alpha = (0.86f * li).coerceIn(0.04f, 0.92f))
        } else {
            Color(
                red = (accentBase.red * 0.56f).coerceIn(0f, 1f),
                green = (accentBase.green * 0.62f).coerceIn(0f, 1f),
                blue = (accentBase.blue * 0.96f).coerceIn(0f, 1f),
                alpha = (0.82f * li).coerceIn(0.04f, 0.90f),
            )
        }

        drawRect(
            brush = Brush.verticalGradient(
                0f to topFill,
                0.50f to midFill,
                1f to bottomFill,
                startY = lensRect.top,
                endY = lensRect.bottom,
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Inner radial luminescence behind active item (shifts subtly with travelSpeed)
        val lightShiftX = lensRect.width * 0.16f * frame.travelSpeed
        val innerCenter = Offset(
            x = lensRect.center.x + lightShiftX,
            y = lensRect.center.y - lensRect.height * 0.18f,
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.34f * lensIntensity * (0.5f + 0.5f * glassStrength)).coerceIn(0f, 0.44f)),
                    Color(0xFF7DD3FC).copy(alpha = (0.20f * lensGlow).coerceIn(0f, 0.30f)),
                    Color.Transparent,
                ),
                center = innerCenter,
                radius = (lensRect.width * 0.72f).coerceAtLeast(1f),
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Crisp optical top-arc specular reflection inside the pill
        if (glassStrength > 0.05f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.36f * lensIntensity * glassStrength).coerceIn(0f, 0.42f)),
                        Color.Transparent,
                    ),
                    startY = lensRect.top,
                    endY = lensRect.top + lensRect.height * 0.38f,
                ),
                topLeft = lensRect.topLeft,
                size = lensRect.size,
            )
        }

        content()
    }

    // 3. Directional iOS 27 optical specular glass rim + chromatic edge dispersion around moving lens
    val motionGlow = (frame.lensLift * 0.65f + abs(frame.travelSpeed) * 0.55f).coerceIn(0f, 1f)
    val rimAlpha = ((0.50f * edgeGlow + 0.32f * lensGlow + 0.16f * motionGlow) * (0.4f + 0.6f * lensIntensity)).coerceIn(0f, 0.94f)
    if (rimAlpha > 0.02f) {
        val strokePx = (1.0f + 0.5f * refraction + 0.35f * motionGlow).dp.toPx()
        val halfStroke = strokePx * 0.5f
        val highlightOffset = lensRect.width * 0.18f * frame.travelSpeed
        val cyanFringe = Color(0xFF4BE2FF).copy(alpha = (rimAlpha * (0.28f + 0.38f * motionGlow) * refraction).coerceIn(0f, 0.56f))
        val warmFringe = Color(0xFFFFB86B).copy(alpha = (rimAlpha * (0.18f + 0.28f * motionGlow) * refraction).coerceIn(0f, 0.42f))
        val rimBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (rimAlpha * 0.98f).coerceAtMost(0.96f)),
                cyanFringe,
                Color.White.copy(alpha = (rimAlpha * 0.16f).coerceAtMost(0.32f)),
                glowColor.copy(alpha = (rimAlpha * 0.36f * lensGlow).coerceAtMost(0.48f)),
                warmFringe,
                Color.White.copy(alpha = (rimAlpha * 0.72f).coerceAtMost(0.84f)),
            ),
            start = Offset(lensRect.left + highlightOffset, lensRect.top),
            end = Offset(lensRect.right + highlightOffset, lensRect.bottom),
        )
        drawRoundRect(
            brush = rimBrush,
            topLeft = Offset(lensRect.left + halfStroke, lensRect.top + halfStroke),
            size = Size(
                width = (lensRect.width - strokePx).coerceAtLeast(1f),
                height = (lensRect.height - strokePx).coerceAtLeast(1f),
            ),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = strokePx),
        )
    }
}
