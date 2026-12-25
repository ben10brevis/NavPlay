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
    // Sleekly nestled inside the outer dock at rest; subtle swell during lift/travel like the reference fluid lens.
    return (frame.lensLift * 1.6f * clamped) + (abs(frame.travelSpeed) * 0.8f * clamped)
}

internal fun DrawScope.jellyPillRect(
    frame: JellyFrame,
    count: Int,
    verticalOutsetDp: Float = 1.5f,
    detachedGapPx: Float = 0f,
    detachedWidthPx: Float = 0f,
    isRtl: Boolean = false,
    topInsetPx: Float = 0f,
    sideInsetPx: Float = 0f,
): Rect {
    val safeCount = count.coerceAtLeast(1)
    val inset = 3.dp.toPx()
    val availHeight = (size.height - topInsetPx).coerceAtLeast(1f)
    val availWidth = (size.width - sideInsetPx * 2f).coerceAtLeast(1f)
    val itemHeight = (availHeight - 2f * inset).coerceAtLeast(1f)
    val halfHeight = (itemHeight * frame.pillScaleY * 0.5f + verticalOutsetDp.dp.toPx()).coerceAtLeast(1f)
    val centerY = topInsetPx + availHeight * 0.5f

    if (detachedWidthPx > 1f && safeCount >= 2) {
        val mainCount = safeCount - 1
        val mainW = (availWidth - detachedWidthPx - detachedGapPx).coerceAtLeast(1f)
        val mainTabW = ((mainW - 2f * inset) / mainCount).coerceAtLeast(1f)

        fun slotCenter(slot: Int): Float = if (!isRtl) {
            if (slot < mainCount) sideInsetPx + inset + (slot + 0.5f) * mainTabW
            else (size.width - sideInsetPx) - detachedWidthPx * 0.5f
        } else {
            if (slot == 0) sideInsetPx + detachedWidthPx * 0.5f
            else sideInsetPx + detachedWidthPx + detachedGapPx + inset + ((slot - 1) + 0.5f) * mainTabW
        }

        fun slotHalfWidth(slot: Int): Float = if (!isRtl) {
            if (slot < mainCount) mainTabW * 0.5f + 2.dp.toPx()
            else detachedWidthPx * 0.5f - 2.dp.toPx()
        } else {
            if (slot == 0) detachedWidthPx * 0.5f - 2.dp.toPx()
            else mainTabW * 0.5f + 2.dp.toPx()
        }

        val pos = frame.position.coerceIn(0f, (safeCount - 1).toFloat())
        val idx0 = pos.toInt().coerceIn(0, safeCount - 1)
        val idx1 = (idx0 + 1).coerceIn(0, safeCount - 1)
        val frac = (pos - idx0).coerceIn(0f, 1f)

        val centerX = slotCenter(idx0) + (slotCenter(idx1) - slotCenter(idx0)) * frac
        val baseHalfW = slotHalfWidth(idx0) + (slotHalfWidth(idx1) - slotHalfWidth(idx0)) * frac
        val halfWidth = (baseHalfW * frame.pillScaleX).coerceAtLeast(1f)

        return Rect(
            left = centerX - halfWidth,
            top = centerY - halfHeight,
            right = centerX + halfWidth,
            bottom = centerY + halfHeight,
        )
    }

    val tabWidth = ((availWidth - 2f * inset) / safeCount).coerceAtLeast(1f)
    val centerX = sideInsetPx + inset + (frame.position + 0.5f) * tabWidth
    val halfWidth = (tabWidth * frame.pillScaleX * 0.5f + 3.dp.toPx()).coerceAtLeast(1f)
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
    detachedGapPx: Float = 0f,
    detachedWidthPx: Float = 0f,
    isRtl: Boolean = false,
    topInsetPx: Float = 0f,
    sideInsetPx: Float = 0f,
): Path {
    val rect = jellyPillRect(frame, count, verticalOutsetDp, detachedGapPx, detachedWidthPx, isRtl, topInsetPx, sideInsetPx)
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
    detachedGapPx: Float = 0f,
    detachedWidthPx: Float = 0f,
    isRtl: Boolean = false,
    topInsetPx: Float = 0f,
    sideInsetPx: Float = 0f,
    content: () -> Unit,
) {
    val verticalOutset = jellyLensVerticalOutsetDp(frame, glassEnabled, lensIntensity)
    val lensRect = jellyPillRect(frame, count, verticalOutset, detachedGapPx, detachedWidthPx, isRtl, topInsetPx, sideInsetPx)
    val lensPath = jellyPillPath(frame, count, cornerRatio, verticalOutset, detachedGapPx, detachedWidthPx, isRtl, topInsetPx, sideInsetPx)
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
    val li = lensIntensity.coerceIn(0f, 1f)

    // 1. Subtle soft drop shadow beneath the optical glass lens
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.08f + 0.16f * lift),
        topLeft = Offset(lensRect.left, lensRect.top + (0.75f + 1.5f * lift).dp.toPx()),
        size = lensRect.size,
        cornerRadius = CornerRadius(r, r),
    )

    // 2. Clean frosted optical glass capsule with top specular dome & subtle meniscus
    clipPath(lensPath) {
        val bodyFillAlpha = (0.09f + 0.04f * lift) * (0.65f + 0.35f * li)
        drawRect(
            color = Color.White.copy(alpha = bodyFillAlpha.coerceIn(0.04f, 0.16f)),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Convex top-center specular sheen
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = (0.14f + 0.14f * lift) * li),
                0.55f to Color.White.copy(alpha = (0.04f + 0.04f * lift) * li),
                1f to Color.Transparent,
                center = Offset(lensRect.center.x, lensRect.top + lensRect.height * 0.22f),
                radius = (max(lensRect.width, lensRect.height) * 0.60f).coerceAtLeast(1f),
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Edge-hugging Fresnel rim inside the lens
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.Transparent,
                0.68f to Color.Transparent,
                0.90f to Color.White.copy(alpha = (0.05f + 0.08f * lift) * li),
                1f to Color.White.copy(alpha = (0.10f + 0.14f * lift) * li),
                center = lensRect.center,
                radius = (max(lensRect.width, lensRect.height) * 0.54f).coerceAtLeast(1f),
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Clean white top & bottom optical meniscus bevels (no rainbow tint)
        val bevelH = (lensRect.height * (0.14f + 0.06f * lift)).coerceAtLeast(3.dp.toPx())
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = (0.18f + 0.22f * lift) * li),
                0.45f to Color.White.copy(alpha = (0.05f + 0.07f * lift) * li),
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
                0.55f to Color.White.copy(alpha = (0.03f + 0.05f * lift) * li),
                1f to Color.White.copy(alpha = (0.10f + 0.14f * lift) * li),
                startY = lensRect.bottom - bevelH,
                endY = lensRect.bottom,
            ),
            topLeft = Offset(lensRect.left, lensRect.bottom - bevelH),
            size = Size(lensRect.width, bevelH),
        )

        content()
    }

    // 3. Crisp, clean white/silver directional specular glass rim
    val motionGlow = (frame.lensLift * 0.65f + abs(frame.travelSpeed) * 0.55f).coerceIn(0f, 1f)
    val rimAlpha = (((0.45f * edgeGlow + 0.22f * lensGlow + 0.22f * motionGlow) * (0.5f + 0.5f * lensIntensity)) * (0.58f + 0.42f * lift)).coerceIn(0f, 0.85f)
    if (rimAlpha > 0.02f) {
        val strokePx = (0.85f + 0.35f * refraction + 0.25f * motionGlow).dp.toPx()
        val halfStroke = strokePx * 0.5f
        val highlightOffset = lensRect.width * 0.18f * frame.travelSpeed
        val rimBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (rimAlpha * 0.88f).coerceAtMost(0.78f)),
                Color.White.copy(alpha = (rimAlpha * 0.34f).coerceAtMost(0.38f)),
                Color.White.copy(alpha = (rimAlpha * 0.14f).coerceAtMost(0.22f)),
                Color.White.copy(alpha = (rimAlpha * 0.42f).coerceAtMost(0.45f)),
                Color.White.copy(alpha = (rimAlpha * 0.72f).coerceAtMost(0.68f)),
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
