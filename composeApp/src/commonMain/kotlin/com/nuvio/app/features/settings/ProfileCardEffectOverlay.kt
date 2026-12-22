package com.nuvio.app.features.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders animated superhero/FX backdrops on the Profile & Mail Address card.
 * Respects [animationsEnabled] by falling back to a subtle static aura when reduced motion is active.
 */
@Composable
internal fun ProfileCardEffectBackdrop(
    effect: NavPlayProfileCardEffect,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (effect == NavPlayProfileCardEffect.NONE) return

    val phase = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "profile_card_fx")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "fx_phase",
        )
        value
    } else {
        0.25f
    }

    Canvas(modifier = modifier) {
        when (effect) {
            NavPlayProfileCardEffect.NONE -> Unit
            NavPlayProfileCardEffect.VENOM -> drawVenomEffect(phase)
            NavPlayProfileCardEffect.SPIDERMAN -> drawSpiderManEffect(phase)
            NavPlayProfileCardEffect.IRONMAN -> drawIronManEffect(phase)
            NavPlayProfileCardEffect.THOR -> drawThorThunderEffect(phase)
            NavPlayProfileCardEffect.DOCTOR_STRANGE -> drawDoctorStrangeEffect(phase)
            NavPlayProfileCardEffect.HULK -> drawHulkGammaEffect(phase)
        }
    }
}

private fun DrawScope.drawVenomEffect(phase: Float) {
    val angle = phase * 2f * PI.toFloat()
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF0A0510),
                Color(0xFF240B36).copy(alpha = 0.72f),
                Color(0xFF050508),
            ),
            start = Offset(size.width * (0.2f + 0.25f * cos(angle)), 0f),
            end = Offset(size.width * (0.8f + 0.2f * sin(angle)), size.height),
        ),
    )
    // Symbiote tendrils
    for (i in 0..4) {
        val baseY = size.height * (0.15f + i * 0.18f)
        val path = Path().apply {
            moveTo(0f, baseY)
            for (step in 1..6) {
                val x = size.width * (step / 6f)
                val wave = sin(angle + i * 1.1f + step * 0.9f) * (size.height * 0.09f)
                lineTo(x, baseY + wave)
            }
        }
        drawPath(
            path = path,
            color = if (i % 2 == 0) Color(0xFFA855F7).copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.65f),
            style = Stroke(width = if (i % 2 == 0) 3.5f else 6f, cap = StrokeCap.Round),
        )
    }
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFF9333EA).copy(alpha = 0.55f), Color(0xFFE5E7EB).copy(alpha = 0.35f), Color(0xFF7E22CE).copy(alpha = 0.55f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.2f),
    )
}

private fun DrawScope.drawSpiderManEffect(phase: Float) {
    val angle = phase * 2f * PI.toFloat()
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFDC2626).copy(alpha = 0.28f),
                Color(0xFF1D4ED8).copy(alpha = 0.26f),
                Color(0xFF090D16),
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height),
        ),
    )
    // Subtle web strands radiating from top-right
    val origin = Offset(size.width * 0.88f, size.height * 0.18f)
    val webAlpha = 0.16f + 0.08f * sin(angle)
    for (i in 0..5) {
        val theta = (PI * 0.65 + i * 0.22).toFloat()
        drawLine(
            color = Color.White.copy(alpha = webAlpha),
            start = origin,
            end = Offset(origin.x + cos(theta) * size.width * 0.9f, origin.y + sin(theta) * size.height * 1.4f),
            strokeWidth = 1.4f,
        )
    }
    for (r in 1..3) {
        drawCircle(
            color = Color.White.copy(alpha = webAlpha * 0.85f),
            radius = r * size.height * 0.38f,
            center = origin,
            style = Stroke(width = 1.2f),
        )
    }
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFEF4444).copy(alpha = 0.7f), Color(0xFF3B82F6).copy(alpha = 0.7f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.2f),
    )
}

private fun DrawScope.drawIronManEffect(phase: Float) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF7F1D1D).copy(alpha = 0.38f),
                Color(0xFF0F172A),
                Color(0xFF0EA5E9).copy(alpha = 0.18f),
            ),
        ),
    )
    // Arc reactor pulse on right
    val pulse = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
    val center = Offset(size.width * 0.82f, size.height * 0.5f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF67E8F9).copy(alpha = 0.38f + 0.2f * pulse),
                Color(0xFF0284C7).copy(alpha = 0.12f),
                Color.Transparent,
            ),
            center = center,
            radius = size.height * (0.65f + 0.15f * pulse),
        ),
        center = center,
        radius = size.height * 0.85f,
    )
    // Sweeping HUD beam
    val sweepX = size.width * ((phase * 1.4f) % 1.4f - 0.2f)
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color(0xFF38BDF8).copy(alpha = 0.22f), Color.Transparent),
            startX = sweepX - 70f,
            endX = sweepX + 70f,
        ),
        size = Size(size.width, size.height),
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFF59E0B).copy(alpha = 0.72f), Color(0xFF38BDF8).copy(alpha = 0.72f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}

private fun DrawScope.drawThorThunderEffect(phase: Float) {
    val flash = ((sin(phase * 6f * PI.toFloat()) + 1f) * 0.5f)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF071326),
                Color(0xFF1E3A8A).copy(alpha = 0.35f + 0.2f * flash),
                Color(0xFF020617),
            ),
        ),
    )
    // Two crackling lightning bolts
    val bolts = listOf(0.18f, 0.62f)
    bolts.forEachIndexed { idx, startFrac ->
        val shift = sin(phase * 2f * PI.toFloat() * 3f + idx * 2f) * 14f
        val path = Path().apply {
            var x = size.width * startFrac
            var y = 0f
            moveTo(x, y)
            val segments = 5
            for (s in 1..segments) {
                y = size.height * (s.toFloat() / segments)
                x += (if ((s + idx) % 2 == 0) 18f else -16f) + shift * 0.4f
                lineTo(x, y)
            }
        }
        drawPath(
            path = path,
            color = Color(0xFF38BDF8).copy(alpha = 0.35f + 0.35f * flash),
            style = Stroke(width = 5.5f, cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = Color(0xFFE0F2FE).copy(alpha = 0.65f + 0.3f * flash),
            style = Stroke(width = 1.8f, cap = StrokeCap.Round),
        )
    }
    drawRoundRect(
        color = Color(0xFF60A5FA).copy(alpha = 0.55f + 0.3f * flash),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.2f),
    )
}

private fun DrawScope.drawDoctorStrangeEffect(phase: Float) {
    val angle = phase * 2f * PI.toFloat()
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF59E0B).copy(alpha = 0.22f),
                Color(0xFF451A03).copy(alpha = 0.28f),
                Color(0xFF09090B),
            ),
            center = Offset(size.width * 0.78f, size.height * 0.5f),
            radius = size.width * 0.7f,
        ),
    )
    val center = Offset(size.width * 0.78f, size.height * 0.5f)
    val r1 = size.height * 0.46f
    drawCircle(
        color = Color(0xFFFBBF24).copy(alpha = 0.42f),
        radius = r1,
        center = center,
        style = Stroke(width = 2f),
    )
    for (i in 0..7) {
        val a = angle + i * (PI.toFloat() / 4f)
        val p1 = Offset(center.x + cos(a) * r1 * 0.65f, center.y + sin(a) * r1 * 0.65f)
        val p2 = Offset(center.x + cos(a) * r1 * 1.05f, center.y + sin(a) * r1 * 1.05f)
        drawLine(
            color = Color(0xFFFDE68A).copy(alpha = 0.35f),
            start = p1,
            end = p2,
            strokeWidth = 1.6f,
        )
    }
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFF59E0B).copy(alpha = 0.65f), Color(0xFFFB923C).copy(alpha = 0.65f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.2f),
    )
}

private fun DrawScope.drawHulkGammaEffect(phase: Float) {
    val pulse = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF052E16).copy(alpha = 0.65f),
                Color(0xFF10B981).copy(alpha = 0.14f + 0.14f * pulse),
                Color(0xFF090D10),
            ),
        ),
    )
    drawRoundRect(
        color = Color(0xFF22C55E).copy(alpha = 0.45f + 0.35f * pulse),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}
