package com.nuvio.app.features.profiles

import com.nuvio.app.core.storage.DesktopStorageSupport

internal actual object AvatarStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_avatars")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_avatars", payload)
}

internal actual object ProfileHoverHapticFeedback {
    actual fun prepare() = Unit
    actual fun perform() = Unit
    actual fun release() = Unit
}

internal actual object ProfilePinCacheStorage {
    actual fun loadPayload(profileIndex: Int): String? = DesktopStorageSupport.loadPayload("nuvio_profile_pins_i$profileIndex")
    actual fun savePayload(profileIndex: Int, payload: String) = DesktopStorageSupport.savePayload("nuvio_profile_pins_i$profileIndex", payload)
    actual fun removePayload(profileIndex: Int) = DesktopStorageSupport.savePayload("nuvio_profile_pins_i$profileIndex", null)
}

internal actual object ProfilePinCrypto {
    actual fun sha256Hex(value: String): String = DesktopStorageSupport.sha256Hex(value)
}

internal actual object ProfileStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_profiles")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_profiles", payload)
}
