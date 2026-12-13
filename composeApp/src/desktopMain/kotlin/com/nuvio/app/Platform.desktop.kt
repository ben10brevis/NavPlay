package com.nuvio.app

actual fun getPlatform(): Platform = object : Platform {
    override val name: String = "${System.getProperty("os.name") ?: "Windows"} (${System.getProperty("os.arch") ?: "amd64"})"
}

internal actual val isIos: Boolean = false

internal actual val isDesktopPlatform: Boolean = true

internal actual val supportsPosterNavigationMotion: Boolean = false
