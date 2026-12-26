package com.nuvio.app.core.ui.appearance

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.nuvio.app.core.ui.ott.NavPlayOttExperience
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class NavPlayThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED_BLACK,
}

@Serializable
enum class NavPlayAccentPreset(
    val displayName: String,
    val primaryHex: String,
    val secondaryHex: String,
    val primaryColor: Color,
    val secondaryColor: Color,
) {
    ELECTRIC_VIOLET(
        displayName = "Electric Violet",
        primaryHex = "#9D4EDD",
        secondaryHex = "#38BDF8",
        primaryColor = Color(0xFF9D4EDD),
        secondaryColor = Color(0xFF38BDF8),
    ),
    ICY_BLUE(
        displayName = "Icy Blue",
        primaryHex = "#38BDF8",
        secondaryHex = "#818CF8",
        primaryColor = Color(0xFF38BDF8),
        secondaryColor = Color(0xFF818CF8),
    ),
    CYBER_INDIGO(
        displayName = "Cyber Indigo",
        primaryHex = "#6366F1",
        secondaryHex = "#00D4FF",
        primaryColor = Color(0xFF6366F1),
        secondaryColor = Color(0xFF00D4FF),
    ),
    CRIMSON(
        displayName = "Crimson Pulse",
        primaryHex = "#F43F5E",
        secondaryHex = "#FB7185",
        primaryColor = Color(0xFFF43F5E),
        secondaryColor = Color(0xFFFB7185),
    ),
    EMERALD(
        displayName = "Neon Emerald",
        primaryHex = "#10B981",
        secondaryHex = "#34D399",
        primaryColor = Color(0xFF10B981),
        secondaryColor = Color(0xFF34D399),
    ),
    GOLD(
        displayName = "Cinema Gold",
        primaryHex = "#F59E0B",
        secondaryHex = "#FDE047",
        primaryColor = Color(0xFFF59E0B),
        secondaryColor = Color(0xFFFDE047),
    ),
    ROSE_GOLD(
        displayName = "Rose Aurora",
        primaryHex = "#EC4899",
        secondaryHex = "#FDBA74",
        primaryColor = Color(0xFFEC4899),
        secondaryColor = Color(0xFFFDBA74),
    ),
    MONOCHROME(
        displayName = "Pure Silver",
        primaryHex = "#F1F5F9",
        secondaryHex = "#94A3B8",
        primaryColor = Color(0xFFF1F5F9),
        secondaryColor = Color(0xFF94A3B8),
    ),
    CUSTOM(
        displayName = "Custom",
        primaryHex = "#9D4EDD",
        secondaryHex = "#38BDF8",
        primaryColor = Color(0xFF9D4EDD),
        secondaryColor = Color(0xFF38BDF8),
    ),
}

@Serializable
enum class NavPlayPosterSize {
    SMALL,
    MEDIUM,
    LARGE,
}

@Serializable
enum class NavPlayPosterRatio {
    RATIO_2_3,
    RATIO_16_9,
    SQUARE,
}

@Serializable
enum class NavPlayRowDensity {
    COMPACT,
    STANDARD,
    SPACIOUS,
}

@Serializable
enum class NavPlayHomeLayout {
    HORIZONTAL_ROWS,
    GRID,
}

@Serializable
enum class NavPlayNavBarAppearance {
    LIQUID_GLASS,
    FLOATING_GLASS,
    COMPACT_PILL,
    CLASSIC_DOCK,
}

@Serializable
enum class NavPlayFontChoice {
    JETBRAINS_SANS,
    SYSTEM_SANS,
    SYSTEM_SERIF,
    MONOSPACE,
}

@Serializable
enum class NavPlayFontWeight {
    LIGHT,
    REGULAR,
    MEDIUM,
    BOLD,
}

@Serializable
enum class NavPlayPlayerLayout {
    MODERN_GLASS,
    COMPACT_MINIMAL,
    LEGACY,
}

@Serializable
enum class NavPlayButtonSize {
    SMALL,
    MEDIUM,
    LARGE,
}

@Serializable
enum class NavPlayLandingTab {
    HOME,
    SEARCH,
    LIVE,
    LIBRARY,
}

@Serializable
enum class NavPlayContentRegion(
    val displayName: String,
    val subtitle: String,
) {
    DEFAULT("Default", "Standard addon catalogs"),
    PAN_INDIAN("Pan-Indian", "Hindi, Telugu, Tamil, Kannada & Malayalam hits"),
    SOUTH_INDIAN("South Indian", "Telugu, Tamil, Malayalam & Kannada cinema"),
    TELUGU("Telugu (Orig + Dubbed)", "Telugu originals plus Telugu-dubbed Pan-Indian & global hits"),
    TAMIL("Tamil (Orig + Dubbed)", "Tamil originals and Tamil-dubbed releases"),
    HINDI("Hindi (Orig + Dubbed)", "Hindi originals and Hindi-dubbed blockbusters"),
    MALAYALAM("Malayalam", "Malayalam movies & series"),
    KANNADA("Kannada", "Kannada movies & series"),
    ANIME("Anime", "Japanese anime movies & series"),
    HOLLYWOOD_EN("Hollywood (English)", "Popular English movies & series"),
}

@Serializable
enum class NavPlayNavBarPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
}

@Serializable
enum class NavPlayDragMotionQuality(val label: String) {
    OFF("Off"),
    STANDARD("Standard"),
    COLOROS_FLUID("ColorOS Fluid"),
}

@Serializable
enum class NavPlayProfileCardEffect(
    val displayName: String,
    val subtitle: String,
) {
    NONE("None", "Clean glass card"),
    THOR("Thor Thunder", "Lightning storm backdrop"),
    SPIDERMAN("Spider-Man", "Animated lens & web backdrop"),
    CUSTOM("Custom", "Custom accent glow & gradient"),
}

@Serializable
enum class NavPlayProfileCardRatio(
    val displayName: String,
    val subtitle: String,
    val minHeightDp: Int,
    val aspectRatio: Float?,
) {
    COMPACT("Default", "Standard compact card (104dp)", 104, null),
    WIDE_16_9("16:9 Cinema", "Widescreen backdrop", 170, 16f / 9f),
    CARD_4_3("4:3 Balanced", "Taller character framing", 220, 4f / 3f),
    TALL_1_1("1:1 Square", "Full portrait showcase", 280, 1f),
}

@Serializable
enum class NavPlayHapticStrength(val label: String) {
    OFF("Off"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    STRONG("Strong"),
}

@Immutable
@Serializable
data class AppearanceSettings(
    // Theme
    val themeMode: NavPlayThemeMode = NavPlayThemeMode.AMOLED_BLACK,
    val ottExperience: NavPlayOttExperience = NavPlayOttExperience.NAVPLAY,
    val profileCardEffect: NavPlayProfileCardEffect = NavPlayProfileCardEffect.NONE,
    val profileCardRatio: NavPlayProfileCardRatio = NavPlayProfileCardRatio.COMPACT,
    val profileCardFocalY: Float = 0.15f,
    val profileCardFocalByEffect: Map<String, Float> = emptyMap(),
    val customProfileCardImageUri: String = "",

    // Background customization (Developer)
    val customBackgroundEnabled: Boolean = false,
    val customBackgroundHex: String = "#0B0E17",
    val customBackgroundImageUrl: String = "",
    val customBackgroundImageOpacity: Float = 0.35f,

    // Accent color
    val accentPreset: NavPlayAccentPreset = NavPlayAccentPreset.ICY_BLUE,
    val customAccentHex: String = "#9D4EDD",
    val customSecondaryAccentHex: String = "#38BDF8",
    val useDynamicColor: Boolean = false,

    // Liquid Glass customization
    val glassEnabled: Boolean = true,
    val glassBlurStrength: Float = 0.55f,
    val glassTintOpacity: Float = 0.22f,
    val glassBorderIntensity: Float = 0.65f,
    val glassSaturation: Float = 1.25f,
    val glassCornerRadiusDp: Int = 14,
    val reduceTransparency: Boolean = false,
    val subtleNoiseEnabled: Boolean = false,
    val posterMenuBlurEnabled: Boolean = true,
    val posterMenuBlurRadiusDp: Int = 36,
    val posterMenuDimOpacity: Float = 0.65f,
    val posterMenu3dSwipeEnabled: Boolean = true,
    val posterMenu3dTiltDegrees: Float = 24f,
    val liquidGlass: LiquidGlassSettings = LiquidGlassSettings.Default,

    // Animation & Motion
    val animationsEnabled: Boolean = true,
    val animationSpeed: Float = 1.0f,
    val fadeTransitions: Boolean = true,
    val slideTransitions: Boolean = true,
    val sharedElementTransitions: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val hapticStrength: NavPlayHapticStrength = NavPlayHapticStrength.MEDIUM,
    val respectReducedMotion: Boolean = true,

    // Layout
    val posterSize: NavPlayPosterSize = NavPlayPosterSize.MEDIUM,
    val posterRatio: NavPlayPosterRatio = NavPlayPosterRatio.RATIO_2_3,
    val cardRadiusDp: Int = 10,
    val homeRowDensity: NavPlayRowDensity = NavPlayRowDensity.STANDARD,
    val homeLayoutMode: NavPlayHomeLayout = NavPlayHomeLayout.HORIZONTAL_ROWS,
    val showRatings: Boolean = true,
    val showTitles: Boolean = true,
    val navBarAppearance: NavPlayNavBarAppearance = NavPlayNavBarAppearance.LIQUID_GLASS,
    val showNavBarLabels: Boolean = true,
    val navBarShowSearchTab: Boolean = true,
    val navBarShowDownloadsTab: Boolean = true,
    val navBarShowLiveTab: Boolean = true,
    val navBarShowLibraryTab: Boolean = true,
    val navBarHeightDp: Int = 68,
    val navBarCornerRadiusDp: Int = 34,
    val navBarWidthFraction: Float = 1.0f,
    val navBarPosition: NavPlayNavBarPosition = NavPlayNavBarPosition.BOTTOM,
    val navBarDynamicIslandEnabled: Boolean = false,
    val posterDepthEffectEnabled: Boolean = false,
    val posterDepthStrength: Float = 0.6f,
    val homePosterTransitionsEnabled: Boolean = true,
    val home3dScrollDepthEnabled: Boolean = true,
    val home3dScrollIntensity: Float = 0.75f,
    val homeHeroParallaxEnabled: Boolean = true,

    // Developer UI geometry & overrides
    val cardBorderWidthDp: Float = 0.75f,
    val cardElevationDp: Int = 4,
    val uiDensityScale: Float = 1.0f,
    val allowAccentOverrideInOtt: Boolean = false,
    val liveBlurEverywhereEnabled: Boolean = false,
    val playerControlsLiveBlurEnabled: Boolean = false,
    val playerControlsBlurRadiusDp: Int = 12,
    val dragMotionQuality: NavPlayDragMotionQuality = NavPlayDragMotionQuality.COLOROS_FLUID,

    // Typography
    val fontChoice: NavPlayFontChoice = NavPlayFontChoice.JETBRAINS_SANS,
    val textScale: Float = 1.0f,
    val fontWeightPreference: NavPlayFontWeight = NavPlayFontWeight.REGULAR,

    // Player appearance (visual only — never alters playback engine)
    val playerControlLayout: NavPlayPlayerLayout = NavPlayPlayerLayout.MODERN_GLASS,
    val playerButtonSize: NavPlayButtonSize = NavPlayButtonSize.MEDIUM,
    val playerGlassOpacity: Float = 0.62f,
    val playerGlassClarity: Float = 0.18f,
    val playerGlassRimIntensity: Float = 0.54f,
    val playerGlassDragIntensity: Float = 1.0f,
    val playerEdgeMarginDp: Int = 12,
    val playerShowSeekButtons: Boolean = true,
    val playerShowSpeedButton: Boolean = true,
    val playerShowLockButton: Boolean = true,
    val playerShowChapterMarks: Boolean = true,
    val playerShowOverlayMetadata: Boolean = true,

    // Home screen customization
    val defaultLandingTab: NavPlayLandingTab = NavPlayLandingTab.HOME,
    val contentRegion: NavPlayContentRegion = NavPlayContentRegion.PAN_INDIAN,
    val showHeroBanner: Boolean = true,
    val showContinueWatchingSection: Boolean = true,
    val homeSectionOrder: List<String> = emptyList(),
    val hiddenHomeSections: Set<String> = emptySet(),
    val homeSectionDensity: NavPlayRowDensity = NavPlayRowDensity.STANDARD,
) {
    fun resolvedProfileCardFocalY(effect: NavPlayProfileCardEffect = profileCardEffect): Float {
        profileCardFocalByEffect[effect.name]?.let { return it.coerceIn(0f, 1f) }
        return when (effect) {
            NavPlayProfileCardEffect.THOR -> profileCardFocalY.coerceIn(0f, 1f)
            NavPlayProfileCardEffect.SPIDERMAN -> 0.34f
            else -> 0.50f
        }
    }

    fun sanitized(): AppearanceSettings = copy(
        ottExperience = NavPlayOttExperience.NAVPLAY,
        customBackgroundHex = normalizeHexColorOrDefault(customBackgroundHex, "#0B0E17"),
        customBackgroundImageUrl = customBackgroundImageUrl.trim(),
        customBackgroundImageOpacity = customBackgroundImageOpacity.coerceIn(0.10f, 0.85f),
        customAccentHex = normalizeHexColorOrDefault(customAccentHex, "#9D4EDD"),
        customSecondaryAccentHex = normalizeHexColorOrDefault(customSecondaryAccentHex, "#38BDF8"),
        glassBlurStrength = glassBlurStrength.coerceIn(0f, 1f),
        glassTintOpacity = glassTintOpacity.coerceIn(0.10f, 0.95f),
        glassBorderIntensity = glassBorderIntensity.coerceIn(0f, 1f),
        glassSaturation = glassSaturation.coerceIn(0.5f, 2.0f),
        glassCornerRadiusDp = glassCornerRadiusDp.coerceIn(8, 32),
        liquidGlass = liquidGlass.sanitized(),
        animationSpeed = animationSpeed.coerceIn(0.5f, 2.0f),
        cardRadiusDp = cardRadiusDp.coerceIn(0, 34),
        navBarHeightDp = navBarHeightDp.coerceIn(48, 76),
        navBarCornerRadiusDp = navBarCornerRadiusDp.coerceIn(0, 36),
        navBarWidthFraction = navBarWidthFraction.coerceIn(0.72f, 1.0f),
        posterDepthStrength = posterDepthStrength.coerceIn(0f, 1f),
        home3dScrollIntensity = home3dScrollIntensity.coerceIn(0f, 1.5f),
        posterMenuDimOpacity = posterMenuDimOpacity.coerceIn(0.10f, 0.95f),
        posterMenu3dTiltDegrees = posterMenu3dTiltDegrees.coerceIn(8f, 40f),
        cardBorderWidthDp = cardBorderWidthDp.coerceIn(0f, 2.5f),
        cardElevationDp = cardElevationDp.coerceIn(0, 16),
        uiDensityScale = uiDensityScale.coerceIn(0.85f, 1.15f),
        playerControlsBlurRadiusDp = playerControlsBlurRadiusDp.coerceIn(4, 32),
        textScale = textScale.coerceIn(0.85f, 1.30f),
        playerGlassOpacity = playerGlassOpacity.coerceIn(0.15f, 0.95f),
        playerGlassClarity = playerGlassClarity.coerceIn(0.04f, 0.40f),
        playerGlassRimIntensity = playerGlassRimIntensity.coerceIn(0.15f, 0.90f),
        playerGlassDragIntensity = playerGlassDragIntensity.coerceIn(0.0f, 1.50f),
        playerEdgeMarginDp = playerEdgeMarginDp.coerceIn(6, 32),
        homeSectionOrder = homeSectionOrder.map(String::trim).filter(String::isNotEmpty).distinct(),
        hiddenHomeSections = hiddenHomeSections.map(String::trim).filter(String::isNotEmpty).toSet(),
    )

    fun resolvedPrimaryAccentColor(): Color =
        if (accentPreset == NavPlayAccentPreset.CUSTOM) {
            parseHexColorOrNull(customAccentHex) ?: accentPreset.primaryColor
        } else {
            accentPreset.primaryColor
        }

    fun resolvedSecondaryAccentColor(): Color =
        if (accentPreset == NavPlayAccentPreset.CUSTOM) {
            parseHexColorOrNull(customSecondaryAccentHex) ?: accentPreset.secondaryColor
        } else {
            accentPreset.secondaryColor
        }

    fun resolvedCustomBackgroundColor(): Color? =
        if (customBackgroundEnabled) parseHexColorOrNull(customBackgroundHex) else null

    companion object {
        val Default = AppearanceSettings()
    }
}

@Serializable
data class AppearanceBackupPayload(
    val app: String = "NavPlay",
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val settings: AppearanceSettings,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

private val appearanceBackupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

internal fun encodeAppearanceBackupJson(settings: AppearanceSettings): String =
    appearanceBackupJson.encodeToString(
        AppearanceBackupPayload(
            settings = settings.sanitized(),
        ),
    )

internal fun decodeAppearanceBackupJson(rawJson: String): Result<AppearanceSettings> = runCatching {
    val trimmed = rawJson.trim()
    require(trimmed.isNotEmpty()) { "Backup JSON is empty." }
    val payload = appearanceBackupJson.decodeFromString<AppearanceBackupPayload>(trimmed)
    require(payload.app.equals("NavPlay", ignoreCase = true)) {
        "Unsupported backup app identifier: ${payload.app}"
    }
    require(payload.schemaVersion in 1..AppearanceBackupPayload.CURRENT_SCHEMA_VERSION) {
        "Unsupported appearance backup schema version: ${payload.schemaVersion}"
    }
    payload.settings.sanitized()
}

internal fun parseHexColorOrNull(raw: String): Color? {
    val cleaned = raw.trim().removePrefix("#")
    val value = when (cleaned.length) {
        6 -> cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
        8 -> cleaned.toLongOrNull(16)
        else -> null
    } ?: return null
    return Color(value)
}

internal fun normalizeHexColorOrDefault(raw: String, fallback: String): String {
    val cleaned = raw.trim().removePrefix("#").uppercase()
    return when {
        cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' } -> "#$cleaned"
        cleaned.length == 8 && cleaned.all { it in '0'..'9' || it in 'A'..'F' } -> "#${cleaned.takeLast(6)}"
        else -> fallback
    }
}

internal fun Color.toHexRgbString(): String {
    val argb = (value shr 32).toLong() and 0xFFFFFFFFL
    val rgb = argb and 0xFFFFFFL
    return "#" + rgb.toString(16).uppercase().padStart(6, '0')
}
