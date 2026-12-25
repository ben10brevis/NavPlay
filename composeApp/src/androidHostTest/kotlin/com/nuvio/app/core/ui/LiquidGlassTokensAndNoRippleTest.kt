package com.nuvio.app.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.AppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayThemeMode
import com.nuvio.app.core.ui.glass.LiquidTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiquidGlassTokensAndNoRippleTest {

    @Test
    fun navbarTokensMatchPreviewSpec() {
        assertEquals(266.dp, LiquidTokens.Navbar.PillWidth)
        assertEquals(68.dp, LiquidTokens.Navbar.PillHeight)
        assertEquals(64.dp, LiquidTokens.Navbar.TabWidth)
        assertEquals(52.dp, LiquidTokens.Navbar.TabHeight)
        assertEquals(5.dp, LiquidTokens.Navbar.InnerHorizontalPadding)
        assertEquals(68.dp, LiquidTokens.Navbar.SearchButtonSize)
        assertEquals(84.dp, LiquidTokens.Navbar.LensRestSize)
        assertEquals(76.dp, LiquidTokens.Navbar.LensStretchHeight)
        assertEquals(1.30f, LiquidTokens.Navbar.LensMagnification, 0.001f)
        assertEquals(1.05f, LiquidTokens.Navbar.BarPressScale, 0.001f)
        assertEquals(1.12f, LiquidTokens.Navbar.SearchPressScale, 0.001f)
        assertEquals(Color(0xFF2F9BFF), LiquidTokens.Colors.AccentBlue)
        assertEquals(Color(0xFF00C2FF), LiquidTokens.Colors.AccentCyan)
        assertEquals(Color(0xFF7A3CFF), LiquidTokens.Colors.AccentViolet)
    }

    @Test
    fun amoledBlackIsDefaultThemeMode() {
        val defaults = AppearanceSettings()
        assertEquals(NavPlayThemeMode.AMOLED_BLACK, defaults.themeMode)
        assertFalse(defaults.navBarDynamicIslandEnabled)
        assertEquals(68, defaults.navBarHeightDp)
        assertEquals(34, defaults.navBarCornerRadiusDp)
    }

    @Test
    fun noMaterialRippleRemainsInCommonMain() {
        val candidates = listOf(
            File("src/commonMain/kotlin"),
            File("composeApp/src/commonMain/kotlin"),
        )
        val root = candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate commonMain/kotlin from ${File(".").absolutePath}")

        val forbidden = Regex("""\b(ripple|rememberRipple)\s*\(""")
        val offenders = mutableListOf<String>()

        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("//") && !trimmed.startsWith("*") && forbidden.containsMatchIn(line)) {
                        offenders += "${file.path}:${idx + 1}: $trimmed"
                    }
                }
            }

        assertTrue(
            "Found forbidden Material ripple usages (use Modifier.liquidTouch instead):\n${offenders.joinToString("\n")}",
            offenders.isEmpty(),
        )
    }

    @Test
    fun noRawClickableRemainsOutsideLiquidTouch() {
        val candidates = listOf(
            File("src/commonMain/kotlin"),
            File("composeApp/src/commonMain/kotlin"),
        )
        val root = candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate commonMain/kotlin from ${File(".").absolutePath}")

        val forbidden = Regex("""\.(combinedClickable|clickable)\b""")
        val offenders = mutableListOf<String>()

        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "LiquidTouch.kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("//") &&
                        !trimmed.startsWith("*") &&
                        !trimmed.startsWith("import ") &&
                        forbidden.containsMatchIn(line)
                    ) {
                        offenders += "${file.path}:${idx + 1}: $trimmed"
                    }
                }
            }

        assertTrue(
            "Found raw clickable/combinedClickable usages (use Modifier.liquidTouch instead):\n${offenders.joinToString("\n")}",
            offenders.isEmpty(),
        )
    }
}
