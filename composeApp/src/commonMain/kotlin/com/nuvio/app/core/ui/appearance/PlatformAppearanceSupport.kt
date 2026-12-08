package com.nuvio.app.core.ui.appearance

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

internal expect object PlatformAppearanceSupport {
    val supportsDynamicColor: Boolean

    @Composable
    fun isSystemReducedMotionEnabled(): Boolean

    @Composable
    fun dynamicColorScheme(darkTheme: Boolean): ColorScheme?
}
