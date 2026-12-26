package com.nuvio.app

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.cachecontrol.CacheControlCacheStrategy
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.crossfade
import coil3.size.Precision
import coil3.svg.SvgDecoder
import com.nuvio.app.core.diagnostics.SentryInitializer
import com.nuvio.app.core.network.NetworkErrorInterceptor
import com.nuvio.app.core.poster.CustomPosterFallbackInterceptor
import com.nuvio.app.features.servers.plex.PlexArtworkInterceptor
import com.nuvio.app.features.servers.silo.SiloArtworkInterceptor
import com.nuvio.app.features.settings.SentrySettingsStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Custom Application class that implements [SingletonImageLoader.Factory] to guarantee
 * the Coil ImageLoader (with [CustomPosterFallbackInterceptor]) is created before any
 * image request. Without this, Coil's auto-init ContentProvider creates the singleton
 * before MainActivity.onCreate, and interceptors registered later are ignored.
 */
open class NuvioApplication : Application(), SingletonImageLoader.Factory {

    private val appInitExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        android.util.Log.w("NuvioApplication", "Background init failed", throwable)
    }
    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + appInitExceptionHandler)

    private val sharedImageConnectionPool = ConnectionPool(24, 2, TimeUnit.MINUTES)

    val sharedImageOkHttpClient: OkHttpClient by lazy {
        val imageDispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 24
        }
        OkHttpClient.Builder()
            .dispatcher(imageDispatcher)
            .connectionPool(sharedImageConnectionPool)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(NetworkErrorInterceptor())
            .build()
    }

    private val sharedImageKtorClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                preconfigured = sharedImageOkHttpClient
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val appContext = applicationContext
        com.nuvio.app.core.diagnostics.AndroidDiagnosticsContextHolder.initialize(appContext)
        SentrySettingsStorage.initialize(appContext)
        SentryInitializer.start(this)
        appInitScope.launch {
            prewarmSharedPreferences(appContext)
            cleanupOrphanedNavTuneArtifacts(appContext)
        }
    }

    private fun prewarmSharedPreferences(context: android.content.Context) {
        runCatching {
            val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
            prefsDir.listFiles { f -> f.isFile && f.name.endsWith(".xml") }
                ?.forEach { file ->
                    val name = file.name.removeSuffix(".xml")
                    if (!name.contains("navtune", ignoreCase = true)) {
                        context.getSharedPreferences(name, MODE_PRIVATE)
                    }
                }
        }
    }

    private fun cleanupOrphanedNavTuneArtifacts(context: android.content.Context) {
        runCatching {
            val markerPrefs = context.getSharedPreferences("nuvio_maintenance", MODE_PRIVATE)
            if (markerPrefs.getBoolean("navtune_cleanup_v1", false)) return@runCatching
            val dirs = listOfNotNull(
                context.filesDir,
                context.cacheDir,
                File(context.applicationInfo.dataDir, "shared_prefs"),
            )
            dirs.forEach { dir ->
                dir.listFiles { file -> file.name.contains("navtune", ignoreCase = true) }
                    ?.forEach { target -> target.deleteRecursively() }
            }
            markerPrefs.edit().putBoolean("navtune_cleanup_v1", true).apply()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            runCatching {
                coil3.SingletonImageLoader.get(applicationContext).memoryCache?.clear()
            }
        }
    }

    protected open fun coil3.ComponentRegistry.Builder.registerExtraComponents() {}

    override fun newImageLoader(context: android.content.Context): ImageLoader {
        return ImageLoader.Builder(context)
            .crossfade(150)
            .precision(Precision.INEXACT)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(CustomPosterFallbackInterceptor())
                add(PlexArtworkInterceptor())
                add(SiloArtworkInterceptor())
                registerExtraComponents()
                add(SvgDecoder.Factory())
                add(
                    KtorNetworkFetcherFactory(
                        httpClient = { sharedImageKtorClient },
                        cacheStrategy = { CacheControlCacheStrategy() },
                    ),
                )
                if (Build.VERSION.SDK_INT >= 28) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
}
