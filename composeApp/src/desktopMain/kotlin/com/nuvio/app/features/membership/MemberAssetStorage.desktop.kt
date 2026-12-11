package com.nuvio.app.features.membership

import com.nuvio.app.core.storage.DesktopStorageSupport
import java.io.File

internal actual object MemberAssetStorage {
    private val cacheDir: File by lazy {
        File(DesktopStorageSupport.appDataDir, "member_assets").apply { mkdirs() }
    }

    actual fun loadAccessPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_member_access")
    actual fun saveAccessPayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_member_access", payload)
    actual fun loadProfileBackgroundCatalogPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_member_bg_catalog")
    actual fun saveProfileBackgroundCatalogPayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_member_bg_catalog", payload)

    actual fun loadProfileBackground(cacheKey: String): ByteArray? {
        val file = File(cacheDir, "bg_${DesktopStorageSupport.sha256Hex(cacheKey)}.bin")
        return if (file.isFile) runCatching { file.readBytes() }.getOrNull() else null
    }

    actual fun saveProfileBackground(cacheKey: String, bytes: ByteArray) {
        val file = File(cacheDir, "bg_${DesktopStorageSupport.sha256Hex(cacheKey)}.bin")
        runCatching { file.writeBytes(bytes) }
    }

    actual fun loadProfileAvatar(cacheKey: String): String? {
        val file = File(cacheDir, "avatar_${DesktopStorageSupport.sha256Hex(cacheKey)}.png")
        return if (file.isFile) file.toURI().toString() else null
    }

    actual fun saveProfileAvatar(cacheKey: String, bytes: ByteArray): String? {
        val file = File(cacheDir, "avatar_${DesktopStorageSupport.sha256Hex(cacheKey)}.png")
        return runCatching {
            file.writeBytes(bytes)
            file.toURI().toString()
        }.getOrNull()
    }

    actual fun clearAccess() {
        DesktopStorageSupport.savePayload("nuvio_member_access", null)
    }
}
