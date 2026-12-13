package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlin.concurrent.thread
import kotlin.system.exitProcess
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.app_icon_original
import org.jetbrains.compose.resources.painterResource

fun main() {
    System.setProperty("java.net.preferIPv4Stack", "true")
    System.setProperty("skiko.vsync.enabled", "true")
    // Use OpenGL on Windows to avoid Direct3D driver flicker/instability on hybrid GPU laptops during hover/pointer moves.
    if (System.getProperty("skiko.renderApi").isNullOrBlank()) {
        System.setProperty("skiko.renderApi", "OPENGL")
    }
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        System.err.println("[NavPlay Desktop] Uncaught exception on ${thread.name}: ${throwable.message}")
        throwable.printStackTrace()
    }

    application {
        var placement by remember { mutableStateOf(WindowPlacement.Floating) }
        val windowState = rememberWindowState(
            placement = placement,
            width = 1280.dp,
            height = 800.dp,
        )

        Window(
            onCloseRequest = {
                // Force-exit watchdog ensures clicking 'X' always terminates even if a native/network thread lingers.
                thread(isDaemon = true, name = "navplay-exit-watchdog") {
                    runCatching { Thread.sleep(450L) }
                    exitProcess(0)
                }
                exitApplication()
            },
            title = "NavPlay",
            icon = painterResource(Res.drawable.app_icon_original),
            state = windowState,
            onKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.F11) {
                    placement = if (placement == WindowPlacement.Fullscreen) {
                        WindowPlacement.Floating
                    } else {
                        WindowPlacement.Fullscreen
                    }
                    true
                } else {
                    false
                }
            },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF06080F)),
            ) {
                App()
            }
        }
    }
    exitProcess(0)
}
