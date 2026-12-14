package com.nuvio.app.core.ui.ott

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = NavPlayOttExperienceSerializer::class)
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
}

internal object NavPlayOttExperienceSerializer : KSerializer<NavPlayOttExperience> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("NavPlayOttExperience", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: NavPlayOttExperience) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): NavPlayOttExperience {
        // Safely migrate any legacy theme value (Netflix, Prime, Hotstar, Liquid Glass) to NAVPLAY.
        runCatching { decoder.decodeString() }
        return NavPlayOttExperience.NAVPLAY
    }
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

        fun forExperience(experience: NavPlayOttExperience): OttThemeTokens = NavPlay
    }
}

val LocalOttExperience = staticCompositionLocalOf { NavPlayOttExperience.NAVPLAY }
val LocalOttThemeTokens = staticCompositionLocalOf { OttThemeTokens.NavPlay }
