package com.nuvio.app.core.ui.ott

import com.nuvio.app.core.ui.appearance.AppearanceSettings
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class NavPlayOttThemeTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun onlyDefaultNavPlayThemeRemains() {
        val entries = NavPlayOttExperience.entries
        assertEquals(1, entries.size)
        assertEquals(NavPlayOttExperience.NAVPLAY, entries.single())

        val navplay = OttThemeTokens.forExperience(NavPlayOttExperience.NAVPLAY)
        assertFalse(navplay.showTopCategoryBar)
        assertFalse(navplay.preferLandscapeFeatured)
    }

    @Test
    fun appearanceSettingsPersistsAndMigratesLegacyOttExperiencesToNavPlay() {
        val encoded = json.encodeToString(AppearanceSettings.Default)
        val decoded = json.decodeFromString<AppearanceSettings>(encoded)
        assertEquals(NavPlayOttExperience.NAVPLAY, decoded.ottExperience)

        for (legacyName in listOf("NETFLIX", "PRIME_VIDEO", "HOTSTAR", "LIQUID_GLASS")) {
            val legacyJson = encoded.replace("\"NAVPLAY\"", "\"$legacyName\"")
            val migrated = json.decodeFromString<AppearanceSettings>(legacyJson)
            assertEquals(NavPlayOttExperience.NAVPLAY, migrated.ottExperience)
        }
    }
}
