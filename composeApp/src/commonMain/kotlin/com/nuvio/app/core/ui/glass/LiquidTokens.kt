package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single source of truth for NavPlay's iOS 27 Liquid Glass visual, geometry,
 * color, chromatic rim, and spring-physics tokens.
 *
 * Matches the live navbar preview measurements (Main.dc.html) and the
 * iOS 27.3 visual language.
 */
@Immutable
object LiquidTokens {

    // -------------------------------------------------------------------------
    // Brand & Accent Colors
    // -------------------------------------------------------------------------
    object Colors {
        /** Primary active tab / selection / caret accent blue. */
        val AccentBlue = Color(0xFF2F9BFF)

        /** Accent gradient start (cyan). */
        val AccentCyan = Color(0xFF00C2FF)

        /** Accent gradient end (violet). */
        val AccentViolet = Color(0xFF7A3CFF)

        /** Ambient glow accents matching the preview artboards. */
        val AccentPink = Color(0xFFFF5F9E)
        val AccentMint = Color(0xFF00E5C3)
        val AccentAmber = Color(0xFFFFB347)

        /** Resting dark glass pill fill: rgba(38, 38, 42, 0.66). */
        val NavPillFill = Color(0xA826262A)

        /** Resting active tab inset capsule fill: rgba(0, 0, 0, 0.50). */
        val NavActiveCapsuleFill = Color(0x80000000)

        /** Active capsule hairline stroke: rgba(255, 255, 255, 0.06). */
        val NavActiveCapsuleBorder = Color(0x0FFFFFFF)

        /** Outer dark outline around magnified glass lens: rgba(0, 0, 0, 0.70). */
        val LensOutlineDark = Color(0xB3000000)

        /** Solid dark backing inside the lens when fallback draws. */
        val LensBodyDark = Color(0xFF1C1C1F)

        /** Chromatic rim colors around the optical lens. */
        val LensRimWhiteTop = Color(0x47FFFFFF)     // rgba(255,255,255,0.28)
        val LensRimBlueLeft = Color(0x8C46A0FF)     // rgba(70,160,255,0.55)
        val LensRimPinkRight = Color(0x73FF5082)    // rgba(255,80,130,0.45)
        val LensRimMintBottom = Color(0x4D6EFFBE)   // rgba(110,255,190,0.30)
        val LensTopGloss = Color(0x33FFFFFF)        // rgba(255,255,255,0.20)

        /** Standard dark glass card surface tint. */
        val DarkGlassSurface = Color(0xFF0C1018)
        val DarkGlassFill = Color(0x17FFFFFF)       // rgba(255,255,255,0.09)
        val DarkGlassRim = Color(0x2EFFFFFF)        // rgba(255,255,255,0.18)
        val DarkGlassInnerHighlight = Color(0x59FFFFFF) // rgba(255,255,255,0.35)

        /** Pastel-lavender glass light mode (iOS 27.3 light aesthetic). */
        val LavenderLightBackground = Color(0xFFF1EEF9)
        val LavenderLightSurface = Color(0xCCFAF8FF)
        val LavenderLightSurfaceVariant = Color(0xFFE7E1F6)
        val LavenderLightOutline = Color(0xFFD2C8EC)
        val LavenderLightGlassTint = Color(0xFFF8F5FF)
        val LavenderLightOnSurface = Color(0xFF171326)
        val LavenderLightOnSurfaceVariant = Color(0xFF5A5274)

        /** Inactive white icon/label on dark glass. */
        val InactiveTabLight = Color.White

        /** Primary cyan-to-violet gradient brush for active states, sliders, and touch waves. */
        val AccentGradient: Brush = Brush.horizontalGradient(
            listOf(AccentCyan, AccentViolet),
        )

        /** Subtle diagonal glass specular rim brush. */
        val GlassRimGradient: Brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    }

    // -------------------------------------------------------------------------
    // Continuous Corner Radii & Surface Geometry
    // -------------------------------------------------------------------------
    object Radii {
        val CardMin: Dp = 28.dp
        val CardHero: Dp = 34.dp
        val Sheet: Dp = 32.dp
        val Dialog: Dp = 28.dp
        val ContextMenu: Dp = 24.dp
        val SearchCapsule: Dp = 28.dp
        val NavPill: Dp = 34.dp
        val NavActiveCapsule: Dp = 26.dp
        val Chip: Dp = 18.dp
        val ButtonPill: Dp = 22.dp
    }

    // -------------------------------------------------------------------------
    // Floating Liquid Lens Navigation Bar (exact Main.dc.html measurements)
    // -------------------------------------------------------------------------
    object Navbar {
        val PillWidth: Dp = 266.dp
        val PillHeight: Dp = 68.dp
        val TabWidth: Dp = 64.dp
        val TabHeight: Dp = 52.dp
        val TabTopOffset: Dp = 8.dp
        val InnerHorizontalPadding: Dp = 5.dp
        val BottomMargin: Dp = 24.dp
        val SearchButtonSize: Dp = 68.dp
        val SearchGap: Dp = 10.dp

        /** Lens geometry during touch / drag. */
        val LensRestSize: Dp = 84.dp
        val LensStretchHeight: Dp = 76.dp
        val LensMagnification: Float = 1.30f
        val BarPressScale: Float = 1.05f
        val SearchPressScale: Float = 1.12f

        /** Blur & saturation values from preview CSS. */
        val BlurRadius: Dp = 24.dp
        const val Saturation: Float = 1.6f
        const val StretchSettleDelayMs: Long = 200L
        const val LensHideDelayMs: Long = 380L
    }

    // -------------------------------------------------------------------------
    // Spring Physics & Motion Curves
    // -------------------------------------------------------------------------
    object Motion {
        /** Touch press scale target (0.94 -> overshoot ~1.04 on release -> 1.0). */
        const val TouchPressScale: Float = 0.94f
        const val TouchWaveDurationMs: Int = 450

        /** Liquid touch spring: dampingRatio 0.55, stiffness 380. */
        fun touchScaleSpring(): SpringSpec<Float> = spring(
            dampingRatio = 0.55f,
            stiffness = 380f,
            visibilityThreshold = 0.001f,
        )

        /** Lens & navbar spring: dampingRatio 0.55, stiffness 300. */
        fun lensSpring(): SpringSpec<Float> = spring(
            dampingRatio = 0.55f,
            stiffness = 300f,
            visibilityThreshold = 0.001f,
        )

        /** Bouncy rubber-band overscroll return spring. */
        fun overscrollSpring(): SpringSpec<Float> = spring(
            dampingRatio = 0.62f,
            stiffness = 320f,
            visibilityThreshold = 0.5f,
        )

        /** Keyboard capsule expansion & bar hide spring. */
        fun keyboardSpring(): SpringSpec<Float> = spring(
            dampingRatio = 0.78f,
            stiffness = 380f,
            visibilityThreshold = 0.001f,
        )

        /** Minimum accessible touch target size. */
        val MinTouchTarget: Dp = 48.dp
    }
}
