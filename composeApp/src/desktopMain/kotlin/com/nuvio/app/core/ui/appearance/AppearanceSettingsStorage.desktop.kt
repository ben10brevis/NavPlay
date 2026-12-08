package com.nuvio.app.core.ui.appearance

internal actual object AppearanceSettingsStorage {
    private val inMemory = mutableMapOf<Int, String>()

    actual fun loadPayload(profileId: Int): String? = inMemory[profileId]

    actual fun savePayload(payload: String, profileId: Int) {
        inMemory[profileId] = payload
    }

    actual fun clearPayload(profileId: Int) {
        inMemory.remove(profileId)
    }
}
