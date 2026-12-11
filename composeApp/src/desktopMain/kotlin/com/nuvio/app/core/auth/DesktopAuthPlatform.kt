package com.nuvio.app.core.auth

import com.nuvio.app.core.storage.DesktopStorageSupport
import java.net.InetAddress

private const val AUTH_STORE = "nuvio_auth"

internal actual object AuthStorage {
    actual fun loadAnonymousUserId(): String? =
        DesktopStorageSupport.getString(AUTH_STORE, "anonymous_user_id")

    actual fun saveAnonymousUserId(userId: String) {
        DesktopStorageSupport.putString(AUTH_STORE, "anonymous_user_id", userId)
    }

    actual fun clearAnonymousUserId() {
        DesktopStorageSupport.putString(AUTH_STORE, "anonymous_user_id", null)
    }

    actual fun loadFlag(key: String): Boolean =
        DesktopStorageSupport.getBoolean(AUTH_STORE, key, false)

    actual fun saveFlag(key: String, value: Boolean) {
        DesktopStorageSupport.putBoolean(AUTH_STORE, key, value)
    }
}

internal actual fun currentDeviceClientMetadata(): DeviceClientMetadata {
    val host = runCatching { InetAddress.getLocalHost().hostName }.getOrNull().orEmpty()
    val os = System.getProperty("os.name")?.takeIf { it.isNotBlank() } ?: "Windows"
    val name = if (host.isNotBlank()) "$host ($os)" else "NavPlay Desktop ($os)"
    return DeviceClientMetadata(
        deviceName = name,
        platform = "windows",
    )
}
