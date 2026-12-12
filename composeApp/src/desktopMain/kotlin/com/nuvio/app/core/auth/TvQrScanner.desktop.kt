package com.nuvio.app.core.auth

import androidx.compose.runtime.Composable

@Composable
actual fun rememberTvQrScannerLauncher(onScanned: (String) -> Unit): (() -> Unit)? = null
