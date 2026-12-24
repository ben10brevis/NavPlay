package com.nuvio.app.features.downloads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class DownloadSaveLocation(val displayName: String, val description: String) {
    PUBLIC_DOWNLOADS(
        displayName = "Downloads/NavPlay",
        description = "Visible in your phone's Files & Downloads folder",
    ),
    APP_PRIVATE(
        displayName = "App Private Storage",
        description = "Stored inside NavPlay's private folder",
    ),
}

@Serializable
data class DownloadSettings(
    val saveLocation: DownloadSaveLocation = DownloadSaveLocation.PUBLIC_DOWNLOADS,
    val parallelConnections: Int = 8,
    val wifiOnly: Boolean = false,
    val askWhereToSave: Boolean = true,
    val autoDeleteWatched: Boolean = false,
    val autoDownloadNextEpisodes: Int = 0,
    val chargingOnly: Boolean = false,
) {
    fun sanitized(): DownloadSettings = copy(
        parallelConnections = when (parallelConnections) {
            1, 2, 4, 8, 16, 32, 64 -> parallelConnections
            else -> 8
        },
        autoDownloadNextEpisodes = autoDownloadNextEpisodes.coerceIn(0, 3),
    )
}

internal expect object DownloadSettingsStorage {
    fun load(): String?
    fun save(payload: String)
}

object DownloadSettingsRepository {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<DownloadSettings> = _state.asStateFlow()

    val current: DownloadSettings get() = _state.value

    private fun loadInitial(): DownloadSettings {
        val raw = DownloadSettingsStorage.load().orEmpty().trim()
        if (raw.isEmpty()) return DownloadSettings()
        return runCatching { json.decodeFromString<DownloadSettings>(raw).sanitized() }
            .getOrDefault(DownloadSettings())
    }

    fun update(transform: (DownloadSettings) -> DownloadSettings) {
        val next = transform(_state.value).sanitized()
        _state.value = next
        DownloadSettingsStorage.save(json.encodeToString(next))
    }
}

internal expect object DownloadPermissionPlatform {
    fun hasRequiredPermissions(): Boolean
    fun requestPermissionsIfNeeded()
    fun currentSaveDirectoryLabel(): String
}
