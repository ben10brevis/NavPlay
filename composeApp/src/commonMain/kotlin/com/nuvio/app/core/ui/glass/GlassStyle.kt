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
): GlassStyle {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primaryAccent = MaterialTheme.nuvio.colors.accent
    val secondaryAccent = MaterialTheme.nuvio.colors.accentStrong
    return remember(appearance, isDark, primaryAccent, secondaryAccent) {
        val effectiveGlass = appearance.glassEnabled && !appearance.reduceTransparency
        val blur = if (effectiveGlass) (6f + 30f * appearance.glassBlurStrength).dp else 0.dp
        val baseTint = if (isDark) Color(0xFF0D0F18) else Color(0xFFF6F8FC)
        val tintAlpha = if (appearance.reduceTransparency) {
            0.94f
        } else if (!appearance.glassEnabled) {
            0.88f
        } else {
            appearance.glassTintOpacity.coerceIn(0.15f, 0.92f)
        }
        val borderAlphaTop = (if (isDark) 0.34f else 0.65f) * appearance.glassBorderIntensity
        val borderAlphaBottom = (if (isDark) 0.05f else 0.18f) * appearance.glassBorderIntensity
        GlassStyle(
            enabled = effectiveGlass,
            blurRadius = blur,
            backgroundTint = baseTint,
            tintOpacity = tintAlpha,
            saturation = appearance.glassSaturation,
            borderGradient = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = borderAlphaTop.coerceIn(0f, 0.85f)),
                    primaryAccent.copy(alpha = (0.22f * appearance.glassBorderIntensity).coerceIn(0f, 0.5f)),
                    secondaryAccent.copy(alpha = (0.14f * appearance.glassBorderIntensity).coerceIn(0f, 0.4f)),
                    Color.White.copy(alpha = borderAlphaBottom.coerceIn(0f, 0.5f)),
                ),
            ),
            borderWidth = if (appearance.glassBorderIntensity > 0.05f) 0.8.dp else 0.dp,
            innerHighlight = (if (isDark) Color.White else Color.White).copy(
                alpha = (0.16f * appearance.glassBorderIntensity).coerceIn(0f, 0.3f),
            ),
            specularLighting = appearance.glassBorderIntensity > 0.1f,
            cornerRadius = appearance.glassCornerRadiusDp.dp,
            shadowElevation = if (isDark) 14.dp else 10.dp,
            transparency = 1f - tintAlpha,
            subtleNoiseTexture = appearance.subtleNoiseEnabled,
            reduceTransparency = appearance.reduceTransparency,
            borderIntensity = appearance.glassBorderIntensity,
        )
    }
}
