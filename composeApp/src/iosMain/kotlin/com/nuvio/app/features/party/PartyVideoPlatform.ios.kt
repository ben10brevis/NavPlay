package com.nuvio.app.features.party

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image

internal actual object PartyVideoPlatform {
    actual val supported: Boolean = false

    actual fun hasPermission(): Boolean = false

    actual fun requestPermission(onResult: (Boolean) -> Unit) = onResult(false)

    actual fun startCapture(onFrame: (jpegBytes: ByteArray, preview: ImageBitmap?) -> Unit): Boolean = false

    actual fun stopCapture() = Unit

    actual fun decodeImage(jpegBytes: ByteArray): ImageBitmap? {
        if (jpegBytes.isEmpty()) return null
        return runCatching {
            Image.makeFromEncoded(jpegBytes).toComposeImageBitmap()
        }.getOrNull()
    }
}
