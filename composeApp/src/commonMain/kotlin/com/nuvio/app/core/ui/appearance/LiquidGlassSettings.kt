package com.nuvio.app.core.ui.appearance

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

/**
 * Configuration model for the iOS 27-inspired Clear Optical Liquid Glass rendering engine
 * and the floating Liquid Glass navigation bar.
 *
 * All 0..1 normalized properties represent 0%..100% user adjustments.
 */
@Immutable
@Serializable
data class LiquidGlassSettings(
    val enabled: Boolean = true,
    // Global Glass Adjustments
    val glassStrength: Float = 0.80f,
    val transparency: Float = 0.70f,
    val refraction: Float = 0.80f,
    val edgeGlow: Float = 0.60f,
    val backgroundBlur: Float = 0.65f,
    val cornerRadius: Float = 0.85f,
    val animationIntensity: Float = 0.82f,
    val reflectionIntensity: Float = 0.80f,
    val bounceStrength: Float = 0.65f,
    val deformationStrength: Float = 0.72f,
    val dynamicEffectsEnabled: Boolean = true,
    val glassBordersEnabled: Boolean = true,
    val smoothAnimationsEnabled: Boolean = true,
    // Navbar-specific Customization
    val navbarGlassOpacity: Float = 0.66f,
    val activeLensIntensity: Float = 0.86f,
    val activeLensGlow: Float = 0.72f,
    val lensAnimationSpeed: Float = 0.68f,
    val lensMovementSmoothness: Float = 0.80f,
    val navbarHeightDp: Int = 68,
    val navbarCornerRadius: Float = 1.00f,
    val navbarAccentHex: String = "",
) {
    fun sanitized(): LiquidGlassSettings = copy(
        glassStrength = glassStrength.coerceIn(0f, 1f),
        transparency = transparency.coerceIn(0f, 1f),
        refraction = refraction.coerceIn(0f, 1f),
        edgeGlow = edgeGlow.coerceIn(0f, 1f),
        backgroundBlur = backgroundBlur.coerceIn(0f, 1f),
        cornerRadius = cornerRadius.coerceIn(0f, 1f),
        animationIntensity = animationIntensity.coerceIn(0f, 1f),
        reflectionIntensity = reflectionIntensity.coerceIn(0f, 1f),
        bounceStrength = bounceStrength.coerceIn(0f, 1f),
        deformationStrength = deformationStrength.coerceIn(0f, 1f),
        navbarGlassOpacity = navbarGlassOpacity.coerceIn(0f, 1f),
        activeLensIntensity = activeLensIntensity.coerceIn(0f, 1f),
        activeLensGlow = activeLensGlow.coerceIn(0f, 1f),
        lensAnimationSpeed = lensAnimationSpeed.coerceIn(0f, 1f),
        lensMovementSmoothness = lensMovementSmoothness.coerceIn(0f, 1f),
        navbarHeightDp = navbarHeightDp.coerceIn(48, 76),
        navbarCornerRadius = navbarCornerRadius.coerceIn(0f, 1f),
        navbarAccentHex = navbarAccentHex.trim().let { raw ->
            if (raw.isEmpty()) "" else normalizeHexColorOrDefault(raw, "")
        },
    )

    fun resolvedNavbarAccentColor(fallback: Color): Color =
        if (navbarAccentHex.isBlank()) {
            fallback
        } else {
            parseHexColorOrNull(navbarAccentHex) ?: fallback
        }

    fun resolvedGlobalCornerRadiusDp(minDp: Int = 6, maxDp: Int = 30): Int =
        (minDp + (maxDp - minDp) * cornerRadius.coerceIn(0f, 1f)).toInt()

    fun resolvedNavbarCornerRadiusDp(barHeightDp: Float): Float {
        val minDp = 10f
        val maxDp = (barHeightDp * 0.5f).coerceAtLeast(minDp)
        return minDp + (maxDp - minDp) * navbarCornerRadius.coerceIn(0f, 1f)
    }

    companion object {
        val Default = LiquidGlassSettings()
    }
}
