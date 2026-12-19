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

    val lift = frame.lensLift.coerceIn(0f, 1f)
    val restAlpha = (1f - lift * 1.4f).coerceIn(0f, 1f)

    // 1. Resting state (frame_01.png): dark inset capsule behind the iOS-blue active tab
    if (restAlpha > 0.01f) {
        clipPath(lensPath) {
            drawRect(
                color = (if (isLightMode) Color.Black.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.44f))
                    .copy(alpha = (if (isLightMode) 0.08f else 0.44f) * restAlpha),
                topLeft = lensRect.topLeft,
                size = lensRect.size,
            )
            content()
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.08f * restAlpha),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = 0.8.dp.toPx()),
        )
    }

    // 2. Active touch / drag state (frame_03.png & frame_05.png): clear chromatic water-drop lens
    if (lift > 0.01f) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.42f * lift),
            topLeft = Offset(lensRect.left, lensRect.top + 3.dp.toPx()),
            size = lensRect.size,
            cornerRadius = CornerRadius(r, r),
        )

        clipPath(lensPath) {
            // Crystal-clear center so underlying icons & artwork stay sharp
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.04f * lift),
                        Color.Black.copy(alpha = 0.22f * lift),
                    ),
                    center = lensRect.center,
                    radius = (max(lensRect.width, lensRect.height) * 0.56f).coerceAtLeast(1f),
                ),
                topLeft = lensRect.topLeft,
                size = lensRect.size,
            )

            // Top & bottom chromatic prism bevel (matching frame_03 / frame_05)
            val bevelH = (lensRect.height * 0.24f).coerceAtLeast(6.dp.toPx())
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.55f * lift),
                    0.35f to Color(0xFF38BDF8).copy(alpha = 0.34f * lift),
                    0.70f to Color(0xFFFF6B9E).copy(alpha = 0.16f * lift),
                    1f to Color.Transparent,
                    startY = lensRect.top,
                    endY = lensRect.top + bevelH,
                ),
                topLeft = lensRect.topLeft,
                size = Size(lensRect.width, bevelH),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.40f to Color(0xFF2F9BFF).copy(alpha = 0.22f * lift),
                    0.75f to Color(0xFF6EFFBE).copy(alpha = 0.24f * lift),
                    1f to Color.White.copy(alpha = 0.42f * lift),
                    startY = lensRect.bottom - bevelH,
                    endY = lensRect.bottom,
                ),
                topLeft = Offset(lensRect.left, lensRect.bottom - bevelH),
                size = Size(lensRect.width, bevelH),
            )

            content()
        }
    }

    // 3. Directional iOS 27 optical specular glass rim + chromatic edge dispersion around moving lens
    val motionGlow = (frame.lensLift * 0.65f + abs(frame.travelSpeed) * 0.55f).coerceIn(0f, 1f)
    val rimAlpha = (((0.50f * edgeGlow + 0.32f * lensGlow + 0.16f * motionGlow) * (0.4f + 0.6f * lensIntensity)) * lift).coerceIn(0f, 0.94f)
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
