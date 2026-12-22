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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect
import nuvio.composeapp.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
