package com.nuvio.app.core.ui.appearance

import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

internal actual object PlatformAppearanceSupport {
    actual val supportsDynamicColor: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    @Composable
    actual fun isSystemReducedMotionEnabled(): Boolean {
        val context = LocalContext.current
        val readReducedMotion = {
            runCatching {
                val scale = Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                )
                scale == 0f
            }.getOrDefault(false)
        }
        var reducedMotion by remember(context) { mutableStateOf(readReducedMotion()) }
        DisposableEffect(context) {
            val resolver = context.contentResolver
            val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    reducedMotion = readReducedMotion()
                }
            }
            runCatching {
                resolver.registerContentObserver(uri, false, observer)
            }
            onDispose {
                runCatching {
                    resolver.unregisterContentObserver(observer)
                }
            }
        }
        return reducedMotion
    }

    @Composable
    actual fun dynamicColorScheme(darkTheme: Boolean): ColorScheme? {
        if (!supportsDynamicColor) return null
        val context = LocalContext.current
        return if (darkTheme) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
    }
}
