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
import com.nuvio.app.core.ui.ott.NavPlayOttExperience
import com.nuvio.app.core.ui.ott.OttThemeTokens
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
    val isCustomOtt = appearance.ottExperience != NavPlayOttExperience.NAVPLAY
    val isHotstar = appearance.ottExperience == NavPlayOttExperience.HOTSTAR
    val isLiquidGlass = appearance.ottExperience == NavPlayOttExperience.LIQUID_GLASS
    val ottTokens = remember(appearance.ottExperience) {
        OttThemeTokens.forExperience(appearance.ottExperience)
    }
    val primaryAccent = if (isCustomOtt) ottTokens.accent else MaterialTheme.nuvio.colors.accent
    val secondaryAccent = if (isCustomOtt) ottTokens.accentSecondary else MaterialTheme.nuvio.colors.accentStrong
    return remember(appearance, isDark, primaryAccent, secondaryAccent, isCustomOtt, isHotstar, isLiquidGlass, ottTokens) {
        val effectiveGlass = if (isLiquidGlass) !appearance.reduceTransparency else (!isHotstar && appearance.glassEnabled && !appearance.reduceTransparency)
        // Cap backdrop blur to <= 16.dp so mobile GPUs stay cool and smooth at 60-120fps
        val blur = when {
            isLiquidGlass && effectiveGlass -> 16.dp
            effectiveGlass -> (4f + 12f * appearance.glassBlurStrength).dp
            else -> 0.dp
        }
        val baseTint = when {
            isCustomOtt -> ottTokens.surfaceElevated
            isDark -> Color(0xFF0C0F1A)
            else -> Color(0xFFFDFEFF)
        }
        val tintAlpha = when {
            isHotstar || appearance.reduceTransparency -> 0.96f
            isLiquidGlass -> (appearance.glassTintOpacity * 0.78f).coerceIn(0.36f, 0.62f)
            !appearance.glassEnabled -> 0.92f
            isDark -> appearance.glassTintOpacity.coerceIn(0.35f, 0.92f)
            else -> appearance.glassTintOpacity.coerceIn(0.68f, 0.95f)
        }
        val borderAlphaTop = if (isLiquidGlass) 0.44f else (if (isDark) 0.26f else 0.24f) * appearance.glassBorderIntensity
        val borderAlphaBottom = if (isLiquidGlass) 0.14f else (if (isDark) 0.05f else 0.14f) * appearance.glassBorderIntensity
        val edgeBase = if (isDark) Color.White else Color(0xFF0F172A)
        GlassStyle(
            enabled = effectiveGlass,
            blurRadius = blur,
            backgroundTint = baseTint,
            tintOpacity = tintAlpha,
            saturation = appearance.glassSaturation,
            borderGradient = Brush.linearGradient(
                listOf(
                    edgeBase.copy(alpha = borderAlphaTop.coerceIn(0f, 0.55f)),
                    primaryAccent.copy(alpha = (if (isLiquidGlass) 0.38f else 0.24f * appearance.glassBorderIntensity).coerceIn(0f, 0.55f)),
                    secondaryAccent.copy(alpha = (if (isLiquidGlass) 0.28f else 0.16f * appearance.glassBorderIntensity).coerceIn(0f, 0.45f)),
                    edgeBase.copy(alpha = borderAlphaBottom.coerceIn(0f, 0.35f)),
                ),
            ),
            borderWidth = when {
                isLiquidGlass -> 1.dp
                isHotstar -> 0.5.dp
                appearance.glassBorderIntensity > 0.05f && appearance.cardBorderWidthDp > 0.05f -> appearance.cardBorderWidthDp.dp
                else -> 0.dp
            },
            innerHighlight = Color.White.copy(
                alpha = if (isHotstar) 0f else ((if (isDark) 0.07f else 0.22f) * appearance.glassBorderIntensity).coerceIn(0f, 0.28f),
            ),
            specularLighting = !isHotstar && appearance.glassBorderIntensity > 0.1f,
            cornerRadius = if (isCustomOtt) ottTokens.cardCornerRadius else appearance.glassCornerRadiusDp.dp,
            shadowElevation = appearance.cardElevationDp.dp,
            transparency = 1f - tintAlpha,
            subtleNoiseTexture = appearance.subtleNoiseEnabled,
            reduceTransparency = appearance.reduceTransparency,
            borderIntensity = appearance.glassBorderIntensity,
        )
    }
}
