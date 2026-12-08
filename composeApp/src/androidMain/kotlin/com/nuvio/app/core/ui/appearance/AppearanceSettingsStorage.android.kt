package com.nuvio.app.core.ui.appearance

import android.content.Context
import android.content.SharedPreferences
import com.nuvio.app.core.storage.ProfileScopedKey

internal actual object AppearanceSettingsStorage {
    private const val preferencesName = "navplay_appearance_settings"
    private const val payloadKey = "appearance_settings_payload"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.applicationContext.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadPayload(profileId: Int): String? =
        preferences?.getString(ProfileScopedKey.of(payloadKey, profileId), null)

    actual fun savePayload(payload: String, profileId: Int) {
        preferences?.edit()?.putString(ProfileScopedKey.of(payloadKey, profileId), payload)?.apply()
    }

    actual fun clearPayload(profileId: Int) {
        preferences?.edit()?.remove(ProfileScopedKey.of(payloadKey, profileId))?.apply()
    }
}
