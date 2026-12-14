package com.nuvio.app.core.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FloatingNavigationBarTransitionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun scrollStateRespondsImmediatelyOnDirectionChange() {
        val state = NuvioNavBarScrollState()
        // Scrolling up while already expanded must not bank positive delta that delays downward collapse
        state.nestedScrollConnection.onPreScroll(Offset(0f, 120f), NestedScrollSource.UserInput)
        assertEquals(1f, state.labelVisibility)

        state.nestedScrollConnection.onPreScroll(Offset(0f, -36f), NestedScrollSource.UserInput)
        assertEquals(0f, state.labelVisibility)

        // Scrolling down while already collapsed must not bank negative delta that delays upward expand
        state.nestedScrollConnection.onPreScroll(Offset(0f, -120f), NestedScrollSource.UserInput)
        assertEquals(0f, state.labelVisibility)

        state.nestedScrollConnection.onPreScroll(Offset(0f, 36f), NestedScrollSource.UserInput)
        assertEquals(1f, state.labelVisibility)
    }

    @Test
    fun dynamicIslandFloatingBarTransitionsSmoothlyInLtrAndRtl() {
        val scrollState = NuvioNavBarScrollState()
        val direction = mutableStateOf(LayoutDirection.Ltr)
        val items = listOf(
            FloatingNavigationItem(label = "Home", selected = true, onClick = {}, icon = Icons.Filled.Home),
            FloatingNavigationItem(label = "Library", selected = false, onClick = {}, icon = Icons.Rounded.Bookmarks),
            FloatingNavigationItem(label = "Search", selected = false, onClick = {}, icon = Icons.Rounded.Search, isSearch = true),
        )

        compose.setContent {
            val hazeState = rememberHazeState()
            CompositionLocalProvider(
                LocalDensity provides Density(2f),
                LocalLayoutDirection provides direction.value,
            ) {
                NuvioTheme {
                    Box(Modifier.fillMaxSize()) {
                        FloatingNavigationBar(
                            items = items,
                            scrollState = scrollState,
                            hazeState = hazeState,
                        )
                    }
                }
            }
        }

        compose.waitForIdle()
        compose.onNodeWithContentDescription("Home").assertExists()
        compose.onNodeWithContentDescription("Search").assertExists()

        // Collapse and let spring settle cleanly
        compose.runOnIdle { scrollState.collapse() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Home").assertExists()
        compose.onNodeWithContentDescription("Search").assertExists()

        // Switch to RTL and re-expand
        compose.runOnIdle {
            direction.value = LayoutDirection.Rtl
            scrollState.expand()
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Home").assertExists()
        compose.onNodeWithContentDescription("Search").assertExists()
    }
}
