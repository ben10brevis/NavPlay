package com.nuvio.app.features.simkl

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.nuvio.app.core.storage.DesktopStorageSupport
import java.security.MessageDigest
import java.security.SecureRandom

private const val AUTH_STORE = "nuvio_simkl_auth"

internal actual object SimklPlatformClock {
    actual fun nowEpochMs(): Long = System.currentTimeMillis()
}

internal actual object SimklPkceCrypto {
    private val random = SecureRandom()
    actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }
    actual fun sha256(value: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(value)
}

internal actual object SimklAuthStorage {
    actual fun loadMetadataPayload(): String? = DesktopStorageSupport.getString(AUTH_STORE, "metadata")
    actual fun saveMetadataPayload(payload: String) = DesktopStorageSupport.putString(AUTH_STORE, "metadata", payload)
    actual fun loadAccessToken(): String? = DesktopStorageSupport.getString(AUTH_STORE, "access_token")
    actual fun saveAccessToken(value: String?) = DesktopStorageSupport.putString(AUTH_STORE, "access_token", value)
    actual fun loadCodeVerifier(): String? = DesktopStorageSupport.getString(AUTH_STORE, "code_verifier")
    actual fun saveCodeVerifier(value: String?) = DesktopStorageSupport.putString(AUTH_STORE, "code_verifier", value)
    actual fun removeProfile(profileId: Int) {
        DesktopStorageSupport.savePayload("nuvio_simkl_sync_p$profileId", null)
    }
}

internal actual object SimklSyncStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_simkl_sync")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_simkl_sync", payload)
    actual fun removeProfile(profileId: Int) = DesktopStorageSupport.savePayload("nuvio_simkl_sync_p$profileId", null)
}

@Composable
actual fun simklBrandPainter(asset: SimklBrandAsset): Painter =
    rememberVectorPainter(Icons.Rounded.Tv)
