package com.nuvio.app.core.auth

import androidx.compose.runtime.Composable

@Composable
expect fun rememberTvQrScannerLauncher(onScanned: (String) -> Unit): (() -> Unit)?
