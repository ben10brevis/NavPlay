package com.nuvio.app.core.ui.appearance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiquidGlassSettingsTest {
    @Test
    fun defaultsMatchSpecValues() {
        val lg = LiquidGlassSettings.Default
        assertTrue(lg.enabled)
        assertEquals(0.70f, lg.glassStrength)
        assertEquals(0.80f, lg.transparency)
        assertEquals(0.60f, lg.refraction)
        assertEquals(0.65f, lg.edgeGlow)
        assertEquals(0.00f, lg.backgroundBlur)
        assertEquals(0.65f, lg.cornerRadius)
        assertEquals(0.70f, lg.animationIntensity)
        assertEquals(0.75f, lg.navbarGlassOpacity)
        assertEquals(0.75f, lg.activeLensIntensity)
        assertEquals(0.55f, lg.activeLensGlow)
        assertEquals(0.65f, lg.lensAnimationSpeed)
        assertEquals(0.80f, lg.lensMovementSmoothness)
    }

    @Test
    fun sanitizationClampsRangesAndNormalizesHex() {
        val dirty = LiquidGlassSettings(
            enabled = false,
            glassStrength = 1.5f,
            transparency = -0.2f,
            refraction = 2.0f,
            edgeGlow = -1.0f,
            backgroundBlur = 1.2f,
            cornerRadius = -0.4f,
            animationIntensity = 1.8f,
            navbarGlassOpacity = -0.5f,
            activeLensIntensity = 1.3f,
            activeLensGlow = -0.1f,
            lensAnimationSpeed = 2.5f,
            lensMovementSmoothness = -0.3f,
            navbarHeightDp = 30,
            navbarCornerRadius = 1.4f,
            navbarAccentHex = "38bdf8",
        )
        val clean = dirty.sanitized()
        assertFalse(clean.enabled)
        assertEquals(1.0f, clean.glassStrength)
        assertEquals(0.0f, clean.transparency)
        assertEquals(1.0f, clean.refraction)
        assertEquals(0.0f, clean.edgeGlow)
        assertEquals(1.0f, clean.backgroundBlur)
        assertEquals(0.0f, clean.cornerRadius)
        assertEquals(1.0f, clean.animationIntensity)
        assertEquals(0.0f, clean.navbarGlassOpacity)
        assertEquals(1.0f, clean.activeLensIntensity)
        assertEquals(0.0f, clean.activeLensGlow)
        assertEquals(1.0f, clean.lensAnimationSpeed)
        assertEquals(0.0f, clean.lensMovementSmoothness)
        assertEquals(48, clean.navbarHeightDp)
        assertEquals(1.0f, clean.navbarCornerRadius)
        assertEquals("#38BDF8", clean.navbarAccentHex)
    }

    @Test
    fun backupRoundTripPreservesLiquidGlassSettings() {
        val custom = AppearanceSettings(
            themeMode = NavPlayThemeMode.AMOLED_BLACK,
            accentPreset = NavPlayAccentPreset.ICY_BLUE,
            liquidGlass = LiquidGlassSettings(
                enabled = true,
                glassStrength = 0.85f,
                transparency = 0.62f,
                refraction = 0.45f,
                edgeGlow = 0.90f,
                backgroundBlur = 0.25f,
                cornerRadius = 0.50f,
                animationIntensity = 0.80f,
                navbarGlassOpacity = 0.55f,
                activeLensIntensity = 0.90f,
                activeLensGlow = 0.70f,
                lensAnimationSpeed = 0.75f,
                lensMovementSmoothness = 0.85f,
                navbarHeightDp = 68,
                navbarCornerRadius = 0.80f,
                navbarAccentHex = "#F59E0B",
            ),
        )
        val decoded = decodeAppearanceBackupJson(encodeAppearanceBackupJson(custom)).getOrThrow()
        assertEquals(custom.liquidGlass, decoded.liquidGlass)
    }

    @Test
    fun resetLiquidGlassOnlyPreservesUnrelatedSettings() {
        AppearanceSettingsRepository.clearLocalState()
        AppearanceSettingsRepository.update {
            it.copy(
                themeMode = NavPlayThemeMode.AMOLED_BLACK,
                accentPreset = NavPlayAccentPreset.CRIMSON,
                posterSize = NavPlayPosterSize.LARGE,
                contentRegion = NavPlayContentRegion.TELUGU,
            )
        }
        AppearanceSettingsRepository.updateLiquidGlass {
            it.copy(
                enabled = false,
                backgroundBlur = 0.65f,
                navbarHeightDp = 72,
            )
        }
        AppearanceSettingsRepository.resetLiquidGlassOnly()
        val after = AppearanceSettingsRepository.settings.value
        assertEquals(LiquidGlassSettings.Default, after.liquidGlass)
        assertEquals(NavPlayThemeMode.AMOLED_BLACK, after.themeMode)
        assertEquals(NavPlayAccentPreset.CRIMSON, after.accentPreset)
        assertEquals(NavPlayPosterSize.LARGE, after.posterSize)
        assertEquals(NavPlayContentRegion.TELUGU, after.contentRegion)
        AppearanceSettingsRepository.clearLocalState()
    }
}
