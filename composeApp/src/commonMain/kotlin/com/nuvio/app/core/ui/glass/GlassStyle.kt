package com.nuvio.app.core.ui.glass

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.AppearanceSettings
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

@Immutable
data class GlassStyle(
    val enabled: Boolean = true,
    val blurRadius: Dp = 24.dp,
    val backgroundTint: Color = Color(0xFF0E1019),
    val tintOpacity: Float = 0.58f,
    val saturation: Float = 1.25f,
    val borderGradient: Brush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.04f),
        ),
    ),
    val borderWidth: Dp = 0.75.dp,
    val innerHighlight: Color = Color.White.copy(alpha = 0.14f),
    val specularLighting: Boolean = true,
    val cornerRadius: Dp = 22.dp,
    val shadowElevation: Dp = 12.dp,
    val transparency: Float = 0.65f,
    val subtleNoiseTexture: Boolean = false,
    val reduceTransparency: Boolean = false,
    val borderIntensity: Float = 0.72f,
) {
    companion object {
        val Default = GlassStyle()
    }
}

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.Default }
val LocalNavPlayHazeState = compositionLocalOf<HazeState?> { null }

@Composable
fun rememberNavPlayGlassStyle(
    appearance: AppearanceSettings = LocalAppearanceSettings.current,
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
): GlassStyle {
    val primaryAccent = MaterialTheme.nuvio.colors.accent
    val secondaryAccent = MaterialTheme.nuvio.colors.accentStrong
    return remember(appearance, isDark, primaryAccent, secondaryAccent) {
        val effectiveGlass = appearance.glassEnabled && !appearance.reduceTransparency
        // Cap backdrop blur to <= 16.dp so mobile GPUs stay cool and smooth at 60-120fps
        val blur = if (effectiveGlass) (6f + 12f * appearance.glassBlurStrength).dp else 0.dp
        val baseTint = if (isDark) Color(0xFF0E1320) else Color(0xFFFCFDFF)
        val tintAlpha = when {
            appearance.reduceTransparency -> 0.96f
            !appearance.glassEnabled -> 0.92f
            isDark -> appearance.glassTintOpacity.coerceIn(0.38f, 0.90f)
            else -> appearance.glassTintOpacity.coerceIn(0.72f, 0.95f)
        }
        val borderAlphaTop = (if (isDark) 0.34f else 0.72f) * appearance.glassBorderIntensity
        val borderAlphaBottom = (if (isDark) 0.08f else 0.24f) * appearance.glassBorderIntensity
        val edgeBase = if (isDark) Color.White else Color(0xFFFFFFFF)
        GlassStyle(
            enabled = effectiveGlass,
            blurRadius = blur,
            backgroundTint = baseTint,
            tintOpacity = tintAlpha,
            saturation = appearance.glassSaturation,
            borderGradient = Brush.linearGradient(
                listOf(
                    edgeBase.copy(alpha = borderAlphaTop.coerceIn(0f, 0.75f)),
                    primaryAccent.copy(alpha = (0.28f * appearance.glassBorderIntensity).coerceIn(0f, 0.55f)),
                    secondaryAccent.copy(alpha = (0.20f * appearance.glassBorderIntensity).coerceIn(0f, 0.48f)),
                    if (isDark) edgeBase.copy(alpha = borderAlphaBottom.coerceIn(0f, 0.35f)) else Color(0xFFCBD5E1).copy(alpha = 0.45f),
                ),
            ),
            borderWidth = if (appearance.glassBorderIntensity > 0.05f && appearance.cardBorderWidthDp > 0.05f) {
                appearance.cardBorderWidthDp.dp
            } else {
                0.dp
            },
            innerHighlight = Color.White.copy(
                alpha = ((if (isDark) 0.11f else 0.36f) * appearance.glassBorderIntensity).coerceIn(0f, 0.38f),
            ),
            specularLighting = appearance.glassBorderIntensity > 0.1f,
            cornerRadius = appearance.glassCornerRadiusDp.coerceAtLeast(20).dp,
            shadowElevation = appearance.cardElevationDp.dp,
            transparency = 1f - tintAlpha,
            subtleNoiseTexture = appearance.subtleNoiseEnabled,
            reduceTransparency = appearance.reduceTransparency,
            borderIntensity = appearance.glassBorderIntensity,
        )
    }
}
