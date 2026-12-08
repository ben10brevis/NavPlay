package com.nuvio.app.features.downloads

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request

internal val downloadHttpClient = OkHttpClient.Builder()
    .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
    .connectTimeout(60, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(60, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

internal class DownloadHttpException(val statusCode: Int) : IOException("Download failed: HTTP $statusCode")

private const val MULTI_CONN_MIN_BYTES = 4L * 1024L * 1024L
private const val STREAM_BUFFER_BYTES = 256 * 1024

internal suspend fun transferAndroidDownload(
    item: DownloadItem,
    directory: File,
    validator: String?,
    client: OkHttpClient = downloadHttpClient,
    onHeaders: (totalBytes: Long?, validator: String?) -> Unit,
    onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
): File = coroutineScope {
    val activeCall = AtomicReference<Call?>()
    val transfer = async(Dispatchers.IO) {
        try {
            require(File(item.fileName).name == item.fileName && item.fileName.isNotBlank())
            check(directory.isDirectory || directory.mkdirs()) { "Cannot create downloads directory" }
            val partial = File(directory, "${item.fileName}.part")
            var offset = partial.takeIf(File::isFile)?.length() ?: 0L
            var restarted = false

            // Try fast 4-connection parallel HTTP Range download on fresh transfers
            if (offset == 0L) {
                val multiResult = tryParallelRangeDownload(
                    item = item,
                    partial = partial,
                    client = client,
                    onHeaders = onHeaders,
                    onProgress = onProgress,
                )
                if (multiResult) return@async partial
            }

            while (true) {
                ensureActive()
                val request = Request.Builder().url(item.sourceUrl).apply {
                    item.sourceHeaders.forEach { (key, value) ->
                        if (!key.equals("Range", true) && !key.equals("If-Range", true) &&
                            !key.equals("Accept-Encoding", true)) header(key, value)
                    }
                    header("Accept-Encoding", "identity")
                    if (offset > 0L) {
                        header("Range", "bytes=$offset-")
                        validator?.let { header("If-Range", it) }
                    }
                }.build()
                val call = client.newCall(request)
                activeCall.set(call)
                ensureActive()
                call.execute().use { response ->
                    if (response.code == 416 && offset > 0L && !restarted) {
                        offset = 0L
                        restarted = true
                        return@use
                    }
                    if (!response.isSuccessful) throw DownloadHttpException(response.code)
                    val range = response.header("Content-Range")?.let(::parseDownloadContentRange)
                    val resumed = response.code == 206
                    if (resumed && (range == null || range.first != offset)) {
                        throw IOException("Server returned an invalid download range")
                    }
                    val startingBytes = if (resumed) offset else 0L
                    val body = response.body ?: throw IOException("Download response is empty")
                    val contentLength = body.contentLength().takeIf { it >= 0L }
                    val totalBytes = range?.second ?: contentLength?.let { startingBytes + it }
                    val responseValidator = response.header("ETag")?.takeUnless { it.startsWith("W/") }
                        ?: response.header("Last-Modified")
                    onHeaders(totalBytes, responseValidator)
                    var downloaded = startingBytes
                    onProgress(downloaded, totalBytes)
                    body.byteStream().use { input ->
                        FileOutputStream(partial, resumed && offset > 0L).use { output ->
                            val buffer = ByteArray(STREAM_BUFFER_BYTES)
                            var lastReportAt = 0L
                            while (true) {
                                ensureActive()
                                val size = input.read(buffer)
                                if (size == -1) break
                                output.write(buffer, 0, size)
                                downloaded += size
                                val now = System.currentTimeMillis()
                                if (now - lastReportAt >= 150L) {
                                    lastReportAt = now
                                    onProgress(downloaded, totalBytes)
                                }
                            }
                            onProgress(downloaded, totalBytes)
                            output.fd.sync()
                        }
                    }
                    ensureActive()
                    if (totalBytes != null && downloaded != totalBytes) {
                        throw IOException("Download ended before all bytes were received")
                    }
                    return@async partial
                }
            }
            @Suppress("UNREACHABLE_CODE")
            partial
        } catch (error: Exception) {
            // Closing a cancelled HTTP call throws IOException from its blocking read.
            ensureActive()
            throw error
        }
    }
    try {
        transfer.await()
    } finally {
        activeCall.get()?.cancel()
    }
}

private suspend fun tryParallelRangeDownload(
    item: DownloadItem,
    partial: File,
    client: OkHttpClient,
    onHeaders: (totalBytes: Long?, validator: String?) -> Unit,
    onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
): Boolean {
    val probeRequest = Request.Builder()
        .url(item.sourceUrl)
        .apply {
            item.sourceHeaders.forEach { (key, value) ->
                if (!key.equals("Range", true) && !key.equals("If-Range", true) &&
                    !key.equals("Accept-Encoding", true)) header(key, value)
            }
            header("Accept-Encoding", "identity")
            header("Range", "bytes=0-0")
        }
        .build()

    val probe = runCatching {
        client.newCall(probeRequest).execute().use { response ->
            if (response.code != 206) return false
            val range = response.header("Content-Range")?.let(::parseDownloadContentRange) ?: return false
            val total = range.second ?: return false
            if (total < MULTI_CONN_MIN_BYTES) return false
            val validator = response.header("ETag")?.takeUnless { it.startsWith("W/") }
                ?: response.header("Last-Modified")
            total to validator
        }
    }.getOrNull() ?: return false

    val (totalBytes, validator) = probe
    onHeaders(totalBytes, validator)

    RandomAccessFile(partial, "rw").use { raf ->
        raf.setLength(totalBytes)
    }

    val downloaded = AtomicLong(0L)
    val lastReportAt = AtomicLong(0L)
    val segments = DownloadSettingsRepository.current.parallelConnections.coerceIn(1, 4)
    if (segments <= 1) return false
    val chunkSize = totalBytes / segments

    return runCatching {
        coroutineScope {
            (0 until segments).map { index ->
                val start = index * chunkSize
                val end = if (index == segments - 1) totalBytes - 1L else ((index + 1) * chunkSize) - 1L
                async(Dispatchers.IO) {
                    val req = Request.Builder().url(item.sourceUrl).apply {
                        item.sourceHeaders.forEach { (key, value) ->
                            if (!key.equals("Range", true) && !key.equals("If-Range", true) &&
                                !key.equals("Accept-Encoding", true)) header(key, value)
                        }
                        header("Accept-Encoding", "identity")
                        header("Range", "bytes=$start-$end")
                        validator?.let { header("If-Range", it) }
                    }.build()
                    client.newCall(req).execute().use { response ->
                        if (response.code != 206) throw IOException("Segment HTTP ${response.code}")
                        val body = response.body ?: throw IOException("Empty segment body")
                        RandomAccessFile(partial, "rw").use { raf ->
                            raf.seek(start)
                            val buffer = ByteArray(STREAM_BUFFER_BYTES / 2)
                            body.byteStream().use { input ->
                                while (true) {
                                    ensureActive()
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    raf.write(buffer, 0, read)
                                    val currentTotal = downloaded.addAndGet(read.toLong())
                                    val now = System.currentTimeMillis()
                                    val prev = lastReportAt.get()
                                    if (now - prev >= 150L && lastReportAt.compareAndSet(prev, now)) {
                                        onProgress(currentTotal.coerceAtMost(totalBytes), totalBytes)
                                    }
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        onProgress(totalBytes, totalBytes)
        true
    }.getOrElse { error ->
        partial.delete()
        if (error is kotlinx.coroutines.CancellationException) throw error
        false
    }
}

internal fun parseDownloadContentRange(value: String): Pair<Long, Long?>? {
    val match = Regex("bytes (\\d+)-(\\d+)/(\\d+|\\*)").matchEntire(value.trim()) ?: return null
    val start = match.groupValues[1].toLongOrNull() ?: return null
    val end = match.groupValues[2].toLongOrNull() ?: return null
    val total = match.groupValues[3].toLongOrNull()
    return start to total
}
