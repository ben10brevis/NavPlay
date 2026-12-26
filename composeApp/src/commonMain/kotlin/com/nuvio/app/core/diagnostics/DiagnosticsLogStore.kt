package com.nuvio.app.core.diagnostics

import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.build.AppVersionConfig
import com.nuvio.app.core.network.SupabaseProvider
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock

internal expect object PlatformDiagnosticsBridge {
    fun loadLastCrashPayload(): String?
    fun saveLastCrashPayload(payload: String)
    fun clearLastCrashPayload()
    fun loadEventLogPayload(): String?
    fun saveEventLogPayload(payload: String)
    fun deviceSummary(): String
    fun sendToSentry(summary: String, fullReport: String): Boolean
}

@Serializable
data class CapturedCrashRecord(
    val timestampMs: Long = 0L,
    val route: String = "",
    val threadName: String = "",
    val exceptionTitle: String = "",
    val stackTrace: String = "",
    val deviceSummary: String = "",
    val appVersion: String = "",
)

@Serializable
data class DiagnosticLogEntry(
    val timestampMs: Long = 0L,
    val tag: String = "",
    val message: String = "",
)

data class DiagnosticsUiState(
    val lastCrash: CapturedCrashRecord? = null,
    val recentEvents: List<DiagnosticLogEntry> = emptyList(),
    val lastRoute: String = "TabsRoute",
    val isSending: Boolean = false,
    val lastSendStatus: String? = null,
)

data class BugReportSendResult(
    val sentToBackend: Boolean,
    val channelLabel: String,
    val fullReport: String,
)

object DiagnosticsLogStore {
    private const val MAX_EVENTS = 40
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _uiState = MutableStateFlow(DiagnosticsUiState())
    val uiState: StateFlow<DiagnosticsUiState> = _uiState.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val crash = PlatformDiagnosticsBridge.loadLastCrashPayload()
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { json.decodeFromString<CapturedCrashRecord>(raw) }.getOrNull() }
        val events = PlatformDiagnosticsBridge.loadEventLogPayload()
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { json.decodeFromString<List<DiagnosticLogEntry>>(raw) }.getOrNull() }
            .orEmpty()
        _uiState.update {
            it.copy(
                lastCrash = crash,
                recentEvents = events,
            )
        }
    }

    fun recordRoute(routeName: String?) {
        val clean = routeName?.trim().orEmpty().ifEmpty { return }
        _uiState.update { it.copy(lastRoute = clean) }
    }

    fun logError(tag: String, message: String, throwable: Throwable? = null) {
        ensureLoaded()
        val detail = buildString {
            append(message.trim())
            if (throwable != null) {
                val msg = throwable.message?.trim().orEmpty()
                append(" (")
                append(throwable::class.simpleName ?: "Throwable")
                if (msg.isNotEmpty()) {
                    append(": ")
                    append(msg.take(180))
                }
                append(")")
            }
        }
        val entry = DiagnosticLogEntry(
            timestampMs = Clock.System.now().toEpochMilliseconds(),
            tag = tag.take(36),
            message = detail.take(320),
        )
        val updated = (_uiState.value.recentEvents + entry).takeLast(MAX_EVENTS)
        _uiState.update { it.copy(recentEvents = updated) }
        runCatching {
            PlatformDiagnosticsBridge.saveEventLogPayload(json.encodeToString(updated))
        }
    }

    fun recordFatalCrashSync(threadName: String, throwable: Throwable) {
        val stack = throwable.stackTraceToString().take(8_000)
        val title = "${throwable::class.simpleName ?: "Exception"}: ${throwable.message.orEmpty().take(160)}"
        val record = CapturedCrashRecord(
            timestampMs = Clock.System.now().toEpochMilliseconds(),
            route = _uiState.value.lastRoute,
            threadName = threadName,
            exceptionTitle = title,
            stackTrace = stack,
            deviceSummary = PlatformDiagnosticsBridge.deviceSummary(),
            appVersion = "${AppVersionConfig.VERSION_NAME} (${AppVersionConfig.VERSION_CODE})",
        )
        runCatching {
            PlatformDiagnosticsBridge.saveLastCrashPayload(json.encodeToString(record))
        }
        _uiState.update { it.copy(lastCrash = record) }
    }

    fun clearLogs() {
        PlatformDiagnosticsBridge.clearLastCrashPayload()
        PlatformDiagnosticsBridge.saveEventLogPayload("[]")
        _uiState.update {
            it.copy(
                lastCrash = null,
                recentEvents = emptyList(),
                lastSendStatus = null,
            )
        }
    }

    fun buildBugReport(userNote: String = ""): String {
        ensureLoaded()
        val state = _uiState.value
        return buildString {
            appendLine("=== NavPlay Automated Bug & Crash Report ===")
            appendLine("App Version: ${AppVersionConfig.VERSION_NAME} (${AppVersionConfig.VERSION_CODE})")
            appendLine("Device: ${PlatformDiagnosticsBridge.deviceSummary()}")
            appendLine("Active/Last Route: ${state.lastRoute}")
            if (userNote.isNotBlank()) {
                appendLine()
                appendLine("--- User Note ---")
                appendLine(userNote.trim())
            }
            state.lastCrash?.let { crash ->
                appendLine()
                appendLine("--- Last Captured Crash ---")
                appendLine("TimestampMs: ${crash.timestampMs}")
                appendLine("Route: ${crash.route}")
                appendLine("Thread: ${crash.threadName}")
                appendLine("Exception: ${crash.exceptionTitle}")
                appendLine(crash.stackTrace.take(4500))
            }
            if (state.recentEvents.isNotEmpty()) {
                appendLine()
                appendLine("--- Recent Diagnostic Events (${state.recentEvents.size}) ---")
                state.recentEvents.takeLast(20).forEach { ev ->
                    appendLine("[${ev.timestampMs}] ${ev.tag}: ${ev.message}")
                }
            } else if (state.lastCrash == null) {
                appendLine()
                appendLine("No fatal crash captured yet.")
            }
        }
    }

    suspend fun sendBugReport(userNote: String = ""): BugReportSendResult {
        ensureLoaded()
        _uiState.update { it.copy(isSending = true, lastSendStatus = null) }
        val report = buildBugReport(userNote)
        val summary = _uiState.value.lastCrash?.exceptionTitle?.takeIf { it.isNotBlank() }
            ?: userNote.trim().takeIf { it.isNotBlank() }
            ?: "NavPlay User Bug Report (${_uiState.value.lastRoute})"

        var sentViaSentry = false
        var sentViaSupabase = false

        runCatching {
            sentViaSentry = PlatformDiagnosticsBridge.sendToSentry(summary, report)
        }

        val auth = AuthRepository.state.value
        if (auth is AuthState.Authenticated && !auth.isAnonymous) {
            runCatching {
                SupabaseProvider.client.auth.updateUser {
                    data = buildJsonObject {
                        put("navplay_last_bug_report", report.take(6_000))
                        put("navplay_last_bug_report_at", Clock.System.now().toEpochMilliseconds())
                    }
                }
                sentViaSupabase = true
            }
        }

        val sent = sentViaSentry || sentViaSupabase
        val label = when {
            sentViaSentry && sentViaSupabase -> "Sent directly via Crash Diagnostics & Account Sync"
            sentViaSentry -> "Sent directly to Crash Diagnostics"
            sentViaSupabase -> "Sent directly to NavPlay Cloud"
            else -> "Report packaged locally — tap Copy or GitHub Issue to submit"
        }
        _uiState.update {
            it.copy(
                isSending = false,
                lastSendStatus = label,
            )
        }
        return BugReportSendResult(
            sentToBackend = sent,
            channelLabel = label,
            fullReport = report,
        )
    }
}
