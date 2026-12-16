package com.nuvio.app.features.party

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Low-latency platform camera capture & video-frame decoding bridge for Watch Party video calls.
 */
internal expect object PartyVideoPlatform {
    val supported: Boolean
    fun hasPermission(): Boolean
    fun requestPermission(onResult: (Boolean) -> Unit)
    fun startCapture(onFrame: (jpegBytes: ByteArray, preview: ImageBitmap?) -> Unit): Boolean
    fun stopCapture()
    fun decodeImage(jpegBytes: ByteArray): ImageBitmap?
}
