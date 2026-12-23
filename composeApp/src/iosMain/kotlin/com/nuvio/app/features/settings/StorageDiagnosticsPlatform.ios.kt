package com.nuvio.app.features.settings

internal actual object StorageDiagnosticsPlatform {
    actual fun inspect(): StorageDiagnosticsSnapshot = StorageDiagnosticsSnapshot()
    actual fun clearImageCache(): Boolean = false
    actual fun clearVideoCache(): Boolean = false
}
