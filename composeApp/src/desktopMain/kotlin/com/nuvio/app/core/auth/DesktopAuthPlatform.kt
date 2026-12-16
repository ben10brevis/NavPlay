package com.nuvio.app.core.auth

import com.nuvio.app.core.storage.DesktopStorageSupport
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserSession
import java.net.InetAddress
import kotlinx.serialization.json.Json

private const val AUTH_STORE = "nuvio_auth"
private const val SUPABASE_SESSION_STORE = "nuvio_supabase_session"
private val desktopAuthJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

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

    actual fun loadString(key: String): String? =
        DesktopStorageSupport.getString(AUTH_STORE, key)

    actual fun saveString(key: String, value: String?) {
        DesktopStorageSupport.putString(AUTH_STORE, key, value)
    }
}

internal actual fun createPlatformAuthSessionManager(): SessionManager? = object : SessionManager {
    override suspend fun saveSession(session: UserSession) {
        val encoded = runCatching { desktopAuthJson.encodeToString(session) }.getOrNull() ?: return
        DesktopStorageSupport.savePayload(SUPABASE_SESSION_STORE, encoded)
    }

    override suspend fun loadSession(): UserSession? {
        val raw = DesktopStorageSupport.loadPayload(SUPABASE_SESSION_STORE) ?: return null
        return runCatching { desktopAuthJson.decodeFromString<UserSession>(raw) }.getOrNull()
    }

    override suspend fun deleteSession() {
        DesktopStorageSupport.savePayload(SUPABASE_SESSION_STORE, null)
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
