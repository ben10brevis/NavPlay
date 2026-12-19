package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable

/**
 * Shared spring physics and optical-lighting constants for NavPlay's unified
 * Clear Liquid Glass system.
 *
 * Adapted from https://github.com/bilalgursen/liquid-glass
 * MIT License — Copyright (c) 2026 Bilal Abdullah Gürşen
 */
object LiquidGlassPhysics {

    /** Angular frequency (`omega`, rad/s) and damping ratio (`zeta`) pair. */
    @Immutable
    data class SpringConfig(val omega: Float, val zeta: Float) {
        fun toFloatSpec(
            intensity: Float = 1f,
            bounce: Float = 0.65f,
            visibilityThreshold: Float = 0.001f,
        ): SpringSpec<Float> {
            val scale = (0.55f + 0.45f * intensity.coerceIn(0f, 1f))
            val effectiveOmega = omega * scale
            // Higher bounceStrength lowers dampingRatio slightly for livelier gel overshoot
            val bounceAdjust = (bounce.coerceIn(0f, 1f) - 0.5f) * 0.28f
            val effectiveZeta = (zeta - bounceAdjust).coerceIn(0.28f, 1f)
            return spring(
                stiffness = effectiveOmega * effectiveOmega,
                dampingRatio = effectiveZeta,
                visibilityThreshold = visibilityThreshold,
            )
        }
    }

    /** Springs tuned to match bilalgursen/liquid-glass `SPRINGS`. */
    object Springs {
        val Press = SpringConfig(omega = 16f, zeta = 0.60f)
        val HoverX = SpringConfig(omega = 17f, zeta = 0.42f)
        val HoverY = SpringConfig(omega = 12f, zeta = 0.34f)
        val DropletOut = SpringConfig(omega = 5f, zeta = 0.72f)
        val DropletIn = SpringConfig(omega = 13f, zeta = 0.70f)
        val Slide = SpringConfig(omega = 14f, zeta = 0.75f)
        val Drag = SpringConfig(omega = 40f, zeta = 0.999f)
        val Expand = SpringConfig(omega = 15f, zeta = 0.78f)
        val Dismiss = SpringConfig(omega = 18f, zeta = 0.88f)
    }

    /** Press-origin internal glass light (`LIGHT`). */
    object Light {
        const val StrengthLight = 0.30f
        const val StrengthDark = 0.16f
        const val SizeFactor = 0.90f
        const val SizeMinPx = 36f
        const val SizeMaxPx = 180f
        const val RiseSeconds = 0.24f
        const val FadeSeconds = 0.42f
    }

    /** Interactive flash / selection glow (`GLOW`). */
    object Glow {
        const val SelectAmount = 0.45f
        const val ReachFactor = 1.65f
        const val HaloAmount = 0.35f
        const val BriefHoldSeconds = 0.05f
    }

    /** Rubber-band pull & stretch parameters (`PULL`). */
    object Pull {
        const val SmallUntilDp = 72f
        const val SmallReachDp = 4f
        const val ReachDp = 3f
        const val ReachMaxDp = 10f
        const val Resistance = 0.55f
        const val StretchFactor = 0.50f
        const val SmallStretchMax = 0.20f
        const val StretchMax = 0.12f
    }

    /** Lens travel swell ratios (`GlassLens`: width +12%, height +35% peak). */
    object Lens {
        const val TravelWidthSwell = 0.12f
        const val TravelHeightSwell = 0.35f
    }
}
