package com.nuvio.app.features.watchprogress

import com.nuvio.app.core.storage.DesktopStorageSupport
import java.time.LocalDate

private const val RESUME_STORE = "nuvio_resume_prompt"

actual object CurrentDateProvider {
    actual fun todayIsoDate(): String = LocalDate.now().toString()
    actual fun localStartOfDayEpochMs(isoDate: String): Long? = runCatching {
        LocalDate.parse(isoDate.trim())
            .atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }.getOrNull()
}

internal actual object WatchProgressClock {
    actual fun nowEpochMs(): Long = System.currentTimeMillis()
}

internal actual object WatchProgressStorage {
    actual fun loadPayload(profileId: Int): String? = DesktopStorageSupport.loadPayload("nuvio_watch_progress_p$profileId")
    actual fun savePayload(profileId: Int, payload: String) = DesktopStorageSupport.savePayload("nuvio_watch_progress_p$profileId", payload)
}

internal actual object ContinueWatchingEnrichmentStorage {
    actual fun loadPayload(key: String): String? =
        DesktopStorageSupport.loadPayload("nuvio_cw_enrich_${DesktopStorageSupport.sha256Hex(key)}")

    actual fun savePayload(key: String, payload: String) =
        DesktopStorageSupport.savePayload("nuvio_cw_enrich_${DesktopStorageSupport.sha256Hex(key)}", payload)

    actual fun removePayload(key: String) =
        DesktopStorageSupport.savePayload("nuvio_cw_enrich_${DesktopStorageSupport.sha256Hex(key)}", null)
}

internal actual object ContinueWatchingPreferencesStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_cw_prefs")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_cw_prefs", payload)
}

internal actual object ResumePromptStorage {
    actual fun loadWasInPlayer(): Boolean = DesktopStorageSupport.getBoolean(RESUME_STORE, "was_in_player", false)
    actual fun saveWasInPlayer(value: Boolean) = DesktopStorageSupport.putBoolean(RESUME_STORE, "was_in_player", value)
    actual fun loadLastPlayerVideoId(): String? = DesktopStorageSupport.getString(RESUME_STORE, "last_video_id")
    actual fun saveLastPlayerVideoId(videoId: String?) = DesktopStorageSupport.putString(RESUME_STORE, "last_video_id", videoId)
}
