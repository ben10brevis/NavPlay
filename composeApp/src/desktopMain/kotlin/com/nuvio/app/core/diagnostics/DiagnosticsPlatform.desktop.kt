package com.nuvio.app.core.diagnostics

import java.util.prefs.Preferences

private const val KEY_LAST_CRASH = "navplay_last_crash_json"
private const val KEY_EVENT_LOG = "navplay_event_log_json"

internal actual object PlatformDiagnosticsBridge {
    private val prefs = Preferences.userRoot().node("com/nuvio/app/diagnostics")

    actual fun loadLastCrashPayload(): String? =
        prefs.get(KEY_LAST_CRASH, null)

    actual fun saveLastCrashPayload(payload: String) {
        prefs.put(KEY_LAST_CRASH, payload)
    }

    actual fun clearLastCrashPayload() {
        prefs.remove(KEY_LAST_CRASH)
    }

    actual fun loadEventLogPayload(): String? =
        prefs.get(KEY_EVENT_LOG, null)

    actual fun saveEventLogPayload(payload: String) {
        prefs.put(KEY_EVENT_LOG, payload)
    }

    actual fun deviceSummary(): String =
        "${System.getProperty("os.name")} ${System.getProperty("os.version")} (${System.getProperty("os.arch")})"

    actual fun sendToSentry(summary: String, fullReport: String): Boolean = false
}
