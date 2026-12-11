package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.nuvio.app.core.storage.DesktopStorageSupport
import com.nuvio.app.features.profiles.ProfileRepository
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

private const val THEME_STORE = "nuvio_theme_settings"
private const val SENTRY_STORE = "nuvio_sentry_settings"
private val themeJson = Json { ignoreUnknownKeys = true }

internal actual object ThemeSettingsStorage {
    actual fun loadSelectedTheme(profileId: Int): String? =
        DesktopStorageSupport.getString(THEME_STORE, "selected_theme_p$profileId")
            ?: DesktopStorageSupport.getString(THEME_STORE, "selected_theme")

    actual fun saveSelectedTheme(themeName: String) {
        val pid = ProfileRepository.activeProfileId
        DesktopStorageSupport.putString(THEME_STORE, "selected_theme_p$pid", themeName)
        DesktopStorageSupport.putString(THEME_STORE, "selected_theme", themeName)
    }

    actual fun loadCustomThemeColors(profileId: Int): String? =
        DesktopStorageSupport.getString(THEME_STORE, "custom_colors_p$profileId")

    actual fun saveCustomThemeColors(colors: String) {
        val pid = ProfileRepository.activeProfileId
        DesktopStorageSupport.putString(THEME_STORE, "custom_colors_p$pid", colors)
    }

    actual fun loadAmoledEnabled(): Boolean? =
        DesktopStorageSupport.getString(THEME_STORE, "amoled")?.toBooleanStrictOrNull()

    actual fun saveAmoledEnabled(enabled: Boolean) =
        DesktopStorageSupport.putBoolean(THEME_STORE, "amoled", enabled)

    actual fun loadLiquidGlassNativeTabBarEnabled(): Boolean? = false
    actual fun saveLiquidGlassNativeTabBarEnabled(enabled: Boolean) = Unit

    actual fun loadSelectedAppLanguage(): String? =
        DesktopStorageSupport.getString(THEME_STORE, "app_language")

    actual fun saveSelectedAppLanguage(languageCode: String) =
        DesktopStorageSupport.putString(THEME_STORE, "app_language", languageCode)

    actual fun applySelectedAppLanguage(languageCode: String) {
        if (languageCode.isNotBlank()) {
            runCatching { Locale.setDefault(Locale.forLanguageTag(languageCode)) }
        }
    }

    actual fun loadNavBarStyle(): String? =
        DesktopStorageSupport.getString(THEME_STORE, "nav_bar_style")

    actual fun saveNavBarStyle(styleKey: String) =
        DesktopStorageSupport.putString(THEME_STORE, "nav_bar_style", styleKey)

    actual fun loadNavBarGlowEnabled(): Boolean? =
        DesktopStorageSupport.getString(THEME_STORE, "nav_bar_glow")?.toBooleanStrictOrNull()

    actual fun saveNavBarGlowEnabled(enabled: Boolean) =
        DesktopStorageSupport.putBoolean(THEME_STORE, "nav_bar_glow", enabled)

    actual fun exportToSyncPayload(): JsonObject = buildJsonObject {
        loadSelectedTheme()?.let { put("selectedTheme", JsonPrimitive(it)) }
        loadCustomThemeColors()?.let { put("customThemeColors", JsonPrimitive(it)) }
        loadAmoledEnabled()?.let { put("amoledEnabled", JsonPrimitive(it)) }
        loadSelectedAppLanguage()?.let { put("selectedAppLanguage", JsonPrimitive(it)) }
        loadNavBarStyle()?.let { put("navBarStyle", JsonPrimitive(it)) }
        loadNavBarGlowEnabled()?.let { put("navBarGlowEnabled", JsonPrimitive(it)) }
    }

    actual fun replaceFromSyncPayload(payload: JsonObject) {
        payload["selectedTheme"]?.jsonPrimitive?.content?.let(::saveSelectedTheme)
        payload["customThemeColors"]?.jsonPrimitive?.content?.let(::saveCustomThemeColors)
        payload["amoledEnabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()?.let(::saveAmoledEnabled)
        payload["selectedAppLanguage"]?.jsonPrimitive?.content?.let(::saveSelectedAppLanguage)
        payload["navBarStyle"]?.jsonPrimitive?.content?.let(::saveNavBarStyle)
        payload["navBarGlowEnabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()?.let(::saveNavBarGlowEnabled)
    }
}

internal actual object SentrySettingsPlatform {
    actual val crashReportsSupported: Boolean = false
}

internal actual object SentrySettingsStorage {
    actual fun loadEnabled(): Boolean? =
        DesktopStorageSupport.getString(SENTRY_STORE, "enabled")?.toBooleanStrictOrNull()

    actual fun saveEnabled(enabled: Boolean) =
        DesktopStorageSupport.putBoolean(SENTRY_STORE, "enabled", enabled)
}

internal actual object AppIconPlatform {
    actual val requiresCloseConfirmation: Boolean = false
    actual fun loadSelectedIconKey(): String? = null
    actual fun saveSelectedIconKey(key: String) = Unit
    actual fun currentIconName(): String? = null
    actual suspend fun activateIcon(name: String?): Boolean = false
}

internal actual fun LazyListScope.pluginsSettingsContent() = Unit

@Composable
internal actual fun integrationLogoPainter(logo: IntegrationLogo): Painter = rememberVectorPainter(
    when (logo) {
        IntegrationLogo.Tmdb -> Icons.Rounded.Movie
        IntegrationLogo.Trakt -> Icons.Rounded.Hub
        IntegrationLogo.MdbList -> Icons.Rounded.Storage
        IntegrationLogo.Simkl -> Icons.Rounded.Extension
        IntegrationLogo.IntroDb -> Icons.Rounded.Extension
    },
)
