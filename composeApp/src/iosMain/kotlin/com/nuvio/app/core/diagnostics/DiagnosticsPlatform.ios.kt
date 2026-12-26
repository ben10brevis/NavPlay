package com.nuvio.app.core.diagnostics

import platform.Foundation.NSUserDefaults
import platform.UIKit.UIDevice

private const val KEY_LAST_CRASH = "navplay_last_crash_json"
private const val KEY_EVENT_LOG = "navplay_event_log_json"

internal actual object PlatformDiagnosticsBridge {
    actual fun loadLastCrashPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(KEY_LAST_CRASH)

    actual fun saveLastCrashPayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = KEY_LAST_CRASH)
    }

    actual fun clearLastCrashPayload() {
        NSUserDefaults.standardUserDefaults.removeObjectForKey(KEY_LAST_CRASH)
    }

    actual fun loadEventLogPayload(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(KEY_EVENT_LOG)

    actual fun saveEventLogPayload(payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = KEY_EVENT_LOG)
    }

    actual fun deviceSummary(): String {
        val device = UIDevice.currentDevice
        return "${device.systemName} ${device.systemVersion} · ${device.model}"
    }

    actual fun sendToSentry(summary: String, fullReport: String): Boolean = false
}
