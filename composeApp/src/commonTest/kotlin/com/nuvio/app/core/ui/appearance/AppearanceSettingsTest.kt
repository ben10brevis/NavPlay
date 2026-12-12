package com.nuvio.app.core.ui.appearance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppearanceSettingsTest {
    @Test
    fun defaultsUseDarkObsidianAndElectricViolet() {
        val defaults = AppearanceSettings.Default
        assertEquals(NavPlayThemeMode.DARK, defaults.themeMode)
        assertEquals("#0B0E17", defaults.customBackgroundHex)
        assertEquals(NavPlayAccentPreset.ELECTRIC_VIOLET, defaults.accentPreset)
        assertTrue(defaults.glassEnabled)
        assertTrue(defaults.animationsEnabled)
        assertEquals(NavPlayContentRegion.PAN_INDIAN, defaults.contentRegion)
    }

    @Test
    fun backupRoundTripPreservesAndSanitizesSettings() {
        val custom = AppearanceSettings(
            themeMode = NavPlayThemeMode.DARK,
            accentPreset = NavPlayAccentPreset.CUSTOM,
            customAccentHex = "00d4ff",
            glassBlurStrength = 1.5f,
            glassTintOpacity = 0.75f,
            animationSpeed = 1.5f,
            posterSize = NavPlayPosterSize.LARGE,
            posterRatio = NavPlayPosterRatio.RATIO_16_9,
            cardRadiusDp = 18,
            textScale = 1.15f,
            playerGlassOpacity = 0.8f,
            contentRegion = NavPlayContentRegion.TELUGU,
            hiddenHomeSections = setOf("section_a"),
        )

        val json = encodeAppearanceBackupJson(custom)
        val decoded = decodeAppearanceBackupJson(json).getOrThrow()

        assertEquals(NavPlayThemeMode.DARK, decoded.themeMode)
        assertEquals("#00D4FF", decoded.customAccentHex)
        assertEquals(1.0f, decoded.glassBlurStrength)
        assertEquals(0.75f, decoded.glassTintOpacity)
        assertEquals(1.5f, decoded.animationSpeed)
        assertEquals(NavPlayPosterSize.LARGE, decoded.posterSize)
        assertEquals(NavPlayPosterRatio.RATIO_16_9, decoded.posterRatio)
        assertEquals(NavPlayContentRegion.TELUGU, decoded.contentRegion)
        assertEquals(18, decoded.cardRadiusDp)
        assertEquals(1.15f, decoded.textScale)
        assertEquals(setOf("section_a"), decoded.hiddenHomeSections)
    }

    @Test
    fun invalidBackupJsonFailsSafely() {
        assertTrue(decodeAppearanceBackupJson("").isFailure)
        assertTrue(decodeAppearanceBackupJson("{not json").isFailure)
        assertTrue(decodeAppearanceBackupJson("""{"app":"OtherApp","schemaVersion":1,"settings":{}}""").isFailure)
        assertTrue(decodeAppearanceBackupJson("""{"app":"NavPlay","schemaVersion":99,"settings":{}}""").isFailure)
    }

    @Test
    fun animationTokensRespectReducedMotionAndSpeed() {
        val normal = AnimationTokens.from(AppearanceSettings(animationSpeed = 2.0f), systemReducedMotion = false)
        assertTrue(normal.isMotionActive)
        assertEquals(80, normal.scaleMillis(160))

        val reduced = AnimationTokens.from(
            AppearanceSettings(respectReducedMotion = true, animationsEnabled = true),
            systemReducedMotion = true,
        )
        assertFalse(reduced.isMotionActive)
        assertEquals(0, reduced.scaleMillis(160))
    }

    @Test
    fun developerCustomizationFieldsClampAndRoundTrip() {
        val custom = AppearanceSettings(
            navBarShowSearchTab = false,
            navBarShowDownloadsTab = true,
            navBarShowLibraryTab = false,
            navBarHeightDp = 99,
            navBarCornerRadiusDp = -4,
            cardRadiusDp = 0,
            cardBorderWidthDp = 4.0f,
            cardElevationDp = 30,
            uiDensityScale = 1.5f,
            allowAccentOverrideInOtt = true,
        )

        val decoded = decodeAppearanceBackupJson(encodeAppearanceBackupJson(custom)).getOrThrow()
        assertFalse(decoded.navBarShowSearchTab)
        assertTrue(decoded.navBarShowDownloadsTab)
        assertFalse(decoded.navBarShowLibraryTab)
        assertEquals(76, decoded.navBarHeightDp)
        assertEquals(0, decoded.navBarCornerRadiusDp)
        assertEquals(0, decoded.cardRadiusDp)
        assertEquals(2.5f, decoded.cardBorderWidthDp)
        assertEquals(16, decoded.cardElevationDp)
        assertEquals(1.15f, decoded.uiDensityScale)
        assertTrue(decoded.allowAccentOverrideInOtt)
    }
}
