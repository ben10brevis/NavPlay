package com.nuvio.app.features.calendar

import com.nuvio.app.core.storage.DesktopStorageSupport

private const val STORE = "nuvio_calendar"

internal actual object CalendarStorage {
    actual fun loadPayload(profileId: Int): String? =
        DesktopStorageSupport.loadPayload("${STORE}_p$profileId")

    actual fun savePayload(profileId: Int, payload: String) =
        DesktopStorageSupport.savePayload("${STORE}_p$profileId", payload)

    actual fun loadViewMode(): String? =
        DesktopStorageSupport.getString(STORE, "view_mode")

    actual fun saveViewMode(value: String) =
        DesktopStorageSupport.putString(STORE, "view_mode", value)
}
