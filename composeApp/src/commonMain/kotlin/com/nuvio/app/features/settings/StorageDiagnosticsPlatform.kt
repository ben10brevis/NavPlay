package com.nuvio.app.features.settings

internal data class StorageDiagnosticsSnapshot(
    val imageCacheBytes: Long = 0L,
    val videoCacheBytes: Long = 0L,
    val freeDeviceBytes: Long = 0L,
)

internal expect object StorageDiagnosticsPlatform {
    fun inspect(): StorageDiagnosticsSnapshot
    fun clearImageCache(): Boolean
    fun clearVideoCache(): Boolean
}
