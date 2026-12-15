package com.nuvio.app.features.party

/**
 * Low-latency platform audio capture & playback bridge for Watch Party voice chat.
 */
internal expect object PartyVoicePlatform {
    val supported: Boolean
    fun hasPermission(): Boolean
    fun requestPermission(onResult: (Boolean) -> Unit)
    fun startCapture(onFrame: (ShortArray) -> Unit): Boolean
    fun stopCapture()
    fun startPlayback(nextMixedFrame: () -> ShortArray?): Boolean
    fun stopPlayback()
}
