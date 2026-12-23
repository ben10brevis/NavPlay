package com.nuvio.app.core.ui

import android.os.Build
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.request.crossfade
import java.io.File

internal actual fun ImageLoader.Builder.configurePlatformImageLoader(): ImageLoader.Builder =
    crossfade(true)
        .memoryCache {
            val maxBytes = (Runtime.getRuntime().maxMemory() * 0.25).toLong()
                .coerceAtLeast(16L * 1024L * 1024L)
            MemoryCache.Builder()
                .maxSizeBytes(maxBytes)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(File(System.getProperty("java.io.tmpdir") ?: "/data/local/tmp", "coil_image_cache"))
                .maxSizeBytes(200L * 1024L * 1024L)
                .build()
        }
        .components {
            if (Build.VERSION.SDK_INT >= 28) {
                add(AnimatedImageDecoder.Factory())
            } else {
                add(GifDecoder.Factory())
            }
        }

internal actual val platformProvidesImageLoader: Boolean = true