package com.nuvio.app.core.ui.ott

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * IPL-inspired Cricket emblem: deep royal-navy & gold-amber crest with a dynamic
 * batsman swing arc and cricket ball.
 */
@Composable
fun IplCricketLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    val shape = RoundedCornerShape(size * 0.30f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0E2A78), Color(0xFF1D4ED8), Color(0xFFF59E0B)),
                ),
            )
            .border(0.75.dp, Color(0xFFFCD34D).copy(alpha = 0.7f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.76f)) {
            val w = this.size.width
            val h = this.size.height

            // Dynamic IPL-style sweeping bat/motion arc
            val swingPath = Path().apply {
                moveTo(w * 0.16f, h * 0.78f)
                quadraticTo(w * 0.42f, h * 0.22f, w * 0.84f, h * 0.20f)
            }
            drawPath(
                path = swingPath,
                color = Color(0xFFFDE68A),
                style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Stylized batsman/stump accent
            drawLine(
                color = Color.White,
                start = Offset(w * 0.34f, h * 0.84f),
                end = Offset(w * 0.56f, h * 0.44f),
                strokeWidth = w * 0.12f,
                cap = StrokeCap.Round,
            )

            // Cricket ball
            drawCircle(
                color = Color(0xFFEF4444),
                radius = w * 0.13f,
                center = Offset(w * 0.76f, h * 0.68f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = w * 0.13f,
                center = Offset(w * 0.76f, h * 0.68f),
                style = Stroke(width = w * 0.04f),
            )
        }
    }
}
