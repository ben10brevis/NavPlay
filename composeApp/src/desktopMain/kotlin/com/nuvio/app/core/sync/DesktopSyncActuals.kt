package com.nuvio.app.core.sync

import com.nuvio.app.core.storage.DesktopStorageSupport
import java.awt.Window
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

private const val STORE = "nuvio_sync_client_identity"

internal actual object AppForegroundMonitor {
    private val _events = MutableSharedFlow<AppVisibility>(extraBufferCapacity = 8)
    private var started = false

    actual fun events(): Flow<AppVisibility> {
        if (!started) {
            started = true
            runCatching {
                val listener = object : WindowFocusListener {
                    override fun windowGainedFocus(e: WindowEvent?) {
                        _events.tryEmit(AppVisibility.Foreground)
                    }
                    override fun windowLostFocus(e: WindowEvent?) {
                        _events.tryEmit(AppVisibility.Background)
                    }
                }
                Window.getWindows().forEach { it.addWindowFocusListener(listener) }
            }
        }
        return _events.asSharedFlow()
    }
}

internal actual object SyncClientIdentityStorage {
    actual fun loadClientId(): String? =
        DesktopStorageSupport.getString(STORE, "client_id")

    actual fun saveClientId(clientId: String) {
        DesktopStorageSupport.putString(STORE, "client_id", clientId)
    }
}
