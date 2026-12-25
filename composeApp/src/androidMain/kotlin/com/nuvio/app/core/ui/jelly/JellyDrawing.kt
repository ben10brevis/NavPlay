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
    // Flush inside dock at rest; swells above/below the dock like a water droplet while lifting or traveling.
    return (0.6f * clamped) + (frame.lensLift * 8.5f * clamped) + (abs(frame.travelSpeed) * 3.2f * clamped)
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
    val inset = 4.dp.toPx()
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
    val halfWidth = (tabWidth * frame.pillScaleX * 0.5f + 2.dp.toPx()).coerceAtLeast(1f)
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
    val motionDispersion = (0.10f + 0.90f * lift).coerceIn(0f, 1f)

    // 1. Soft drop shadow beneath the 3D water droplet (subtle at rest, deep on lift)
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.10f + 0.42f * lift),
        topLeft = Offset(lensRect.left, lensRect.top + (1f + 2.5f * lift).dp.toPx()),
        size = lensRect.size,
        cornerRadius = CornerRadius(r, r),
    )

    // 2. Resting frosted water capsule -> crystal-clear magnifying iOS 27 water droplet on lift/travel
    clipPath(lensPath) {
        val restingFillAlpha = (0.09f * (1f - lift * 0.72f)).coerceAtLeast(0.02f)
        drawRect(
            color = Color.White.copy(alpha = restingFillAlpha),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Convex water-droplet top dome highlight (radial specular sheen matching iOS 27 water lens)
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = (0.12f + 0.24f * lift) * li),
                0.55f to Color.White.copy(alpha = (0.04f + 0.06f * lift) * li),
                1f to Color.Transparent,
                center = Offset(lensRect.center.x, lensRect.top + lensRect.height * 0.20f),
                radius = (max(lensRect.width, lensRect.height) * 0.62f).coerceAtLeast(1f),
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Edge-hugging Fresnel rim inside the droplet
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.Transparent,
                0.66f to Color.Transparent,
                0.88f to Color.White.copy(alpha = (0.05f + 0.12f * lift) * li),
                1f to Color.White.copy(alpha = (0.12f + 0.26f * lift) * li),
                center = lensRect.center,
                radius = (max(lensRect.width, lensRect.height) * 0.54f).coerceAtLeast(1f),
            ),
            topLeft = lensRect.topLeft,
            size = lensRect.size,
        )

        // Top & bottom optical water meniscus + prismatic chromatic dispersion (cyan/magenta/mint)
        val bevelH = (lensRect.height * (0.16f + 0.08f * lift)).coerceAtLeast(4.dp.toPx())
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = (0.22f + 0.56f * lift) * li),
                0.28f to Color(0xFF46A0FF).copy(alpha = (0.06f + 0.44f * lift) * li),
                0.62f to Color(0xFFFF5082).copy(alpha = (0.03f + 0.28f * lift) * li),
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
                0.35f to Color(0xFF2F9BFF).copy(alpha = (0.03f + 0.28f * lift) * li),
                0.70f to Color(0xFF6EFFBE).copy(alpha = (0.05f + 0.36f * lift) * li),
                1f to Color.White.copy(alpha = (0.14f + 0.44f * lift) * li),
                startY = lensRect.bottom - bevelH,
                endY = lensRect.bottom,
            ),
            topLeft = Offset(lensRect.left, lensRect.bottom - bevelH),
            size = Size(lensRect.width, bevelH),
        )

        content()
    }

    // 3. Directional iOS 27 optical specular glass rim + chromatic edge dispersion
    val motionGlow = (frame.lensLift * 0.72f + abs(frame.travelSpeed) * 0.65f).coerceIn(0f, 1f)
    val rimAlpha = (((0.50f * edgeGlow + 0.32f * lensGlow + 0.22f * motionGlow) * (0.4f + 0.6f * lensIntensity)) * (0.28f + 0.72f * lift)).coerceIn(0f, 0.98f)
    if (rimAlpha > 0.02f) {
        val strokePx = (0.9f + 0.65f * refraction + 0.55f * motionGlow).dp.toPx()
        val halfStroke = strokePx * 0.5f
        val highlightOffset = lensRect.width * 0.22f * frame.travelSpeed
        val cyanFringe = Color(0xFF38E4FF).copy(alpha = (rimAlpha * (0.18f + 0.68f * motionDispersion) * refraction).coerceIn(0f, 0.78f))
        val warmFringe = Color(0xFFFFB86B).copy(alpha = (rimAlpha * (0.14f + 0.52f * motionDispersion) * refraction).coerceIn(0f, 0.62f))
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
