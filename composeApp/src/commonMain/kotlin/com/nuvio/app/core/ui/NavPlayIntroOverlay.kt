package com.nuvio.app.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

internal object NavPlayIntroState {
    var hasPlayedThisProcess: Boolean = false
}

/**
 * Native Compose implementation of `navplay-intro/intro.js` + `logo.svg`.
 * Plays once per cold start over the mounted home screen and splits into 15 vertical
 * strips (center first) to reveal the live app underneath.
 */
@Composable
internal fun NavPlayIntroOverlay(
    reducedMotion: Boolean = false,
) {
    if (NavPlayIntroState.hasPlayedThisProcess || reducedMotion) {
        NavPlayIntroState.hasPlayedThisProcess = true
        return
    }

    var visible by remember { mutableStateOf(true) }
    var t by remember { mutableFloatStateOf(2.24f) }
    val textMeasurer = rememberTextMeasurer()
    val densityScale = LocalDensity.current.density.coerceAtLeast(1f)

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var curT = 2.24f
        // Let the first composition settle before advancing the intro timeline
        withFrameNanos { lastNanos = it }
        while (curT < 4.60f) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.033f)
                lastNanos = frameNanos
                val speed = if (curT < 3.75f) 0.6f else 0.9f
                curT = min(4.60f, curT + dt * speed)
                t = curT
            }
        }
        NavPlayIntroState.hasPlayedThisProcess = true
        visible = false
    }

    if (!visible) return

    val wingPath = remember {
        Path().apply {
            moveTo(271f, 200f)
            lineTo(809f, 512f)
            lineTo(589f, 640f)
            lineTo(466f, 476f)
            lineTo(271f, 369f)
            close()
        }
    }
    val basePath = remember {
        Path().apply {
            moveTo(271f, 497f)
            lineTo(440f, 589f)
            lineTo(492f, 696f)
            lineTo(271f, 824f)
            close()
        }
    }
    val highlightPath = remember {
        Path().apply {
            moveTo(276f, 220f)
            lineTo(762f, 502f)
            lineTo(568f, 522f)
            lineTo(276f, 338f)
            close()
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val k0 = max(w / 360f, h / 720f)
        val ox = (w - 360f * k0) / 2f
        val oy = (h - 720f * k0) / 2f

        val splitK = seg(t, 3.75f, 4.60f)
        if (splitK <= 0f) {
            drawRect(Color(0xFF020308))
            withTransform({
                translate(ox, oy)
                scale(k0, k0, Offset.Zero)
            }) {
                drawIntroScene(t, textMeasurer, densityScale, wingPath, basePath, highlightPath)
            }
        } else {
            val stripCount = 15
            val stripW = w / stripCount
            for (i in 0 until stripCount) {
                val de = abs(i - 7) * 0.04f
                val m = seg(splitK, de, de + 0.7f)
                if (m < 1f) {
                    val yOffset = (if (i % 2 == 1) 1f else -1f) * m * m * m * h * 1.02f
                    val xStart = i * stripW
                    clipRect(
                        left = xStart,
                        top = max(0f, yOffset),
                        right = xStart + stripW + 1f,
                        bottom = min(h, h + yOffset),
                    ) {
                        translate(left = 0f, top = yOffset) {
                            drawRect(Color(0xFF020308), size = Size(w, h))
                            withTransform({
                                translate(ox, oy)
                                scale(k0, k0, Offset.Zero)
                            }) {
                                drawIntroScene(t, textMeasurer, densityScale, wingPath, basePath, highlightPath)
                            }
                            val edgeAlpha = (min(1f, splitK * 8f) * (1f - m)).coerceIn(0f, 1f)
                            drawRect(
                                color = Color(0xFF7DD3FC).copy(alpha = edgeAlpha),
                                topLeft = Offset(xStart, 0f),
                                size = Size(1.5f * k0, h),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawIntroScene(
    t: Float,
    textMeasurer: TextMeasurer,
    densityScale: Float,
    wingPath: Path,
    basePath: Path,
    highlightPath: Path,
) {
    val k = seg(t, 2.24f, 2.55f)
    if (k > 0f) {
        val e = if (k < 0.5f) 4f * k * k * k else 1f - (-2f * k + 2f).pow(3) / 2f
        val circleRadius = e * 460f
        val circlePath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = 180f - circleRadius,
                    top = 335f - circleRadius,
                    right = 180f + circleRadius,
                    bottom = 335f + circleRadius,
                ),
            )
        }

        clipPath(circlePath) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF141A40), Color(0xFF020308)),
                    center = Offset(180f, 330f),
                    radius = 460f,
                ),
                topLeft = Offset.Zero,
                size = Size(360f, 720f),
            )

            // Ambient dual glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x447C3AED), Color.Transparent),
                    center = Offset(110f + 40f * sin(t * 1.7f), 250f),
                    radius = 210f,
                ),
                radius = 210f,
                center = Offset(110f + 40f * sin(t * 1.7f), 250f),
                blendMode = BlendMode.Plus,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3300B4FF), Color.Transparent),
                    center = Offset(260f - 40f * sin(t * 1.4f), 420f),
                    radius = 210f,
                ),
                radius = 210f,
                center = Offset(260f - 40f * sin(t * 1.4f), 420f),
                blendMode = BlendMode.Plus,
            )

            // 45 drifting starlight dots
            val dotVisibility = seg(t, 2.45f, 2.8f)
            for (i in 0 until 45) {
                val dx = rnd(i) * 360f
                val rawY = rnd(i + 4) * 720f - (t - 2f) * 40f * (0.3f + rnd(i + 2)) + 720f
                val dy = ((rawY % 720f) + 720f) % 720f
                val dr = 0.5f + rnd(i + 6)
                val da = (0.5f * rnd(i + 8) * dotVisibility).coerceIn(0f, 1f)
                drawCircle(
                    color = Color(0xFFBCD4FF).copy(alpha = da),
                    radius = dr,
                    center = Offset(dx, dy),
                )
            }

            // NavPlay Logo with spring-back & sheen sweep
            val p = seg(t, 2.34f, 2.82f)
            val sz = 150f * lerp(0.72f, 1f, backOut(p))
            val logoAlpha = easeOutCubic(p)
            val logoLeft = 180f - sz / 2f
            val logoTop = 315f - sz / 2f
            val svgScale = sz / 1024f

            if (logoAlpha > 0.01f) {
                // Soft logo aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF6D72FF).copy(alpha = 0.35f * logoAlpha), Color.Transparent),
                        center = Offset(180f, 315f),
                        radius = sz * 0.72f,
                    ),
                    radius = sz * 0.72f,
                    center = Offset(180f, 315f),
                )

                withTransform({
                    translate(logoLeft, logoTop)
                    scale(svgScale, svgScale, Offset.Zero)
                }) {
                    val wingBrush = Brush.linearGradient(
                        colors = listOf(Color(0xFFA855F7), Color(0xFF6366F1), Color(0xFF00D4FF)),
                        start = Offset(250f, 180f),
                        end = Offset(840f, 560f),
                    )
                    drawPath(wingPath, brush = wingBrush, alpha = logoAlpha)
                    drawPath(
                        wingPath,
                        brush = wingBrush,
                        alpha = logoAlpha,
                        style = Stroke(width = 98f, join = StrokeJoin.Round, cap = StrokeCap.Round),
                    )

                    val baseBrush = Brush.linearGradient(
                        colors = listOf(Color(0xFF5B21B6), Color(0xFF38BDF8)),
                        start = Offset(240f, 840f),
                        end = Offset(540f, 520f),
                    )
                    drawPath(basePath, brush = baseBrush, alpha = logoAlpha)
                    drawPath(
                        basePath,
                        brush = baseBrush,
                        alpha = logoAlpha,
                        style = Stroke(width = 92f, join = StrokeJoin.Round, cap = StrokeCap.Round),
                    )

                    val highlightBrush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                        start = Offset(250f, 180f),
                        end = Offset(620f, 500f),
                    )
                    drawPath(highlightPath, brush = highlightBrush, alpha = logoAlpha)

                    // Light sweep across logo (t = 2.85 .. 3.20)
                    val sweep = seg(t, 2.85f, 3.2f)
                    if (sweep > 0f && sweep < 1f) {
                        val wx = lerp(-150f, 1150f, sweep)
                        val sweepBrush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.72f), Color.Transparent),
                            start = Offset(wx - 220f, 0f),
                            end = Offset(wx + 220f, 180f),
                        )
                        clipPath(wingPath) {
                            drawRect(brush = sweepBrush, size = Size(1024f, 1024f))
                        }
                        clipPath(basePath) {
                            drawRect(brush = sweepBrush, size = Size(1024f, 1024f))
                        }
                    }
                }
            }

            // "NavPlay" letter-by-letter reveal (divide by density because outer scale(k0) already maps 360x720 to px)
            val name = "NavPlay"
            val style = TextStyle(
                color = Color(0xFFF4F5FC),
                fontSize = (38f / densityScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            val totalWidth = textMeasurer.measure(name, style).size.width.toFloat()
            var cursorX = 180f - (totalWidth + 6f) / 2f
            name.forEachIndexed { idx, ch ->
                val charStr = ch.toString()
                val charMeasured = textMeasurer.measure(charStr, style)
                val m = easeOutCubic(seg(t, 2.6f + idx * 0.035f, 2.9f + idx * 0.035f))
                if (m > 0.01f) {
                    drawText(
                        textLayoutResult = charMeasured,
                        color = Color(0xFFF4F5FC).copy(alpha = m),
                        topLeft = Offset(cursorX, 400f + (1f - m) * 16f),
                    )
                }
                cursorX += charMeasured.size.width + 1f
            }
        }

        if (k < 1f) {
            drawCircle(
                color = Color(0xFF8FBAFF).copy(alpha = (1f - k).coerceIn(0f, 1f)),
                radius = circleRadius,
                center = Offset(180f, 335f),
                style = Stroke(width = 3f),
            )
        }
    }

    // 27-bar purple-to-blue music wave below "NavPlay"
    val waveBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFFA855F7), Color(0xFF6366F1), Color(0xFF00D4FF)),
        startX = 70f,
        endX = 290f,
    )
    for (i in 0 until 27) {
        val m = easeOutCubic(seg(t, 2.6f + abs(i - 13) * 0.018f, 2.95f + abs(i - 13) * 0.018f))
        if (m > 0.01f) {
            val env = sin(((i + 1) / 28.0) * PI).toFloat()
            val pulse = 0.35f + 0.65f * abs(sin(t * 11f - i * 0.55f))
            val settle = lerp(1f, 0.55f, seg(t, 3.3f, 3.7f))
            val barH = 4f + 44f * env * m * pulse * settle
            drawRoundRect(
                brush = waveBrush,
                topLeft = Offset(75f + i * 8f, 500f - barH / 2f),
                size = Size(4f, barH),
                cornerRadius = CornerRadius(2f, 2f),
                alpha = m,
            )
        }
    }
}

private fun clamp01(x: Float): Float = x.coerceIn(0f, 1f)
private fun seg(t: Float, a: Float, b: Float): Float = clamp01((t - a) / (b - a))
private fun easeOutCubic(x: Float): Float = 1f - (1f - x).pow(3)
private fun backOut(x: Float): Float = 1f + 2.7f * (x - 1f).pow(3) + 1.7f * (x - 1f).pow(2)
private fun lerp(a: Float, b: Float, k: Float): Float = a + (b - a) * k
private fun rnd(i: Int): Float {
    val s = sin(i * 127.1f) * 43758.5453f
    return s - floor(s)
}
