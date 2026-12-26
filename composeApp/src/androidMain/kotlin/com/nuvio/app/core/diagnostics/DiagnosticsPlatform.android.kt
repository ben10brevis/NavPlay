package com.nuvio.app.core.diagnostics

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import io.sentry.Sentry
import io.sentry.SentryLevel

private const val PREFS_NAME = "navplay_diagnostics_logs"
private const val KEY_LAST_CRASH = "last_crash_json"
private const val KEY_EVENT_LOG = "event_log_json"

internal object AndroidDiagnosticsContextHolder {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var handlerInstalled = false

    fun initialize(context: Context) {
        val app = context.applicationContext
        appContext = app
        DiagnosticsLogStore.ensureLoaded()
        installUncaughtCrashHandler()
    }

    fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun installUncaughtCrashHandler() {
        if (handlerInstalled) return
        handlerInstalled = true
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                DiagnosticsLogStore.recordFatalCrashSync(
                    threadName = thread.name,
                    throwable = throwable,
                )
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}

internal actual object PlatformDiagnosticsBridge {
    actual fun loadLastCrashPayload(): String? =
        AndroidDiagnosticsContextHolder.prefs()?.getString(KEY_LAST_CRASH, null)

    actual fun saveLastCrashPayload(payload: String) {
        AndroidDiagnosticsContextHolder.prefs()
            ?.edit()
            ?.putString(KEY_LAST_CRASH, payload)
            ?.commit()
    }

    actual fun clearLastCrashPayload() {
        AndroidDiagnosticsContextHolder.prefs()
            ?.edit()
            ?.remove(KEY_LAST_CRASH)
            ?.commit()
    }

    actual fun loadEventLogPayload(): String? =
        AndroidDiagnosticsContextHolder.prefs()?.getString(KEY_EVENT_LOG, null)

    actual fun saveEventLogPayload(payload: String) {
        AndroidDiagnosticsContextHolder.prefs()
            ?.edit()
            ?.putString(KEY_EVENT_LOG, payload)
            ?.apply()
    }

    actual fun deviceSummary(): String =
        "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"

    actual fun sendToSentry(summary: String, fullReport: String): Boolean {
        if (!Sentry.isEnabled()) return false
        return runCatching {
            Sentry.withScope { scope ->
                scope.level = SentryLevel.ERROR
                scope.setExtra("bug_report", fullReport.take(12_000))
                Sentry.captureMessage("BugReport: ${summary.take(160)}")
            }
            true
        }.getOrDefault(false)
    }
}
