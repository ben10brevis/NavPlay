package com.nuvio.app.features.settings

import android.content.Context
import android.os.StatFs
import coil3.SingletonImageLoader
import java.io.File

internal actual object StorageDiagnosticsPlatform {
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    actual fun inspect(): StorageDiagnosticsSnapshot {
        val context = appContext ?: return StorageDiagnosticsSnapshot()
        val imageCacheDir = File(context.cacheDir, "coil_image_cache")
        val vodCacheDir = File(context.cacheDir, "nuvio_vod_cache")
        val imageBytes = folderSize(imageCacheDir)
        val videoBytes = folderSize(vodCacheDir)
        val freeBytes = runCatching {
            StatFs(context.filesDir.absolutePath).availableBytes
        }.getOrDefault(0L)
        return StorageDiagnosticsSnapshot(
            imageCacheBytes = imageBytes,
            videoCacheBytes = videoBytes,
            freeDeviceBytes = freeBytes,
        )
    }

    actual fun clearImageCache(): Boolean {
        val context = appContext ?: return false
        return runCatching {
            SingletonImageLoader.get(context).memoryCache?.clear()
            SingletonImageLoader.get(context).diskCache?.clear()
            File(context.cacheDir, "coil_image_cache").deleteRecursively()
            true
        }.getOrDefault(false)
    }

    actual fun clearVideoCache(): Boolean {
        val context = appContext ?: return false
        return runCatching {
            File(context.cacheDir, "nuvio_vod_cache").deleteRecursively()
            File(context.cacheDir, "updates").deleteRecursively()
            true
        }.getOrDefault(false)
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }
}
