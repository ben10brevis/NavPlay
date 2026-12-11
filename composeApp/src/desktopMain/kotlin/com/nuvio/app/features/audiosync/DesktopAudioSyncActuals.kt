package com.nuvio.app.features.audiosync

import java.util.Locale
import kotlin.concurrent.thread

internal actual fun startAudioSyncThread(name: String, body: () -> Unit) {
    thread(start = true, isDaemon = true, name = name, block = body)
}

internal actual fun audioSyncIso3Language(value: String, code: String): String? {
    val normalized = value.trim().lowercase()
    return runCatching { Locale.forLanguageTag(normalized).isO3Language }.getOrNull()
        ?.takeIf { it.isNotBlank() } ?: code
}

internal actual fun ensureAudioSyncInitialized() = Unit
