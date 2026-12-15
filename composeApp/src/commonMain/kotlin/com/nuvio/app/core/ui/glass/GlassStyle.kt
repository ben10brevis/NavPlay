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
import com.nuvio.app.core.ui.appearance.LiquidGlassSettings
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

@Immutable
data class GlassStyle(
    val enabled: Boolean = true,
    val blurRadius: Dp = 0.dp,
    val backgroundTint: Color = Color(0xFF0A0D16),
    val tintOpacity: Float = 0.22f,
    val saturation: Float = 1.25f,
    val borderGradient: Brush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.06f),
        ),
    ),
    val borderWidth: Dp = 0.75.dp,
    val innerHighlight: Color = Color.White.copy(alpha = 0.14f),
    val specularLighting: Boolean = true,
    val cornerRadius: Dp = 22.dp,
    val shadowElevation: Dp = 10.dp,
    val transparency: Float = 0.80f,
    val subtleNoiseTexture: Boolean = false,
    val reduceTransparency: Boolean = false,
    val borderIntensity: Float = 0.65f,
    val glassStrength: Float = 0.70f,
    val refraction: Float = 0.60f,
    val animationIntensity: Float = 0.70f,
    val settings: LiquidGlassSettings = LiquidGlassSettings.Default,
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
        val lg = appearance.liquidGlass
        val effectiveGlass = appearance.glassEnabled && lg.enabled && !appearance.reduceTransparency
        // Background Blur defaults to 0% -> 0.dp so underlying content stays sharp unless user adds blur
        val blur = if (effectiveGlass && lg.backgroundBlur > 0.005f) {
            (lg.backgroundBlur * 22f).dp
        } else {
            0.dp
        }
        val baseTint = if (isDark) Color(0xFF0A0D16) else Color(0xFFF6F9FF)
        val transparency = if (effectiveGlass) lg.transparency.coerceIn(0f, 1f) else 0f
        // 80% transparency => ~0.22 tint opacity on dark glass (clear optical look)
        val tintAlpha = when {
            appearance.reduceTransparency -> 0.96f
            !effectiveGlass -> if (isDark) 0.92f else 0.96f
            isDark -> (0.06f + (1f - transparency) * 0.80f).coerceIn(0.06f, 0.90f)
            else -> (0.16f + (1f - transparency) * 0.76f).coerceIn(0.16f, 0.94f)
        }
        val strength = lg.glassStrength.coerceIn(0f, 1f)
        val edgeGlow = lg.edgeGlow.coerceIn(0f, 1f)
        val refraction = lg.refraction.coerceIn(0f, 1f)
        val borderAlphaTop = ((if (isDark) 0.48f else 0.78f) * edgeGlow * (0.45f + 0.55f * strength)).coerceIn(0f, 0.85f)
        val borderAlphaMid = (0.10f * edgeGlow + 0.14f * refraction * edgeGlow).coerceIn(0f, 0.42f)
        val borderAlphaBottom = ((if (isDark) 0.24f else 0.45f) * edgeGlow).coerceIn(0f, 0.55f)
        val edgeBase = if (isDark) Color.White else Color(0xFFFFFFFF)
        val darkBottomEdge = if (isDark) edgeBase.copy(alpha = borderAlphaBottom) else Color(0xFF94A3B8).copy(alpha = borderAlphaBottom)
        GlassStyle(
            enabled = effectiveGlass,
            blurRadius = blur,
            backgroundTint = baseTint,
            tintOpacity = tintAlpha,
            saturation = appearance.glassSaturation,
            borderGradient = Brush.linearGradient(
                listOf(
                    edgeBase.copy(alpha = borderAlphaTop),
                    primaryAccent.copy(alpha = (borderAlphaMid * 0.7f).coerceIn(0f, 0.35f)),
                    edgeBase.copy(alpha = (borderAlphaMid * 0.55f).coerceIn(0f, 0.25f)),
                    darkBottomEdge,
                ),
            ),
            borderWidth = if (effectiveGlass && edgeGlow > 0.02f && appearance.cardBorderWidthDp > 0.02f) {
                (appearance.cardBorderWidthDp * (0.65f + 0.55f * strength)).coerceIn(0.45f, 2.0f).dp
            } else if (!effectiveGlass) {
                0.75.dp
            } else {
                0.dp
            },
            innerHighlight = Color.White.copy(
                alpha = if (effectiveGlass) {
                    ((if (isDark) 0.18f else 0.42f) * strength).coerceIn(0f, 0.36f)
                } else {
                    0f
                },
            ),
            specularLighting = effectiveGlass && (edgeGlow > 0.05f || strength > 0.05f),
            cornerRadius = lg.resolvedGlobalCornerRadiusDp().dp,
            shadowElevation = (appearance.cardElevationDp * (0.5f + 0.7f * strength)).dp,
            transparency = transparency,
            subtleNoiseTexture = appearance.subtleNoiseEnabled,
            reduceTransparency = appearance.reduceTransparency,
            borderIntensity = edgeGlow,
            glassStrength = strength,
            refraction = refraction,
            animationIntensity = lg.animationIntensity.coerceIn(0f, 1f),
            settings = lg,
        )
    }
}
