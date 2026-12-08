package com.nuvio.app.features.downloads

internal actual object DownloadSettingsStorage {
    private var inMemory: String? = null
    actual fun load(): String? = inMemory
    actual fun save(payload: String) {
        inMemory = payload
    }
}

internal actual object DownloadPermissionPlatform {
    actual fun hasRequiredPermissions(): Boolean = true
    actual fun requestPermissionsIfNeeded() {}
    actual fun currentSaveDirectoryLabel(): String = "App Documents / Downloads"
}
