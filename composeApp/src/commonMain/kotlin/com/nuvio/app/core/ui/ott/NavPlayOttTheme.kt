package com.nuvio.app.core.ui.ott

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable

@Serializable
enum class NavPlayOttExperience(
    val id: String,
    val displayName: String,
    val description: String,
    val tagline: String,
) {
    NAVPLAY(
        id = "navplay",
        displayName = "Default — NavPlay",
        description = "Experience the original NavPlay interface.",
        tagline = "Liquid Glass • Electric Violet & Cyan",
    ),
    NETFLIX(
        id = "netflix",
        displayName = "Netflix",
        description = "A cinematic entertainment experience.",
        tagline = "Obsidian & Charcoal • Crimson Accent",
    ),
    PRIME_VIDEO(
        id = "prime_video",
        displayName = "Prime Video",
        description = "A premium streaming experience.",
        tagline = "Deep Navy • Prime Blue Highlights",
    ),
    HOTSTAR(
        id = "hotstar",
        displayName = "JioHotstar",
        description = "Cinematic #0F1014 dark UI with JioHotstar blue-magenta gradients.",
        tagline = "Obsidian #0F1014 • Blue & Magenta Gradient",
    ),
    LIQUID_GLASS(
        id = "liquid_glass",
        displayName = "Liquid Glass",
        description = "Apple-inspired translucent frosted glass with luminous refraction & depth.",
        tagline = "Frosted Glass • Refraction & Ambient Depth",
    ),
}

@Immutable
data class OttThemeTokens(
    val experience: NavPlayOttExperience,
    val background: Color,
    val surfaceElevated: Color,
    val surfaceCard: Color,
    val surfaceNav: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val focusRing: Color,
    val heroGradientBottom: Color,
    val cardCornerRadius: Dp,
    val buttonCornerRadius: Dp,
    val showTopCategoryBar: Boolean,
    val preferLandscapeFeatured: Boolean,
    val playerOverlayTint: Color,
    val playerScrubberColor: Color,
) {
    companion object {
        val NavPlay = OttThemeTokens(
            experience = NavPlayOttExperience.NAVPLAY,
            background = Color(0xFF000000),
            surfaceElevated = Color(0xFF10121C),
            surfaceCard = Color(0xFF161926),
            surfaceNav = Color(0xFF11131E),
            accent = Color(0xFF9D4EDD),
            accentSecondary = Color(0xFF38BDF8),
            onAccent = Color.White,
            textPrimary = Color(0xFFF5F7F8),
            textSecondary = Color(0xFFB7C0CE),
            textMuted = Color(0xFF7D8596),
            borderSubtle = Color.White.copy(alpha = 0.14f),
            focusRing = Color(0xFF38BDF8),
            heroGradientBottom = Color(0xFF000000),
            cardCornerRadius = 14.dp,
            buttonCornerRadius = 14.dp,
            showTopCategoryBar = false,
            preferLandscapeFeatured = false,
            playerOverlayTint = Color(0xFF0B0D16).copy(alpha = 0.72f),
            playerScrubberColor = Color(0xFF9D4EDD),
        )

        val Netflix = OttThemeTokens(
            experience = NavPlayOttExperience.NETFLIX,
            background = Color(0xFF000000),
            surfaceElevated = Color(0xFF141414),
            surfaceCard = Color(0xFF1C1C1C),
            surfaceNav = Color(0xFF0A0A0A),
            accent = Color(0xFFE50914),
            accentSecondary = Color(0xFFB20710),
            onAccent = Color.White,
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFD2D2D2),
            textMuted = Color(0xFF8C8C8C),
            borderSubtle = Color.White.copy(alpha = 0.10f),
            focusRing = Color(0xFFFFFFFF),
            heroGradientBottom = Color(0xFF000000),
            cardCornerRadius = 6.dp,
            buttonCornerRadius = 6.dp,
            showTopCategoryBar = true,
            preferLandscapeFeatured = false,
            playerOverlayTint = Color(0xFF0D0D0D).copy(alpha = 0.78f),
            playerScrubberColor = Color(0xFFE50914),
        )

        val PrimeVideo = OttThemeTokens(
            experience = NavPlayOttExperience.PRIME_VIDEO,
            background = Color(0xFF0F171E),
            surfaceElevated = Color(0xFF19232D),
            surfaceCard = Color(0xFF1F2B38),
            surfaceNav = Color(0xFF0C1218),
            accent = Color(0xFF00A8E1),
            accentSecondary = Color(0xFF79D2F2),
            onAccent = Color(0xFF061018),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFC5D0DA),
            textMuted = Color(0xFF8197A4),
            borderSubtle = Color(0xFF00A8E1).copy(alpha = 0.22f),
            focusRing = Color(0xFF00A8E1),
            heroGradientBottom = Color(0xFF0F171E),
            cardCornerRadius = 10.dp,
            buttonCornerRadius = 8.dp,
            showTopCategoryBar = true,
            preferLandscapeFeatured = true,
            playerOverlayTint = Color(0xFF0B1219).copy(alpha = 0.80f),
            playerScrubberColor = Color(0xFF00A8E1),
        )

        val Hotstar = OttThemeTokens(
            experience = NavPlayOttExperience.HOTSTAR,
            background = Color(0xFF0F1014),
            surfaceElevated = Color(0xFF16181F),
            surfaceCard = Color(0xFF1A1A2E),
            surfaceNav = Color(0xFF0A0B0F),
            accent = Color(0xFF1492FF),
            accentSecondary = Color(0xFFEB0066),
            onAccent = Color.White,
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFE1E6F0),
            textMuted = Color(0xFFA1A1AA),
            borderSubtle = Color.White.copy(alpha = 0.08f),
            focusRing = Color(0xFF1492FF),
            heroGradientBottom = Color(0xFF0F1014),
            cardCornerRadius = 8.dp,
            buttonCornerRadius = 8.dp,
            showTopCategoryBar = true,
            preferLandscapeFeatured = true,
            playerOverlayTint = Color(0xFF0F1014).copy(alpha = 0.86f),
            playerScrubberColor = Color(0xFF1492FF),
        )

        val LiquidGlass = OttThemeTokens(
            experience = NavPlayOttExperience.LIQUID_GLASS,
            background = Color(0xFF05070D),
            surfaceElevated = Color(0xFF0E1424),
            surfaceCard = Color(0xFF131B2E),
            surfaceNav = Color(0xFF0A0F1C),
            accent = Color(0xFF60A5FA),
            accentSecondary = Color(0xFFA78BFA),
            onAccent = Color.White,
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFCBD5E1),
            textMuted = Color(0xFF8896AA),
            borderSubtle = Color.White.copy(alpha = 0.24f),
            focusRing = Color(0xFF60A5FA),
            heroGradientBottom = Color(0xFF05070D),
            cardCornerRadius = 20.dp,
            buttonCornerRadius = 20.dp,
            showTopCategoryBar = true,
            preferLandscapeFeatured = false,
            playerOverlayTint = Color(0xFF080C18).copy(alpha = 0.56f),
            playerScrubberColor = Color(0xFF60A5FA),
        )

        fun forExperience(experience: NavPlayOttExperience): OttThemeTokens = when (experience) {
            NavPlayOttExperience.NAVPLAY -> NavPlay
            NavPlayOttExperience.NETFLIX -> Netflix
            NavPlayOttExperience.PRIME_VIDEO -> PrimeVideo
            NavPlayOttExperience.HOTSTAR -> Hotstar
            NavPlayOttExperience.LIQUID_GLASS -> LiquidGlass
        }
    }
}

val LocalOttExperience = staticCompositionLocalOf { NavPlayOttExperience.NAVPLAY }
val LocalOttThemeTokens = staticCompositionLocalOf { OttThemeTokens.NavPlay }
