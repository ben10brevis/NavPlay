package com.nuvio.app.features.party

internal actual object PartyVoicePlatform {
    actual val supported: Boolean = false
    actual fun hasPermission(): Boolean = false
    actual fun requestPermission(onResult: (Boolean) -> Unit) = onResult(false)
    actual fun startCapture(onFrame: (ShortArray) -> Unit): Boolean = false
    actual fun stopCapture() = Unit
    actual fun startPlayback(nextMixedFrame: () -> ShortArray?): Boolean = false
    actual fun stopPlayback() = Unit
}
