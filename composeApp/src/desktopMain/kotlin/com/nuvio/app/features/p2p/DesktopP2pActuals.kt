package com.nuvio.app.features.p2p

import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val STORE = "nuvio_p2p_settings"

internal actual object P2pSettingsStorage {
    actual fun loadP2pEnabled(): Boolean? = DesktopStorageSupport.getString(STORE, "enabled")?.toBooleanStrictOrNull()
    actual fun saveP2pEnabled(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "enabled", enabled)
    actual fun loadEnableUpload(): Boolean? = DesktopStorageSupport.getString(STORE, "upload")?.toBooleanStrictOrNull()
    actual fun saveEnableUpload(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "upload", enabled)
    actual fun loadHideTorrentStats(): Boolean? = DesktopStorageSupport.getString(STORE, "hide_stats")?.toBooleanStrictOrNull()
    actual fun saveHideTorrentStats(enabled: Boolean) = DesktopStorageSupport.putBoolean(STORE, "hide_stats", enabled)
    actual fun loadTorrentProfile(): String? = DesktopStorageSupport.getString(STORE, "torrent_profile")
    actual fun saveTorrentProfile(profile: String) = DesktopStorageSupport.putString(STORE, "torrent_profile", profile)
    actual fun loadCacheSize(): String? = DesktopStorageSupport.getString(STORE, "cache_size")
    actual fun saveCacheSize(size: String) = DesktopStorageSupport.putString(STORE, "cache_size", size)
}

actual object P2pStreamingEngine {
    private val _state = MutableStateFlow<P2pStreamingState>(P2pStreamingState.Idle)
    actual val state: StateFlow<P2pStreamingState> = _state.asStateFlow()
    private val _cacheState = MutableStateFlow(P2pCacheUiState())
    actual val cacheState: StateFlow<P2pCacheUiState> = _cacheState.asStateFlow()

    actual suspend fun startStream(request: P2pStreamRequest): String =
        throw P2pStreamingException("P2P torrent streaming is not bundled in the Windows Desktop build")

    actual suspend fun clearCache(): P2pCacheClearResult = P2pCacheClearResult(0L, 0, 0L)
    actual fun stopStream() = Unit
    actual fun shutdown() = Unit
}
