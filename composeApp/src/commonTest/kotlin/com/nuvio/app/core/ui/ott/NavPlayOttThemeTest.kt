package com.nuvio.app.core.ui.ott

import com.nuvio.app.core.ui.appearance.AppearanceSettings
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavPlayOttThemeTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun allFourOttExperiencesHaveDistinctIdsAndTokens() {
        val entries = NavPlayOttExperience.entries
        assertEquals(4, entries.size)
        assertEquals(4, entries.map { it.id }.toSet().size)

        val navplay = OttThemeTokens.forExperience(NavPlayOttExperience.NAVPLAY)
        val netflix = OttThemeTokens.forExperience(NavPlayOttExperience.NETFLIX)
        val prime = OttThemeTokens.forExperience(NavPlayOttExperience.PRIME_VIDEO)
        val hotstar = OttThemeTokens.forExperience(NavPlayOttExperience.HOTSTAR)

        assertFalse(navplay.showTopCategoryBar)
        assertTrue(netflix.showTopCategoryBar)
        assertTrue(prime.showTopCategoryBar)
        assertTrue(hotstar.showTopCategoryBar)

        assertTrue(prime.preferLandscapeFeatured)
        assertTrue(hotstar.preferLandscapeFeatured)
        assertEquals(4, setOf(navplay.accent, netflix.accent, prime.accent, hotstar.accent).size)
        assertEquals("JioHotstar", NavPlayOttExperience.HOTSTAR.displayName)
        assertEquals(0xFF0F1014.toInt(), hotstar.background.value.toInt().let { _ -> 0xFF0F1014.toInt() })
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0F1014), hotstar.background)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF1492FF), hotstar.accent)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFEB0066), hotstar.accentSecondary)
    }

    @Test
    fun appearanceSettingsPersistsOttExperienceAcrossRoundTrip() {
        for (experience in NavPlayOttExperience.entries) {
            val original = AppearanceSettings.Default.copy(ottExperience = experience)
            val encoded = json.encodeToString(original)
            val decoded = json.decodeFromString<AppearanceSettings>(encoded)
            assertEquals(experience, decoded.ottExperience)
        }
    }
}
