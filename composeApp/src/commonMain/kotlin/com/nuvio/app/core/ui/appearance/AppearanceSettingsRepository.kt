package com.nuvio.app.core.ui.appearance

import androidx.compose.runtime.staticCompositionLocalOf
import com.nuvio.app.core.ui.NativeTabBridge
import com.nuvio.app.features.profiles.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val LocalAppearanceSettings = staticCompositionLocalOf { AppearanceSettings.Default }

object AppearanceSettingsRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _settings = MutableStateFlow(AppearanceSettings.Default)
    val settings: StateFlow<AppearanceSettings> = _settings.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded() {
        if (hasLoaded) return
        loadFromDisk()
    }

    fun onProfileChanged() {
        loadFromDisk()
    }

    fun clearLocalState() {
        hasLoaded = false
        _settings.value = AppearanceSettings.Default
        publishNativeAccent(AppearanceSettings.Default)
    }

    fun update(transform: (AppearanceSettings) -> AppearanceSettings) {
        ensureLoaded()
        val updated = transform(_settings.value).sanitized()
        if (updated == _settings.value) return
        _settings.value = updated
        persist(updated)
        publishNativeAccent(updated)
    }

    fun updateLiquidGlass(transform: (LiquidGlassSettings) -> LiquidGlassSettings) {
        update { current ->
            val updatedGlass = transform(current.liquidGlass).sanitized()
            current.copy(
                glassEnabled = updatedGlass.enabled,
                glassBlurStrength = updatedGlass.backgroundBlur,
                glassTintOpacity = (1f - updatedGlass.transparency).coerceIn(0.10f, 0.95f),
                glassBorderIntensity = updatedGlass.edgeGlow,
                glassCornerRadiusDp = updatedGlass.resolvedGlobalCornerRadiusDp(),
                navBarHeightDp = updatedGlass.navbarHeightDp,
                navBarCornerRadiusDp = updatedGlass.resolvedNavbarCornerRadiusDp(updatedGlass.navbarHeightDp.toFloat()).toInt().coerceIn(0, 36),
                liquidGlass = updatedGlass,
            )
        }
    }

    fun resetLiquidGlassOnly() {
        updateLiquidGlass { LiquidGlassSettings.Default }
    }

    fun replace(newSettings: AppearanceSettings) {
        ensureLoaded()
        val sanitized = newSettings.sanitized()
        _settings.value = sanitized
        persist(sanitized)
        publishNativeAccent(sanitized)
    }

    fun resetToDefault() {
        ensureLoaded()
        val profileId = ProfileRepository.activeProfileId
        AppearanceSettingsStorage.clearPayload(profileId)
        _settings.value = AppearanceSettings.Default
        publishNativeAccent(AppearanceSettings.Default)
    }

    fun exportToJson(): String {
        ensureLoaded()
        return encodeAppearanceBackupJson(_settings.value)
    }

    fun importFromJson(rawJson: String): Result<AppearanceSettings> {
        ensureLoaded()
        return decodeAppearanceBackupJson(rawJson).onSuccess { imported ->
            _settings.value = imported
            persist(imported)
            publishNativeAccent(imported)
        }
    }

    private fun loadFromDisk() {
        hasLoaded = true
        val profileId = ProfileRepository.activeProfileId
        val raw = AppearanceSettingsStorage.loadPayload(profileId)
        val loaded = if (raw.isNullOrBlank()) {
            AppearanceSettings.Default
        } else {
            runCatching { json.decodeFromString<AppearanceSettings>(raw).sanitized() }
                .getOrDefault(AppearanceSettings.Default)
        }
        _settings.value = loaded
        publishNativeAccent(loaded)
    }

    private fun persist(value: AppearanceSettings) {
        val profileId = ProfileRepository.activeProfileId
        val encoded = json.encodeToString(value)
        AppearanceSettingsStorage.savePayload(encoded, profileId)
    }

    private fun publishNativeAccent(settings: AppearanceSettings) {
        val hex = if (settings.accentPreset == NavPlayAccentPreset.CUSTOM) {
            settings.customAccentHex
        } else {
            settings.accentPreset.primaryHex
        }
        NativeTabBridge.publishAccentColor(hex)
    }
}
