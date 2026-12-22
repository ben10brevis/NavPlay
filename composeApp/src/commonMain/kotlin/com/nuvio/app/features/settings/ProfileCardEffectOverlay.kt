package com.nuvio.app.features.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect
import nuvio.composeapp.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Renders realistic, multi-layered superhero VFX backdrops on the Profile & Mail Address card.
 * Respects [animationsEnabled] by freezing at a subtle static frame when reduced motion is active.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun ProfileCardEffectBackdrop(
    effect: NavPlayProfileCardEffect,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (effect == NavPlayProfileCardEffect.NONE) return

    if (effect == NavPlayProfileCardEffect.THOR || effect == NavPlayProfileCardEffect.SPIDERMAN) {
        val resourcePath = if (effect == NavPlayProfileCardEffect.THOR) {
            "files/thor_thunder_fx.webp"
        } else {
            "files/spiderman_fx.webp"
        }
        val borderColor = if (effect == NavPlayProfileCardEffect.THOR) {
            Color(0xFF60A5FA).copy(alpha = 0.65f)
        } else {
            Color(0xFFEF4444).copy(alpha = 0.72f)
        }
        Box(modifier = modifier) {
            if (animationsEnabled) {
                AsyncImage(
                    model = Res.getUri(resourcePath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Readability scrim so the profile name & email always stay crisp on top
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.36f),
                                Color.Black.copy(alpha = 0.56f),
                            ),
                        ),
                    ),
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 2.4f),
                )
            }
        }
        return
    }

    val phase = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "profile_card_fx")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "fx_phase",
        )
        value
    } else {
        0.28f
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
    val t = phase * 2f * PI.toFloat()
    // Deep symbiote obsidian base + shifting bio-violet underglow
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF2E1065).copy(alpha = 0.55f),
                Color(0xFF09050F).copy(alpha = 0.94f),
                Color(0xFF020204),
            ),
            center = Offset(size.width * (0.35f + 0.15f * cos(t)), size.height * 0.6f),
            radius = size.width * 0.95f,
        ),
    )

    // Organic symbiote tendrils creeping from left & bottom with glossy specular rim
    for (i in 0..5) {
        val y0 = size.height * (0.12f + i * 0.16f)
        val creep = 0.72f + 0.22f * sin(t + i * 0.85f)
        val endX = size.width * creep
        val c1x = endX * 0.35f
        val c1y = y0 + sin(t * 1.3f + i) * size.height * 0.22f
        val c2x = endX * 0.72f
        val c2y = y0 - cos(t * 1.1f + i * 1.4f) * size.height * 0.20f
        val endY = y0 + sin(t + i * 1.7f) * size.height * 0.12f

        val tendril = Path().apply {
            moveTo(-8f, y0)
            cubicTo(c1x, c1y, c2x, c2y, endX, endY)
        }
        // Dark symbiote mass
        drawPath(
            path = tendril,
            color = Color.Black.copy(alpha = 0.88f),
            style = Stroke(width = 14f - i * 1.2f, cap = StrokeCap.Round),
        )
        // Wet violet/silver specular sheen along the tendril
        drawPath(
            path = tendril,
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFFA855F7).copy(alpha = 0.45f),
                    Color(0xFFF3E8FF).copy(alpha = 0.30f),
                    Color.Transparent,
                ),
            ),
            style = Stroke(width = 2.6f, cap = StrokeCap.Round),
        )
    }

    // Floating symbiote droplets
    for (d in 0..7) {
        val dx = ((d * 0.13f + phase * (0.35f + d * 0.04f)) % 1.0f) * size.width
        val dy = size.height * (0.18f + ((d * 0.29f) % 0.7f)) + sin(t + d) * 6f
        drawCircle(
            color = Color(0xFFC084FC).copy(alpha = 0.28f + 0.18f * sin(t + d)),
            radius = 2.5f + (d % 3) * 1.4f,
            center = Offset(dx, dy),
        )
    }

    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFF9333EA).copy(alpha = 0.65f), Color(0xFFE2E8F0).copy(alpha = 0.35f), Color(0xFF581C87).copy(alpha = 0.7f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}

private fun DrawScope.drawSpiderManEffect(phase: Float) {
    val t = phase * 2f * PI.toFloat()
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF991B1B).copy(alpha = 0.48f),
                Color(0xFF0F172A).copy(alpha = 0.92f),
                Color(0xFF1E3A8A).copy(alpha = 0.52f),
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height),
        ),
    )

    // Catenary spider-web anchored from top-right
    val origin = Offset(size.width * 0.90f, size.height * 0.10f)
    val spokeCount = 7
    val spokeAngles = (0 until spokeCount).map { (PI * 0.58 + it * 0.15).toFloat() }
    val maxR = size.width * 0.95f

    spokeAngles.forEach { theta ->
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = origin,
            end = Offset(origin.x + cos(theta) * maxR, origin.y + sin(theta) * maxR),
            strokeWidth = 1.5f,
        )
    }

    // Curved catenary web rings with silk shimmer
    val shimmerRadius = ((phase * 1.3f) % 1.0f) * maxR
    for (ring in 1..5) {
        val r = ring * (size.height * 0.34f)
        val distToShimmer = abs(r - shimmerRadius)
        val ringAlpha = (0.16f + (1f - (distToShimmer / 80f).coerceIn(0f, 1f)) * 0.32f)
        val ringPath = Path()
        for (i in 0 until spokeCount - 1) {
            val a1 = spokeAngles[i]
            val a2 = spokeAngles[i + 1]
            val p1 = Offset(origin.x + cos(a1) * r, origin.y + sin(a1) * r)
            val p2 = Offset(origin.x + cos(a2) * r, origin.y + sin(a2) * r)
            val midA = (a1 + a2) * 0.5f
            val sagR = r * 0.88f
            val ctrl = Offset(origin.x + cos(midA) * sagR, origin.y + sin(midA) * sagR)
            if (i == 0) ringPath.moveTo(p1.x, p1.y)
            ringPath.quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
        }
        drawPath(
            path = ringPath,
            color = Color.White.copy(alpha = ringAlpha),
            style = Stroke(width = 1.4f, cap = StrokeCap.Round),
        )
    }

    // Subtle Spider-Sense crimson-cyan pulse
    val sensePulse = 0.5f + 0.5f * sin(t * 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFEF4444).copy(alpha = 0.22f * sensePulse), Color.Transparent),
            center = origin,
            radius = size.height * 0.9f,
        ),
        center = origin,
        radius = size.height * 0.9f,
    )

    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFEF4444).copy(alpha = 0.78f), Color(0xFF38BDF8).copy(alpha = 0.75f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}

private fun DrawScope.drawIronManEffect(phase: Float) {
    val t = phase * 2f * PI.toFloat()
    // Brushed Mark LXXXV hot-rod red + titanium gold backdrop
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF7F1D1D).copy(alpha = 0.56f),
                Color(0xFF0F172A).copy(alpha = 0.94f),
                Color(0xFF0C4A6E).copy(alpha = 0.45f),
            ),
        ),
    )

    // Nanotech hex-like diagonal scanlines
    val sweepX = size.width * ((phase * 1.5f) % 1.5f - 0.25f)
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color(0xFF38BDF8).copy(alpha = 0.16f), Color.Transparent),
            startX = sweepX - 80f,
            endX = sweepX + 80f,
        ),
        size = Size(size.width, size.height),
    )

    // Segmented Arc Reactor core on the right
    val center = Offset(size.width * 0.82f, size.height * 0.5f)
    val coreR = size.height * 0.38f
    val pulse = 0.65f + 0.35f * sin(t * 2f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE0F2FE).copy(alpha = 0.55f * pulse),
                Color(0xFF38BDF8).copy(alpha = 0.28f),
                Color.Transparent,
            ),
            center = center,
            radius = coreR * 2.2f,
        ),
        center = center,
        radius = coreR * 2.2f,
    )

    // Rotating segmented reactor ring
    rotate(degrees = phase * 360f, pivot = center) {
        for (i in 0 until 10) {
            val startDeg = i * 36f + 4f
            drawArc(
                color = Color(0xFF67E8F9).copy(alpha = 0.65f),
                startAngle = startDeg,
                sweepAngle = 24f,
                useCenter = false,
                topLeft = Offset(center.x - coreR, center.y - coreR),
                size = Size(coreR * 2f, coreR * 2f),
                style = Stroke(width = 4.2f, cap = StrokeCap.Butt),
            )
        }
    }
    // Counter-rotating inner gold/cyan ring
    rotate(degrees = -phase * 360f * 1.5f, pivot = center) {
        val innerR = coreR * 0.58f
        for (i in 0 until 6) {
            drawArc(
                color = Color(0xFFFBBF24).copy(alpha = 0.65f),
                startAngle = i * 60f + 8f,
                sweepAngle = 40f,
                useCenter = false,
                topLeft = Offset(center.x - innerR, center.y - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = 2.4f),
            )
        }
    }

    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFF59E0B).copy(alpha = 0.8f), Color(0xFF38BDF8).copy(alpha = 0.82f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}

private fun DrawScope.drawThorThunderEffect(phase: Float) {
    // Realistic intermittent lightning strike bursts
    val burst1 = sin(phase * 2f * PI.toFloat() * 3f).coerceAtLeast(0f).pow(3)
    val burst2 = sin(phase * 2f * PI.toFloat() * 5f + 1.7f).coerceAtLeast(0f).pow(4)
    val flash = (burst1 * 0.7f + burst2 * 0.85f).coerceIn(0.15f, 1f)

    // Storm cloud ambient illumination
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF38BDF8).copy(alpha = 0.25f * flash),
                Color(0xFF1E3A8A).copy(alpha = 0.45f + 0.25f * flash),
                Color(0xFF020617),
            ),
            center = Offset(size.width * 0.55f, size.height * 0.25f),
            radius = size.width * 0.9f,
        ),
    )

    // Jagged main lightning bolts + branching forks
    val boltSeeds = listOf(0.22f to 1f, 0.68f to -1f)
    boltSeeds.forEachIndexed { idx, (xFrac, dir) ->
        val localFlash = if (idx == 0) (0.3f + 0.7f * burst1) else (0.3f + 0.7f * burst2)
        val jitter = sin(phase * 2f * PI.toFloat() * 7f + idx * 3f)
        val mainPath = Path()
        val forkPath = Path()
        var x = size.width * xFrac
        var y = 0f
        mainPath.moveTo(x, y)
        val steps = 7
        for (s in 1..steps) {
            y = size.height * (s.toFloat() / steps)
            val stepOffset = (if ((s + idx) % 2 == 0) 22f else -19f) * dir + jitter * 8f
            x += stepOffset
            mainPath.lineTo(x, y)
            if (s == 3) {
                forkPath.moveTo(x, y)
                forkPath.lineTo(x + 28f * dir, y + size.height * 0.16f)
                forkPath.lineTo(x + 14f * dir, y + size.height * 0.34f)
            }
        }
        // Outer plasma glow
        drawPath(
            path = mainPath,
            color = Color(0xFF38BDF8).copy(alpha = 0.45f * localFlash),
            style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Bright white-blue core
        drawPath(
            path = mainPath,
            color = Color(0xFFF0F9FF).copy(alpha = 0.92f * localFlash),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Branching fork
        drawPath(
            path = forkPath,
            color = Color(0xFF7DD3FC).copy(alpha = 0.65f * localFlash),
            style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    // Electric plasma sparks
    for (s in 0..8) {
        val sx = ((s * 0.14f + phase * 0.6f) % 1f) * size.width
        val sy = ((s * 0.37f + phase * 0.4f) % 1f) * size.height
        drawCircle(
            color = Color(0xFFBAE6FD).copy(alpha = 0.45f * flash),
            radius = 1.8f,
            center = Offset(sx, sy),
        )
    }

    drawRoundRect(
        color = Color(0xFF60A5FA).copy(alpha = 0.45f + 0.45f * flash),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}

private fun DrawScope.drawDoctorStrangeEffect(phase: Float) {
    val center = Offset(size.width * 0.78f, size.height * 0.5f)
    val r = size.height * 0.48f

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF59E0B).copy(alpha = 0.30f),
                Color(0xFF7C2D12).copy(alpha = 0.32f),
                Color(0xFF09090B),
            ),
            center = center,
            radius = size.width * 0.85f,
        ),
    )

    // Outer rotating Eldritch mandala ring + geometric rune square
    rotate(degrees = phase * 360f, pivot = center) {
        drawCircle(
            color = Color(0xFFFBBF24).copy(alpha = 0.55f),
            radius = r,
            center = center,
            style = Stroke(width = 2.2f),
        )
        drawCircle(
            color = Color(0xFFF97316).copy(alpha = 0.42f),
            radius = r * 0.82f,
            center = center,
            style = Stroke(width = 1.5f),
        )
        // Rotating square inside mandala
        val side = r * 1.15f
        drawRect(
            color = Color(0xFFFDE68A).copy(alpha = 0.36f),
            topLeft = Offset(center.x - side / 2f, center.y - side / 2f),
            size = Size(side, side),
            style = Stroke(width = 1.4f),
        )
    }

    // Counter-rotating second square + inner runes
    rotate(degrees = -phase * 360f * 1.2f + 45f, pivot = center) {
        val side2 = r * 1.15f
        drawRect(
            color = Color(0xFFFB923C).copy(alpha = 0.36f),
            topLeft = Offset(center.x - side2 / 2f, center.y - side2 / 2f),
            size = Size(side2, side2),
            style = Stroke(width = 1.4f),
        )
        drawCircle(
            color = Color(0xFFFEF08A).copy(alpha = 0.55f),
            radius = r * 0.42f,
            center = center,
            style = Stroke(width = 1.6f),
        )
    }

    // Sling-ring spark embers flying off tangentially
    for (i in 0..9) {
        val a = phase * 2f * PI.toFloat() + i * (2f * PI.toFloat() / 10f)
        val dist = r * (0.95f + ((phase * 2f + i * 0.1f) % 0.45f))
        val ex = center.x + cos(a) * dist
        val ey = center.y + sin(a) * dist
        drawLine(
            color = Color(0xFFFDE047).copy(alpha = 0.55f),
            start = Offset(ex, ey),
            end = Offset(ex - sin(a) * 10f, ey + cos(a) * 10f),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round,
        )
    }

    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFF59E0B).copy(alpha = 0.78f), Color(0xFFEA580C).copy(alpha = 0.78f)),
        ),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}

private fun DrawScope.drawHulkGammaEffect(phase: Float) {
    val t = phase * 2f * PI.toFloat()
    val pulse = 0.5f + 0.5f * sin(t * 2f)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF16A34A).copy(alpha = 0.34f + 0.18f * pulse),
                Color(0xFF052E16).copy(alpha = 0.78f),
                Color(0xFF040A06),
            ),
            center = Offset(size.width * 0.75f, size.height * 0.55f),
            radius = size.width * 0.85f,
        ),
    )

    // Sub-surface glowing gamma veins
    for (v in 0..3) {
        val startX = size.width * (0.55f + v * 0.12f)
        val path = Path().apply {
            moveTo(startX, size.height)
            lineTo(startX - 18f, size.height * 0.65f)
            lineTo(startX + 14f, size.height * 0.35f)
            lineTo(startX - 8f, 0f)
        }
        drawPath(
            path = path,
            color = Color(0xFF4ADE80).copy(alpha = 0.22f + 0.25f * pulse),
            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    // Rising gamma radiation particles
    for (p in 0..8) {
        val px = size.width * (0.1f + p * 0.1f)
        val py = size.height * (1f - ((phase + p * 0.17f) % 1f))
        drawCircle(
            color = Color(0xFF86EFAC).copy(alpha = 0.35f + 0.2f * pulse),
            radius = 2.2f,
            center = Offset(px, py),
        )
    }

    drawRoundRect(
        color = Color(0xFF22C55E).copy(alpha = 0.55f + 0.35f * pulse),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )
}
