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
import kotlin.math.max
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

    // 1. Soft water-drop contact shadow beneath the lifted droplet
    drawRoundRect(
        color = Color.Black.copy(alpha = (0.34f + 0.16f * frame.lensLift).coerceIn(0f, 0.52f)),
        topLeft = Offset(lensRect.left, lensRect.top + 2.5.dp.toPx()),
        size = lensRect.size,
        cornerRadius = CornerRadius(r, r),
    )

    // 2. Crystal-clear optical water droplet (transparent center + meniscus + bottom caustic)
    clipPath(lensPath) {
        val li = lensIntensity.coerceIn(0f, 1f)
        // Ultra-clear center so underlying artwork stays razor-sharp like real water
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.03f * li),
                    Color.Black.copy(alpha = if (isLightMode) 0.08f * li else 0.24f * li),
                    Color.White.copy(alpha = 0.16f * li),
                ),
                center = lensRect.center,
                radius = (max(lensRect.width, lensRect.height) * 0.58f).coerceAtLeast(1f),
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Sharp top-left curved water specular highlight (wet meniscus crescent)
        val lightShiftX = lensRect.width * 0.16f * frame.travelSpeed
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = (0.62f * li * glassStrength.coerceAtLeast(0.5f)).coerceIn(0f, 0.72f)),
                0.22f to Color.White.copy(alpha = 0.12f * li),
                0.45f to Color.Transparent,
                startY = lensRect.top,
                endY = lensRect.bottom,
            ),
            topLeft = Offset(lensRect.left + 2.dp.toPx() + lightShiftX * 0.3f, lensRect.top + 1.5.dp.toPx()),
            size = Size((lensRect.width - 4.dp.toPx()).coerceAtLeast(1f), (lensRect.height - 3.dp.toPx()).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((r - 1.5.dp.toPx()).coerceAtLeast(1f), (r - 1.5.dp.toPx()).coerceAtLeast(1f)),
        )

        // Focused bottom caustic bounce (light refracting through the convex water drop)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.28f * li).coerceIn(0f, 0.34f)),
                    Color(0xFFA5F3FC).copy(alpha = (0.10f * li).coerceIn(0f, 0.14f)),
                    Color.Transparent,
                ),
                center = Offset(lensRect.center.x + lightShiftX * 0.5f, lensRect.bottom - 3.dp.toPx()),
                radius = (lensRect.width * 0.52f).coerceAtLeast(1f),
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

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
