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
    val reflectionIntensity: Float = 0.80f,
    val bounceStrength: Float = 0.65f,
    val deformationStrength: Float = 0.72f,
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
        // Background Blur defaults to 0% -> 0.dp so underlying content stays razor-sharp unless user adds blur
        val blur = if (effectiveGlass && lg.backgroundBlur > 0.005f) {
            (lg.backgroundBlur * 28f).dp
        } else {
            0.dp
        }
        val baseTint = if (isDark) {
            LiquidTokens.Colors.DarkGlassSurface
        } else {
            LiquidTokens.Colors.LavenderLightGlassTint
        }
        val transparency = if (effectiveGlass) lg.transparency.coerceIn(0f, 1f) else 0f
        // Clear iOS 27-inspired optical glass: high transparency with crisp reflective rim,
        // NOT heavy opaque cards or milky white frosted blur.
        val tintAlpha = when {
            appearance.reduceTransparency -> 0.96f
            !effectiveGlass -> if (isDark) 0.94f else 0.96f
            isDark -> (0.10f + (1f - transparency) * 0.46f).coerceIn(0.08f, 0.58f)
            else -> (0.28f + (1f - transparency) * 0.42f).coerceIn(0.24f, 0.72f)
        }
        val strength = lg.glassStrength.coerceIn(0f, 1f)
        val edgeGlow = if (lg.glassBordersEnabled) lg.edgeGlow.coerceIn(0f, 1f) else 0f
        val refraction = if (lg.dynamicEffectsEnabled) lg.refraction.coerceIn(0f, 1f) else 0f
        val effectiveAnimationIntensity = if (lg.smoothAnimationsEnabled && appearance.animationsEnabled) {
            lg.animationIntensity.coerceIn(0f, 1f)
        } else {
            0f
        }
        val borderAlphaTop = ((if (isDark) 0.42f else 0.72f) * edgeGlow * (0.45f + 0.55f * strength)).coerceIn(0f, 0.62f)
        val borderAlphaMid = (0.10f * edgeGlow + 0.08f * refraction * edgeGlow).coerceIn(0f, 0.24f)
        val borderAlphaBottom = ((if (isDark) 0.20f else 0.40f) * edgeGlow).coerceIn(0f, 0.34f)
        val edgeBase = Color.White
        val iceBlueRim = com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan
        val darkBottomEdge = if (isDark) edgeBase.copy(alpha = borderAlphaBottom) else Color(0xFF94A3B8).copy(alpha = borderAlphaBottom)
        GlassStyle(
            enabled = effectiveGlass,
            blurRadius = blur,
            backgroundTint = baseTint,
            tintOpacity = tintAlpha,
            saturation = appearance.glassSaturation.coerceAtLeast(1.0f),
            borderGradient = Brush.linearGradient(
                listOf(
                    edgeBase.copy(alpha = borderAlphaTop),
                    iceBlueRim.copy(alpha = borderAlphaMid),
                    primaryAccent.copy(alpha = (borderAlphaMid * 0.65f).coerceIn(0f, 0.18f)),
                    darkBottomEdge,
                ),
            ),
            borderWidth = if (effectiveGlass && lg.glassBordersEnabled && edgeGlow > 0.02f && appearance.cardBorderWidthDp > 0.02f) {
                (0.65f + 0.35f * strength).dp
            } else if (!effectiveGlass) {
                0.6.dp
            } else {
                0.dp
            },
            innerHighlight = Color.White.copy(
                alpha = if (effectiveGlass && lg.dynamicEffectsEnabled) {
                    if (isDark) (0.08f + 0.10f * strength).coerceAtMost(0.22f) else 0.30f
                } else {
                    0f
                },
            ),
            specularLighting = effectiveGlass && lg.dynamicEffectsEnabled,
            cornerRadius = lg.resolvedGlobalCornerRadiusDp(
                minDp = LiquidTokens.Radii.CardMin.value.toInt(),
                maxDp = LiquidTokens.Radii.CardHero.value.toInt(),
            ).dp,
            shadowElevation = (appearance.cardElevationDp * 0.6f).dp,
            transparency = transparency,
            subtleNoiseTexture = appearance.subtleNoiseEnabled,
            reduceTransparency = appearance.reduceTransparency,
            borderIntensity = edgeGlow,
            glassStrength = strength,
            refraction = refraction,
            animationIntensity = effectiveAnimationIntensity,
            reflectionIntensity = if (effectiveGlass && lg.dynamicEffectsEnabled) lg.reflectionIntensity.coerceIn(0f, 1f) else 0f,
            bounceStrength = if (effectiveAnimationIntensity > 0f) lg.bounceStrength.coerceIn(0f, 1f) else 0f,
            deformationStrength = if (effectiveAnimationIntensity > 0f) lg.deformationStrength.coerceIn(0f, 1f) else 0f,
            settings = lg,
        )
    }
}
