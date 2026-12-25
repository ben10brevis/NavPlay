package com.nuvio.app.core.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.nuvio.app.core.ui.appearance.AppearanceSettings
import com.nuvio.app.core.ui.appearance.LiquidGlassSettings
import com.nuvio.app.core.ui.glass.LiquidGlassSlider
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiquidGlassNavbarUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun floatingNavbarPreservesAllDestinationsAndNavigatesWhenGlassEnabledAndDisabled() {
        var selectedIndex by mutableIntStateOf(0)
        var glassEnabled by mutableStateOf(true)
        val labels = listOf("Home", "Search", "Library", "Downloads", "Live", "Profile")
        val icons = listOf(
            Icons.Filled.Home,
            Icons.Rounded.Search,
            Icons.Rounded.Bookmarks,
            Icons.Rounded.Download,
            Icons.Rounded.LiveTv,
            Icons.Filled.Person,
        )

        compose.setContent {
            val hazeState = rememberHazeState()
            val appearance = AppearanceSettings(
                glassEnabled = glassEnabled,
                liquidGlass = LiquidGlassSettings(enabled = glassEnabled),
            )
            val items = labels.mapIndexed { index, label ->
                FloatingNavigationItem(
                    label = label,
                    selected = selectedIndex == index,
                    onClick = { selectedIndex = index },
                    icon = icons[index],
                    isSearch = label == "Search",
                )
            }
            NuvioTheme(appearance = appearance) {
                Box(Modifier.fillMaxSize()) {
                    FloatingNavigationBar(
                        items = items,
                        hazeState = hazeState,
                    )
                }
            }
        }

        compose.waitForIdle()
        labels.forEach { label ->
            compose.onNodeWithContentDescription(label).assertExists()
        }
        compose.onNodeWithContentDescription("Home").assertIsSelected()

        // Tap each destination and verify state updates
        for (idx in 1 until labels.size) {
            compose.onNodeWithContentDescription(labels[idx]).performClick()
            compose.waitForIdle()
            assertEquals(idx, selectedIndex)
            compose.onNodeWithContentDescription(labels[idx]).assertIsSelected()
        }

        // Disable Liquid Glass master toggle and ensure fallback still preserves navigation
        compose.runOnIdle { glassEnabled = false }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.waitForIdle()
        assertEquals(1, selectedIndex)
        compose.onNodeWithContentDescription("Search").assertIsSelected()
    }

    @Test
    fun dynamicIslandNavbarHandlesMiddleSearchTabWithoutShiftingLensSelection() {
        var selectedIndex by mutableIntStateOf(0)
        val labels = listOf("Home", "Search", "Cricket", "Downloads", "My Space")
        val icons = listOf(
            Icons.Filled.Home,
            Icons.Rounded.Search,
            Icons.Rounded.LiveTv,
            Icons.Rounded.Download,
            Icons.Filled.Person,
        )

        compose.setContent {
            val hazeState = rememberHazeState()
            val appearance = AppearanceSettings(
                glassEnabled = true,
                navBarDynamicIslandEnabled = true,
                liquidGlass = LiquidGlassSettings(
                    enabled = true,
                    glassStrength = 0f,
                    navbarGlassOpacity = 0f,
                    edgeGlow = 0f,
                ),
            )
            val items = labels.mapIndexed { index, label ->
                FloatingNavigationItem(
                    label = label,
                    selected = selectedIndex == index,
                    onClick = { selectedIndex = index },
                    icon = icons[index],
                    isSearch = label == "Search",
                )
            }
            NuvioTheme(appearance = appearance) {
                Box(Modifier.fillMaxSize()) {
                    FloatingNavigationBar(
                        items = items,
                        hazeState = hazeState,
                    )
                }
            }
        }

        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cricket").performClick()
        compose.waitForIdle()
        assertEquals(2, selectedIndex)
        compose.onNodeWithContentDescription("Cricket").assertIsSelected()

        compose.onNodeWithContentDescription("Downloads").performClick()
        compose.waitForIdle()
        assertEquals(3, selectedIndex)
        compose.onNodeWithContentDescription("Downloads").assertIsSelected()

        compose.onNodeWithContentDescription("Search").performClick()
        compose.waitForIdle()
        assertEquals(1, selectedIndex)
        compose.onNodeWithContentDescription("Search").assertIsSelected()
    }

    @Test
    fun liquidGlassSliderRendersLabelAndValue() {
        var sliderVal by mutableStateOf(0.70f)
        compose.setContent {
            NuvioTheme {
                LiquidGlassSlider(
                    label = "Glass Strength",
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Glass Strength: 70%").assertExists()
    }
}
