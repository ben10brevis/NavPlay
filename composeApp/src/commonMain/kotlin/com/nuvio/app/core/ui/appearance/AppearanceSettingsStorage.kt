package com.nuvio.app.core.ui.appearance

import com.nuvio.app.features.profiles.ProfileRepository

internal expect object AppearanceSettingsStorage {
    fun loadPayload(profileId: Int = ProfileRepository.activeProfileId): String?
    fun savePayload(payload: String, profileId: Int = ProfileRepository.activeProfileId)
    fun clearPayload(profileId: Int = ProfileRepository.activeProfileId)
}
