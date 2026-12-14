package com.nuvio.app.features.downloads

import com.nuvio.app.core.storage.DesktopStorageSupport
import java.awt.Desktop
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request

private const val DOWNLOAD_SETTINGS_STORE = "nuvio_download_settings"

internal actual object DownloadsClock {
    actual fun nowEpochMs(): Long = System.currentTimeMillis()
}

internal actual object DownloadsStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload("nuvio_downloads")
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload("nuvio_downloads", payload)
}

internal actual object DownloadSettingsStorage {
    actual fun load(): String? = DesktopStorageSupport.loadPayload(DOWNLOAD_SETTINGS_STORE)
    actual fun save(payload: String) = DesktopStorageSupport.savePayload(DOWNLOAD_SETTINGS_STORE, payload)
}

internal actual object DownloadPermissionPlatform {
    actual fun hasRequiredPermissions(): Boolean = true
    actual fun requestPermissionsIfNeeded() = Unit
    actual fun currentSaveDirectoryLabel(): String = DesktopStorageSupport.downloadsDir.absolutePath
}

internal actual object DownloadsLiveStatusPlatform {
    actual fun onItemsChanged(items: List<DownloadItem>) = Unit
    actual fun canPostPromotedNotifications(): Boolean = true
    actual fun openPromotedNotificationSettings() = Unit
}

internal actual object ExternalDownloaderPlatform {
    actual fun openInExternalDownloader(url: String, fileName: String, headers: Map<String, String>): Boolean =
        runCatching {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI(url))
                true
            } else false
        }.getOrDefault(false)
}

internal actual class DownloadSubtitleStorage actual constructor(private val localVideoUri: String) {
    private val sidecarDir: File
        get() = File(File(URI(localVideoUri)).parentFile, "${File(URI(localVideoUri)).name}.subtitles")

    actual fun read(fileName: String): String? =
        File(sidecarDir, fileName).takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }

    actual fun write(fileName: String, text: String) {
        sidecarDir.mkdirs()
        File(sidecarDir, fileName).writeText(text)
    }

    actual fun localFileUri(fileName: String): String? =
        File(sidecarDir, fileName).takeIf { it.isFile }?.toURI()?.toString()

    actual fun remove() {
        sidecarDir.deleteRecursively()
    }
}

internal actual object DownloadsPlatformDownloader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply { maxRequests = 32; maxRequestsPerHost = 16 })
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    actual fun start(
        request: DownloadPlatformRequest,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
        onSuccess: (localFileUri: String, totalBytes: Long?) -> Unit,
        onFailure: (message: String) -> Unit,
        onPaused: () -> Unit,
    ): DownloadsTaskHandle {
        val dir = DesktopStorageSupport.downloadsDir
        val partial = File(dir, "${request.destinationFileName}.part")
        val destination = File(dir, request.destinationFileName)
        val pausedFlag = AtomicBoolean(false)
        val activeCall = AtomicReference<Call?>()
        val job = scope.launch {
            try {
                var offset = partial.takeIf { it.isFile }?.length() ?: 0L
                var restarted = false
                while (true) {
                    ensureActive()
                    val req = Request.Builder().url(request.sourceUrl).apply {
                        request.sourceHeaders.forEach { (k, v) ->
                            if (!k.equals("Range", true) && !k.equals("Accept-Encoding", true)) header(k, v)
                        }
                        header("Accept-Encoding", "identity")
                        if (offset > 0L) header("Range", "bytes=$offset-")
                    }.build()
                    val call = client.newCall(req)
                    activeCall.set(call)
                    ensureActive()
                    call.execute().use { resp ->
                        if (resp.code == 416 && offset > 0L && !restarted) {
                            val rangeTotal = resp.header("Content-Range")
                                ?.substringAfter('/')
                                ?.toLongOrNull()
                            if (rangeTotal != null && rangeTotal == offset) {
                                if (destination.exists()) destination.delete()
                                if (!partial.renameTo(destination)) {
                                    partial.copyTo(destination, overwrite = true)
                                    partial.delete()
                                }
                                onSuccess(destination.toURI().toString(), destination.length())
                                return@launch
                            }
                            offset = 0L
                            restarted = true
                            return@use
                        }
                        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                        val resumed = resp.code == 206 && offset > 0L
                        val body = resp.body ?: throw IOException("Empty response")
                        val contentLen = body.contentLength().takeIf { it >= 0L }
                        val total = if (resumed) contentLen?.let { offset + it } else contentLen
                        var downloaded = if (resumed) offset else 0L
                        onProgress(downloaded, total)
                        body.byteStream().use { input ->
                            FileOutputStream(partial, resumed).use { output ->
                                val buf = ByteArray(256 * 1024)
                                var lastAt = 0L
                                try {
                                    while (true) {
                                        ensureActive()
                                        val read = input.read(buf)
                                        if (read == -1) break
                                        output.write(buf, 0, read)
                                        downloaded += read
                                        val now = System.currentTimeMillis()
                                        if (now - lastAt >= 250L) {
                                            lastAt = now
                                            onProgress(downloaded, total)
                                        }
                                    }
                                } finally {
                                    runCatching { output.fd.sync() }
                                }
                            }
                        }
                        ensureActive()
                        if (total != null && downloaded != total) {
                            throw IOException("Download ended incomplete ($downloaded / $total)")
                        }
                        if (destination.exists()) destination.delete()
                        if (!partial.renameTo(destination)) {
                            partial.copyTo(destination, overwrite = true)
                            partial.delete()
                        }
                        onSuccess(destination.toURI().toString(), destination.length())
                        return@launch
                    }
                }
            } catch (c: CancellationException) {
                if (pausedFlag.get()) onPaused()
                throw c
            } catch (t: Throwable) {
                if (pausedFlag.get()) {
                    onPaused()
                } else {
                    onFailure(t.message ?: "Download failed")
                }
            } finally {
                activeCall.getAndSet(null)?.cancel()
            }
        }
        return object : DownloadsTaskHandle {
            override fun cancel() {
                pausedFlag.set(true)
                activeCall.get()?.cancel()
                job.cancel()
            }
        }
    }

    actual fun restoreItem(item: DownloadItem): DownloadItem {
        if (item.status == DownloadStatus.Downloading) {
            val partial = File(DesktopStorageSupport.downloadsDir, "${item.fileName}.part")
            return item.copy(
                status = DownloadStatus.Paused,
                downloadedBytes = partial.takeIf { it.isFile }?.length() ?: item.downloadedBytes,
            )
        }
        return item
    }

    actual fun removeFile(localFileUri: String?): Boolean {
        val uri = localFileUri ?: return false
        return runCatching { File(URI(uri)).delete() }.getOrDefault(false)
    }

    actual fun removePartialFile(destinationFileName: String): Boolean =
        File(DesktopStorageSupport.downloadsDir, "$destinationFileName.part").delete()

    actual fun resolveLocalFileUri(localFileUri: String?, destinationFileName: String): String? {
        val f = localFileUri?.let { runCatching { File(URI(it)) }.getOrNull() }?.takeIf { it.isFile }
            ?: File(DesktopStorageSupport.downloadsDir, destinationFileName).takeIf { it.isFile }
        return f?.toURI()?.toString()
    }

    actual fun openDownloadsDirectory(): Boolean = runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(DesktopStorageSupport.downloadsDir)
            true
        } else false
    }.getOrDefault(false)
}
