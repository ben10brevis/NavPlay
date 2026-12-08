package com.nuvio.app.core.ui.appearance

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

internal actual object PlatformAppearanceSupport {
    actual val supportsDynamicColor: Boolean = false

    @Composable
    actual fun isSystemReducedMotionEnabled(): Boolean = false

    @Composable
    actual fun dynamicColorScheme(darkTheme: Boolean): ColorScheme? = null
}
