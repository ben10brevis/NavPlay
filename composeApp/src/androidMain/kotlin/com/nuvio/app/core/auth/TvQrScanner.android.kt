package com.nuvio.app.core.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
actual fun rememberTvQrScannerLauncher(onScanned: (String) -> Unit): (() -> Unit)? {
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim()
        if (!contents.isNullOrEmpty()) {
            onScanned(contents)
        }
    }
    return {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Point camera at the QR code on NavPlay TV")
            setBeepEnabled(false)
            setOrientationLocked(false)
        }
        launcher.launch(options)
    }
}
