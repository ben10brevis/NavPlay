package com.nuvio.app.features.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nuvio.app.core.ui.LocalScreenActive
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect
import com.nuvio.app.core.ui.appearance.NavPlayProfileCardRatio
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal fun Modifier.profileCardRatioModifier(
    ratio: NavPlayProfileCardRatio,
    maxHeightDp: Int = 360,
): Modifier {
    val sized = this.heightIn(min = ratio.minHeightDp.dp, max = maxHeightDp.dp)
    val aspect = ratio.aspectRatio
    return if (aspect != null) sized.aspectRatio(aspect, matchHeightConstraintsFirst = false) else sized
}

/**
 * Renders animated backdrops (Thor Thunder, Spider-Man, or Custom accent glow)
 * on the Profile & Mail Address card, keeping text crisp via a readability scrim.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun ProfileCardEffectBackdrop(
    effect: NavPlayProfileCardEffect,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
    focalY: Float = LocalAppearanceSettings.current.resolvedProfileCardFocalY(effect),
    customImageUri: String = LocalAppearanceSettings.current.customProfileCardImageUri,
) {
    if (effect == NavPlayProfileCardEffect.NONE) return
    val screenActive = LocalScreenActive.current
    val shouldAnimate = animationsEnabled && screenActive
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val platformContext = LocalPlatformContext.current

    if (effect == NavPlayProfileCardEffect.THOR ||
        effect == NavPlayProfileCardEffect.SPIDERMAN ||
        (effect == NavPlayProfileCardEffect.CUSTOM && customImageUri.isNotBlank())
    ) {
        val modelData: Any = when (effect) {
            NavPlayProfileCardEffect.THOR -> Res.getUri("files/thor_thunder_fx.webp")
            NavPlayProfileCardEffect.SPIDERMAN -> Res.getUri("files/spiderman_fx.webp")
            else -> customImageUri
        }
        val borderColor = when (effect) {
            NavPlayProfileCardEffect.THOR -> Color(0xFF60A5FA).copy(alpha = 0.65f)
            NavPlayProfileCardEffect.SPIDERMAN -> Color(0xFFEF4444).copy(alpha = 0.72f)
            else -> LocalAppearanceSettings.current.resolvedPrimaryAccentColor().copy(alpha = 0.70f)
        }
        val cropAlignment = BiasAlignment(
            horizontalBias = 0f,
            verticalBias = (focalY.coerceIn(0f, 1f) * 2f - 1f),
        )
        val imageRequest = remember(modelData, platformContext) {
            ImageRequest.Builder(platformContext)
                .data(modelData)
                .size(720, 480)
                .build()
        }
        val scrimColors = if (isDarkTheme) {
            listOf(
                Color.Black.copy(alpha = 0.64f),
                Color.Black.copy(alpha = 0.18f),
                Color.Black.copy(alpha = 0.36f),
            )
        } else {
            listOf(
                Color.Black.copy(alpha = 0.74f),
                Color.Black.copy(alpha = 0.32f),
                Color.Black.copy(alpha = 0.48f),
            )
        }
        Box(modifier = modifier) {
            if (shouldAnimate || effect == NavPlayProfileCardEffect.CUSTOM) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = cropAlignment,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(colors = scrimColors)),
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

    // CUSTOM: animated gradient & border glow using the user's accent colors
    val appearance = LocalAppearanceSettings.current
    val primary = appearance.resolvedPrimaryAccentColor()
    val secondary = appearance.resolvedSecondaryAccentColor()
    val phase = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "profile_custom_fx")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "custom_fx_phase",
        )
        value
    } else {
        0.25f
    }

    Canvas(modifier = modifier) {
        val angle = phase * 2f * PI.toFloat()
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.36f),
                    secondary.copy(alpha = 0.20f),
                    Color(0xFF07090F),
                ),
                center = Offset(
                    size.width * (0.5f + 0.25f * cos(angle)),
                    size.height * (0.5f + 0.2f * sin(angle)),
                ),
                radius = size.width * 0.9f,
            ),
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(primary.copy(alpha = 0.75f), secondary.copy(alpha = 0.75f)),
            ),
            cornerRadius = CornerRadius(24f, 24f),
            style = Stroke(width = 2.4f),
        )
    }
}

/**
 * Renders 3D electric-blue & white-hot lightning bolts (Thor) or 3D twisted silk spider-webs
 * (Spider-Man) bursting *outside* the profile card bounds on tab entry or tap ("come and go"),
 * synced to each effect's WebP loop. Must be placed outside the clipped card Box.
 */
@Composable
internal fun ProfileCardOuterLightningOverlay(
    effect: NavPlayProfileCardEffect,
    animationsEnabled: Boolean,
    cornerRadiusDp: Float = 24f,
    burstTrigger: Int = 0,
    modifier: Modifier = Modifier,
) {
    val screenActive = LocalScreenActive.current
    if (!animationsEnabled || !screenActive) return
    if (effect != NavPlayProfileCardEffect.THOR && effect != NavPlayProfileCardEffect.SPIDERMAN) return

    val burstAnim = remember { Animatable(0f) }
    LaunchedEffect(effect, burstTrigger) {
        burstAnim.snapTo(0.08f)
        burstAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        )
        delay(420L)
        burstAnim.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 920, easing = LinearEasing),
        )
    }

    val burst = burstAnim.value.coerceIn(0f, 1f)
    if (effect == NavPlayProfileCardEffect.SPIDERMAN) {
        ProfileCardOuterSpiderWebOverlay(
            cornerRadiusDp = cornerRadiusDp,
            burst = burst,
            modifier = modifier,
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "thor_outer_3d_lightning")
    // Matches thor_thunder_fx.webp exact loop duration (10.135s)
    val syncPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10_135, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "thor_sync_phase",
    )
    val flickerPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "thor_flicker_phase",
    )

    Canvas(
        modifier = modifier.graphicsLayer { clip = false },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Intensity envelope synced to the 4 scenes in thor_thunder_fx.webp
        val stormIntensity = when {
            syncPhase < 0.20f -> 0.48f + 0.16f * sin(syncPhase * 40f).coerceAtLeast(0f)
            syncPhase < 0.45f -> 0.66f + 0.18f * sin(syncPhase * 55f).coerceAtLeast(0f)
            syncPhase < 0.72f -> 0.90f + 0.10f * sin(syncPhase * 70f).coerceAtLeast(0f)
            else -> 1.0f
        }

        val reach = 26.dp.toPx() * (0.78f + 0.32f * stormIntensity)
        val cornerPx = cornerRadiusDp.dp.toPx()
        val pulseStep = (flickerPhase * 6f).toInt() + (syncPhase * 24f).toInt()

        // Outer 3D volumetric cyan-blue storm aura spilling beyond the card border
        if (burst > 0.02f) {
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.24f * stormIntensity * burst),
                        Color(0xFF1D4ED8).copy(alpha = 0.14f * stormIntensity * burst),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.56f, h * 0.42f),
                    radius = maxOf(w, h) * 0.78f,
                ),
                topLeft = Offset(-reach * 0.85f, -reach * 0.85f),
                size = androidx.compose.ui.geometry.Size(w + reach * 1.7f, h + reach * 1.7f),
                cornerRadius = CornerRadius(cornerPx + reach * 0.5f, cornerPx + reach * 0.5f),
            )
        }

        // Luminous electrified card rim (quiet ambient idle, bright surge on burst)
        val rimBoost = 0.28f + 0.72f * burst
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF38BDF8).copy(alpha = 0.50f * stormIntensity * rimBoost),
                    Color(0xFFE0F2FE).copy(alpha = 0.90f * stormIntensity * rimBoost),
                    Color(0xFF2563EB).copy(alpha = 0.65f * stormIntensity * rimBoost),
                ),
            ),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = (1.4f + 0.8f * burst).dp.toPx()),
        )

        if (burst <= 0.02f) return@Canvas

        // Long sweeping fractal lightning bolts erupting from inside the Thor scene out past the card
        val bolts = listOf(
            // Upper-center & right sky arcs (matching reference image's top/right diagonal surges)
            LightningAnchor(Offset(w * 0.52f, h * 0.12f), Offset(w * 0.36f, -reach * 1.05f), 11, 1.0f),
            LightningAnchor(Offset(w * 0.62f, h * 0.14f), Offset(w * 0.82f, -reach * 0.95f), 23, 0.95f),
            LightningAnchor(Offset(w * 0.78f, h * 0.26f), Offset(w + reach * 1.05f, -reach * 0.45f), 37, 1.0f),
            // Right-side sweeping plasma arcs
            LightningAnchor(Offset(w * 0.86f, h * 0.52f), Offset(w + reach * 1.10f, h * 0.34f), 49, 0.92f),
            LightningAnchor(Offset(w * 0.84f, h * 0.74f), Offset(w + reach * 0.95f, h + reach * 0.45f), 61, 0.88f),
            // Bottom-center & Stormbreaker left arcs
            LightningAnchor(Offset(w * 0.58f, h * 0.88f), Offset(w * 0.70f, h + reach * 1.02f), 73, 0.90f),
            LightningAnchor(Offset(w * 0.34f, h * 0.86f), Offset(w * 0.18f, h + reach * 1.0f), 89, 0.94f),
            LightningAnchor(Offset(w * 0.16f, h * 0.70f), Offset(-reach * 1.05f, h + reach * 0.38f), 97, 0.92f),
            LightningAnchor(Offset(w * 0.12f, h * 0.32f), Offset(-reach * 1.0f, -reach * 0.35f), 109, 0.90f),
        )

        val reachScale = (0.25f + 0.75f * burst).coerceIn(0f, 1f)
        bolts.forEachIndexed { idx, bolt ->
            val wave = 0.5f + 0.5f * sin((syncPhase * 2f * PI + idx * 0.85).toFloat())
            val boltAlpha = (0.42f + 0.58f * wave) * stormIntensity * burst
            if (boltAlpha > 0.08f) {
                draw3dLightningBolt(
                    start = bolt.start,
                    end = lerp(bolt.start, bolt.end, reachScale),
                    seed = bolt.seed + pulseStep * 7,
                    intensity = bolt.strength * boltAlpha,
                )
            }
        }
    }
}

private data class LightningAnchor(
    val start: Offset,
    val end: Offset,
    val seed: Int,
    val strength: Float,
)

private fun DrawScope.draw3dLightningBolt(
    start: Offset,
    end: Offset,
    seed: Int,
    intensity: Float,
) {
    val points = subdivideLightningPoints(
        start = start,
        end = end,
        seed = seed,
        depth = 4, // 16 organic fractal micro-segments
        initialJitterPx = 11.dp.toPx(),
    )

    // Wide atmospheric cyan-blue volumetric light around the root & arc
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF7DD3FC).copy(alpha = 0.45f * intensity),
                Color(0xFF2563EB).copy(alpha = 0.22f * intensity),
                Color.Transparent,
            ),
            center = start,
            radius = 22.dp.toPx(),
        ),
        radius = 22.dp.toPx(),
        center = start,
        blendMode = BlendMode.Plus,
    )

    drawTaperedPlasmaBolt(
        points = points,
        intensity = intensity,
        baseCoreWidthPx = 2.2.dp.toPx(),
        baseMidWidthPx = 6.2.dp.toPx(),
        baseGlowWidthPx = 16.dp.toPx(),
    )

    // Branch 1 from ~38% along the bolt
    val branchIdx1 = (points.size * 0.38f).toInt().coerceIn(1, points.lastIndex - 1)
    val b1Start = points[branchIdx1]
    val b1End = Offset(
        b1Start.x + (end.x - start.x) * 0.48f + (((seed * 5) % 11) - 5) * 3.dp.toPx(),
        b1Start.y + (end.y - start.y) * 0.48f + (((seed * 11) % 11) - 5) * 3.dp.toPx(),
    )
    val b1Points = subdivideLightningPoints(b1Start, b1End, seed + 31, depth = 3, initialJitterPx = 6.dp.toPx())
    drawTaperedPlasmaBolt(
        points = b1Points,
        intensity = intensity * 0.80f,
        baseCoreWidthPx = 1.3.dp.toPx(),
        baseMidWidthPx = 3.8.dp.toPx(),
        baseGlowWidthPx = 10.dp.toPx(),
    )

    // Branch 2 from ~66% along the bolt
    val branchIdx2 = (points.size * 0.66f).toInt().coerceIn(1, points.lastIndex - 1)
    val b2Start = points[branchIdx2]
    val b2End = Offset(
        b2Start.x + (end.x - start.x) * 0.32f - (((seed * 7) % 11) - 5) * 2.8.dp.toPx(),
        b2Start.y + (end.y - start.y) * 0.32f + (((seed * 13) % 11) - 5) * 2.8.dp.toPx(),
    )
    val b2Points = subdivideLightningPoints(b2Start, b2End, seed + 67, depth = 3, initialJitterPx = 4.5.dp.toPx())
    drawTaperedPlasmaBolt(
        points = b2Points,
        intensity = intensity * 0.65f,
        baseCoreWidthPx = 0.9.dp.toPx(),
        baseMidWidthPx = 2.6.dp.toPx(),
        baseGlowWidthPx = 7.dp.toPx(),
    )
}

private fun DrawScope.drawTaperedPlasmaBolt(
    points: List<Offset>,
    intensity: Float,
    baseCoreWidthPx: Float,
    baseMidWidthPx: Float,
    baseGlowWidthPx: Float,
) {
    if (points.size < 2) return
    val count = points.size - 1
    for (i in 0 until count) {
        val t = i.toFloat() / count.toFloat()
        val taper = (1f - t * 0.82f).coerceIn(0.15f, 1f)
        val alphaFade = (1f - t * 0.55f).coerceIn(0.25f, 1f)
        val a = points[i]
        val b = points[i + 1]

        // Soft volumetric cyan-blue outer light
        drawLine(
            color = Color(0xFF0EA5E9).copy(alpha = 0.22f * intensity * alphaFade),
            start = a,
            end = b,
            strokeWidth = baseGlowWidthPx * taper * intensity,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Plus,
        )
        // Electric sky-blue plasma
        drawLine(
            color = Color(0xFF60A5FA).copy(alpha = 0.68f * intensity * alphaFade),
            start = a,
            end = b,
            strokeWidth = baseMidWidthPx * taper * intensity,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Plus,
        )
        // White-hot core
        drawLine(
            color = Color.White.copy(alpha = 0.96f * intensity * alphaFade),
            start = a,
            end = b,
            strokeWidth = baseCoreWidthPx * taper,
            cap = StrokeCap.Round,
        )
    }
}

private fun subdivideLightningPoints(
    start: Offset,
    end: Offset,
    seed: Int,
    depth: Int,
    initialJitterPx: Float,
): List<Offset> {
    var current = listOf(start, end)
    var jitter = initialJitterPx
    var s = seed
    repeat(depth) {
        val next = ArrayList<Offset>(current.size * 2)
        for (i in 0 until current.lastIndex) {
            val a = current[i]
            val b = current[i + 1]
            next.add(a)
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val perpX = -dy / len
            val perpY = dx / len
            s = s * 1103515245 + 12345
            val rand = (((s ushr 16) and 0x7FFF) % 200) / 100f - 1f
            val mid = Offset(
                x = (a.x + b.x) * 0.5f + perpX * rand * jitter,
                y = (a.y + b.y) * 0.5f + perpY * rand * jitter,
            )
            next.add(mid)
        }
        next.add(current.last())
        current = next
        jitter *= 0.52f
    }
    return current
}

@Composable
private fun ProfileCardOuterSpiderWebOverlay(
    cornerRadiusDp: Float = 24f,
    burst: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "spidey_outer_3d_web")
    // Matches spiderman_fx.webp exact loop duration (12.50s)
    val syncPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spidey_sync_phase",
    )

    Canvas(
        modifier = modifier.graphicsLayer { clip = false },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val cornerPx = cornerRadiusDp.dp.toPx()
        val reach = 28.dp.toPx()

        // Scene-synced tension pulse (swinging -> web-shoot -> vault -> skyscraper swing)
        val webPulse = when {
            syncPhase < 0.22f -> 0.78f + 0.22f * sin(syncPhase * 18f).coerceAtLeast(0f)
            syncPhase < 0.50f -> 0.92f + 0.08f * sin(syncPhase * 28f).coerceAtLeast(0f)
            syncPhase < 0.75f -> 0.85f + 0.15f * sin(syncPhase * 22f).coerceAtLeast(0f)
            else -> 0.90f + 0.10f * sin(syncPhase * 24f).coerceAtLeast(0f)
        }

        // Subtle crimson + silk-white rim highlight (quiet idle, bright surge on burst)
        val rimBoost = 0.28f + 0.72f * burst
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFEF4444).copy(alpha = 0.65f * webPulse * rimBoost),
                    Color(0xFFF8FAFC).copy(alpha = 0.75f * webPulse * rimBoost),
                    Color(0xFFDC2626).copy(alpha = 0.55f * webPulse * rimBoost),
                ),
            ),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = (1.3f + 0.7f * burst).dp.toPx()),
        )

        if (burst <= 0.02f) return@Canvas

        // 3D twisted silk web strands shooting out from the card into outer space
        val strands = listOf(
            // Primary upper-right web shoot (matching reference image fan-out)
            WebStrandAnchor(Offset(w * 0.68f, h * 0.22f), Offset(w + reach * 1.15f, -reach * 0.55f), 1.0f, 1),
            // Right-lower anchor web
            WebStrandAnchor(Offset(w * 0.86f, h * 0.72f), Offset(w + reach * 1.0f, h + reach * 0.42f), 0.88f, 2),
            // Top-left diagonal web
            WebStrandAnchor(Offset(w * 0.28f, h * 0.16f), Offset(w * 0.10f, -reach * 0.95f), 0.90f, 3),
            // Bottom-left web shoot
            WebStrandAnchor(Offset(w * 0.22f, h * 0.78f), Offset(-reach * 1.05f, h + reach * 0.48f), 0.95f, 4),
            // Left-upper silk tether
            WebStrandAnchor(Offset(w * 0.10f, h * 0.34f), Offset(-reach * 1.0f, -reach * 0.32f), 0.85f, 5),
        )

        val reachScale = (0.20f + 0.80f * burst).coerceIn(0f, 1f)
        strands.forEachIndexed { idx, strand ->
            val wave = 0.65f + 0.35f * sin((syncPhase * 2f * PI + idx * 1.1).toFloat())
            draw3dTwistedWebStrand(
                start = strand.start,
                end = lerp(strand.start, strand.end, reachScale),
                twistPhase = syncPhase * 2f * PI.toFloat() + idx * 0.7f,
                intensity = strand.strength * webPulse * wave * burst,
                seed = strand.seed,
            )
        }
    }
}

private data class WebStrandAnchor(
    val start: Offset,
    val end: Offset,
    val strength: Float,
    val seed: Int,
)

private fun DrawScope.draw3dTwistedWebStrand(
    start: Offset,
    end: Offset,
    twistPhase: Float,
    intensity: Float,
    seed: Int,
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val dirX = dx / len
    val dirY = dy / len
    val perpX = -dirY
    val perpY = dirX

    // 1) Twisted braided silk rope from start (0%) to fan-out junction (58%)
    val ropeSteps = 20
    val junctionT = 0.58f
    val strandA = Path()
    val strandB = Path()
    val shadowOffset = Offset(2.2.dp.toPx(), 2.2.dp.toPx())

    for (i in 0..ropeSteps) {
        val f = i.toFloat() / ropeSteps.toFloat()
        val t = f * junctionT
        val cx = start.x + dx * t
        val cy = start.y + dy * t
        val amp = (2.6.dp.toPx() * (1f - f * 0.35f)) * sin(f * PI.toFloat()).coerceAtLeast(0.18f)
        val wave = sin(f * 5f * PI.toFloat() + twistPhase) * amp
        val pA = Offset(cx + perpX * wave, cy + perpY * wave)
        val pB = Offset(cx - perpX * wave, cy - perpY * wave)
        if (i == 0) {
            strandA.moveTo(pA.x, pA.y)
            strandB.moveTo(pB.x, pB.y)
        } else {
            strandA.lineTo(pA.x, pA.y)
            strandB.lineTo(pB.x, pB.y)
        }
    }

    // 3D drop shadow under braided rope
    val shadowA = Path().apply { addPath(strandA, shadowOffset) }
    drawPath(
        path = shadowA,
        color = Color(0xFF020617).copy(alpha = 0.55f * intensity),
        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
    )

    // Braided silk strands
    drawPath(
        path = strandA,
        color = Color(0xFFE2E8F0).copy(alpha = 0.86f * intensity),
        style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(
        path = strandB,
        color = Color.White.copy(alpha = 0.94f * intensity),
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
    )

    // 2) Fanned-out 3D silk cone / net from junction (58%) to outer edge (100%)
    val junction = Offset(start.x + dx * junctionT, start.y + dy * junctionT)
    val fanSpread = 15.dp.toPx()
    val rayCount = 7
    val rayTips = ArrayList<Offset>(rayCount)
    for (r in 0 until rayCount) {
        val frac = (r.toFloat() / (rayCount - 1).toFloat()) * 2f - 1f // -1..1
        val tip = Offset(
            x = end.x + perpX * frac * fanSpread,
            y = end.y + perpY * frac * fanSpread,
        )
        rayTips.add(tip)

        // Ray shadow
        drawLine(
            color = Color(0xFF020617).copy(alpha = 0.40f * intensity),
            start = junction + shadowOffset,
            end = tip + shadowOffset,
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
        // Silk ray
        val isEdgeRay = r == 0 || r == rayCount - 1 || r == rayCount / 2
        drawLine(
            color = Color.White.copy(alpha = (if (isEdgeRay) 0.90f else 0.58f) * intensity),
            start = junction,
            end = tip,
            strokeWidth = (if (isEdgeRay) 1.4f else 0.85f).dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    // 3) Curved cross-webbing threads across the fanned-out cone
    val ringFractions = listOf(0.35f, 0.65f, 0.92f)
    for (rf in ringFractions) {
        val ringPath = Path()
        for (r in 0 until rayCount) {
            val tip = rayTips[r]
            val pt = Offset(
                x = junction.x + (tip.x - junction.x) * rf,
                y = junction.y + (tip.y - junction.y) * rf,
            )
            if (r == 0) {
                ringPath.moveTo(pt.x, pt.y)
            } else {
                val prevTip = rayTips[r - 1]
                val prevPt = Offset(
                    x = junction.x + (prevTip.x - junction.x) * rf,
                    y = junction.y + (prevTip.y - junction.y) * rf,
                )
                val sag = 1.8.dp.toPx() * rf
                val ctrl = Offset(
                    x = (prevPt.x + pt.x) * 0.5f - dirX * sag,
                    y = (prevPt.y + pt.y) * 0.5f - dirY * sag,
                )
                ringPath.quadraticTo(ctrl.x, ctrl.y, pt.x, pt.y)
            }
        }
        drawPath(
            path = ringPath,
            color = Color(0xFFF1F5F9).copy(alpha = 0.62f * intensity),
            style = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
