package com.nuvio.app.features.downloads

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request

private val downloadDispatcher = okhttp3.Dispatcher().apply {
    maxRequests = 64
    maxRequestsPerHost = 32
}

internal val downloadHttpClient = OkHttpClient.Builder()
    .dispatcher(downloadDispatcher)
    .connectionPool(ConnectionPool(32, 2, TimeUnit.MINUTES))
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

internal class DownloadHttpException(val statusCode: Int) : IOException(
    when (statusCode) {
        401, 403 -> "Download failed: HTTP $statusCode (access denied or expired stream link)"
        404, 410 -> "Download failed: HTTP $statusCode (stream file not found or expired)"
        429 -> "Download failed: HTTP 429 (too many requests — rate limited)"
        in 500..599 -> "Download failed: HTTP $statusCode (server error)"
        else -> "Download failed: HTTP $statusCode"
    },
)

private const val DEFAULT_DOWNLOAD_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private const val MULTI_CONN_MIN_BYTES = 4L * 1024L * 1024L
private const val STREAM_BUFFER_BYTES = 1024 * 1024
private const val MAX_PARALLEL_CONNECTIONS = 64

private enum class ParallelAttemptResult {
    Completed,
    ServerIgnoredRange,
    UnsupportedFallback,
}

@Serializable
internal data class ParallelDownloadSegment(
    val start: Long,
    val current: Long,
    val end: Long,
)

@Serializable
internal data class ParallelDownloadMeta(
    val totalBytes: Long,
    val validator: String? = null,
    val segments: List<ParallelDownloadSegment>,
)

private val parallelMetaJson = Json { ignoreUnknownKeys = true }

internal fun parallelMetaFile(directory: File, fileName: String): File =
    File(directory, "$fileName.part.meta")

internal fun readParallelMeta(metaFile: File): ParallelDownloadMeta? =
    runCatching {
        if (!metaFile.isFile) return@runCatching null
        parallelMetaJson.decodeFromString<ParallelDownloadMeta>(metaFile.readText())
            .takeIf { it.totalBytes > 0L && it.segments.isNotEmpty() }
    }.getOrNull()

internal fun writeParallelMeta(metaFile: File, meta: ParallelDownloadMeta) {
    runCatching {
        val temp = File(metaFile.parentFile, "${metaFile.name}.tmp")
        temp.writeText(parallelMetaJson.encodeToString(meta))
        if (!temp.renameTo(metaFile)) {
            metaFile.writeText(parallelMetaJson.encodeToString(meta))
            temp.delete()
        }
    }
}

internal fun measurePartialDownloadedBytes(directory: File, fileName: String): Long {
    val partial = File(directory, "$fileName.part")
    if (!partial.isFile) return 0L
    val meta = readParallelMeta(parallelMetaFile(directory, fileName))
    if (meta != null && partial.length() == meta.totalBytes) {
        return meta.segments.sumOf { (it.current - it.start).coerceIn(0L, (it.end - it.start + 1L).coerceAtLeast(0L)) }
    }
    return partial.length().coerceAtLeast(0L)
}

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
            val metaFile = parallelMetaFile(directory, item.fileName)
            val savedMeta = readParallelMeta(metaFile)
            var skipParallelSplit = false
            var preservedOffset: Long? = null
            if (savedMeta != null && partial.isFile && partial.length() == savedMeta.totalBytes) {
                if (savedMeta.segments.all { it.current > it.end }) {
                    metaFile.delete()
                    onHeaders(savedMeta.totalBytes, savedMeta.validator ?: validator)
                    onProgress(savedMeta.totalBytes, savedMeta.totalBytes)
                    return@async partial
                }
                when (
                    tryParallelRangeDownload(
                        item = item,
                        partial = partial,
                        metaFile = metaFile,
                        totalBytes = savedMeta.totalBytes,
                        validator = savedMeta.validator ?: validator,
                        segments = savedMeta.segments.size,
                        existingMeta = savedMeta,
                        client = client,
                        onHeaders = onHeaders,
                        onProgress = onProgress,
                    )
                ) {
                    ParallelAttemptResult.Completed -> return@async partial
                    ParallelAttemptResult.ServerIgnoredRange,
                    ParallelAttemptResult.UnsupportedFallback -> {
                        // Server stopped honoring Range/If-Range; preserve contiguous prefix and fall back to single-stream.
                        preservedOffset = preserveContiguousProgressForSingleFallback(partial, metaFile)
                        skipParallelSplit = true
                    }
                }
            }
            var offset = preservedOffset ?: (partial.takeIf(File::isFile)?.length() ?: 0L)
            var restarted = false
            var activeValidator = validator
            var retriedWithoutIfRange = false

            while (true) {
                ensureActive()
                val request = Request.Builder().url(item.sourceUrl).apply {
                    item.sourceHeaders.forEach { (key, value) ->
                        if (!key.equals("Range", true) && !key.equals("If-Range", true) &&
                            !key.equals("Accept-Encoding", true)) header(key, value)
                    }
                    if (item.sourceHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                        header("User-Agent", DEFAULT_DOWNLOAD_USER_AGENT)
                    }
                    header("Accept-Encoding", "identity")
                    if (offset > 0L) {
                        header("Range", "bytes=$offset-")
                        activeValidator?.let { header("If-Range", it) }
                    }
                }.build()
                val call = client.newCall(request)
                activeCall.set(call)
                ensureActive()
                call.execute().use { response ->
                    if (response.code == 416 && offset > 0L && !restarted) {
                        val rangeTotal = response.header("Content-Range")
                            ?.substringAfter('/')
                            ?.toLongOrNull()
                        if (rangeTotal != null && rangeTotal == offset) {
                            onHeaders(rangeTotal, activeValidator)
                            onProgress(offset, rangeTotal)
                            return@async partial
                        }
                        offset = 0L
                        restarted = true
                        return@use
                    }
                    if (response.code == 200 && offset > 0L && activeValidator != null && !retriedWithoutIfRange) {
                        // Many streaming CDNs rotate edge ETags and return 200 when If-Range differs;
                        // retry once with pure Range before falling back to byte 0.
                        activeValidator = null
                        retriedWithoutIfRange = true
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

                    val segments = DownloadSettingsRepository.current.parallelConnections.coerceIn(1, MAX_PARALLEL_CONNECTIONS)
                    val acceptsRanges = response.header("Accept-Ranges").equals("bytes", ignoreCase = true)
                    if (!skipParallelSplit &&
                        offset == 0L &&
                        segments > 1 &&
                        acceptsRanges &&
                        totalBytes != null &&
                        totalBytes >= MULTI_CONN_MIN_BYTES
                    ) {
                        response.close()
                        val multiResult = tryParallelRangeDownload(
                            item = item,
                            partial = partial,
                            metaFile = metaFile,
                            totalBytes = totalBytes,
                            validator = responseValidator,
                            segments = segments,
                            existingMeta = null,
                            client = client,
                            onHeaders = onHeaders,
                            onProgress = onProgress,
                        )
                        if (multiResult == ParallelAttemptResult.Completed) return@async partial
                        offset = preserveContiguousProgressForSingleFallback(partial, metaFile)
                        skipParallelSplit = true
                        return@use
                    }

                    onHeaders(totalBytes, responseValidator)
                    var downloaded = startingBytes
                    onProgress(downloaded, totalBytes)
                    body.byteStream().use { input ->
                        FileOutputStream(partial, resumed && offset > 0L).use { output ->
                            val buffer = ByteArray(STREAM_BUFFER_BYTES)
                            var lastReportAt = 0L
                            try {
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
                            } finally {
                                runCatching { output.fd.sync() }
                            }
                            onProgress(downloaded, totalBytes)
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

private class ParallelRangeIgnoredException : IOException("Server returned HTTP 200 instead of 206")

private suspend fun tryParallelRangeDownload(
    item: DownloadItem,
    partial: File,
    metaFile: File,
    totalBytes: Long,
    validator: String?,
    segments: Int,
    existingMeta: ParallelDownloadMeta?,
    client: OkHttpClient,
    onHeaders: (totalBytes: Long?, validator: String?) -> Unit,
    onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
): ParallelAttemptResult {
    if (segments <= 1 || totalBytes < MULTI_CONN_MIN_BYTES) {
        return ParallelAttemptResult.UnsupportedFallback
    }
    onHeaders(totalBytes, validator)

    val initialSegments = if (existingMeta != null &&
        existingMeta.totalBytes == totalBytes &&
        existingMeta.segments.isNotEmpty()
    ) {
        existingMeta.segments
    } else {
        RandomAccessFile(partial, "rw").use { raf ->
            raf.setLength(totalBytes)
        }
        val chunkSize = totalBytes / segments
        (0 until segments).map { index ->
            val start = index * chunkSize
            val end = if (index == segments - 1) totalBytes - 1L else ((index + 1) * chunkSize) - 1L
            ParallelDownloadSegment(start = start, current = start, end = end)
        }
    }

    val currentValidator = (existingMeta?.validator ?: validator)?.takeIf { it.isNotBlank() }
    val segmentCursors = initialSegments.map { AtomicLong(it.current) }
    fun buildMetaSnapshot(): ParallelDownloadMeta = ParallelDownloadMeta(
        totalBytes = totalBytes,
        validator = currentValidator,
        segments = initialSegments.mapIndexed { idx, seg ->
            seg.copy(current = segmentCursors[idx].get().coerceIn(seg.start, seg.end + 1L))
        },
    )
    fun currentDownloadedBytes(): Long = initialSegments.indices.sumOf { idx ->
        val seg = initialSegments[idx]
        (segmentCursors[idx].get() - seg.start).coerceIn(0L, (seg.end - seg.start + 1L).coerceAtLeast(0L))
    }

    writeParallelMeta(metaFile, buildMetaSnapshot())
    onProgress(currentDownloadedBytes(), totalBytes)

    val lastReportAt = AtomicLong(0L)
    val lastMetaPersistAt = AtomicLong(0L)
    val metaWriteLock = Any()
    val segmentCalls = CopyOnWriteArrayList<Call>()
    val parentJob = currentCoroutineContext()[Job]
    val cancelHook = parentJob?.invokeOnCompletion { cause ->
        if (cause != null) {
            segmentCalls.forEach { call -> runCatching { call.cancel() } }
        }
    }

    return try {
        val segmentSemaphore = Semaphore(MAX_PARALLEL_CONNECTIONS)
        coroutineScope {
            initialSegments.mapIndexed { index, seg ->
                async(Dispatchers.IO) {
                    segmentSemaphore.withPermit {
                        var attempt = 0
                        var segmentValidator = currentValidator
                        var retriedSegmentWithoutIfRange = false
                        while (true) {
                            ensureActive()
                            val resumeFrom = segmentCursors[index].get()
                            if (resumeFrom > seg.end) return@withPermit
                            val req = Request.Builder().url(item.sourceUrl).apply {
                                item.sourceHeaders.forEach { (key, value) ->
                                    if (!key.equals("Range", true) && !key.equals("If-Range", true) &&
                                        !key.equals("Accept-Encoding", true)) header(key, value)
                                }
                                if (item.sourceHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                                    header("User-Agent", DEFAULT_DOWNLOAD_USER_AGENT)
                                }
                                header("Accept-Encoding", "identity")
                                header("Range", "bytes=$resumeFrom-${seg.end}")
                                segmentValidator?.let { header("If-Range", it) }
                            }.build()
                            val call = client.newCall(req)
                            segmentCalls.add(call)
                            try {
                                ensureActive()
                                call.execute().use { response ->
                                    if (response.code == 200) {
                                        if (segmentValidator != null && !retriedSegmentWithoutIfRange) {
                                            segmentValidator = null
                                            retriedSegmentWithoutIfRange = true
                                            return@use
                                        }
                                        throw ParallelRangeIgnoredException()
                                    }
                                    if (response.code != 206) throw DownloadHttpException(response.code)
                                    val contentRange = response.header("Content-Range")?.let(::parseDownloadContentRange)
                                    if (contentRange != null && contentRange.first != resumeFrom) {
                                        throw IOException("Segment range mismatch: expected $resumeFrom got ${contentRange.first}")
                                    }
                                    val body = response.body
                                    RandomAccessFile(partial, "rw").use { raf ->
                                        raf.seek(resumeFrom)
                                        val buffer = ByteArray(STREAM_BUFFER_BYTES / 2)
                                        try {
                                            body.byteStream().use { input ->
                                                while (true) {
                                                    ensureActive()
                                                    val read = input.read(buffer)
                                                    if (read == -1) break
                                                    val remaining = (seg.end - segmentCursors[index].get() + 1L).coerceAtLeast(0L)
                                                    if (remaining == 0L) break
                                                    val toWrite = read.toLong().coerceAtMost(remaining).toInt()
                                                    raf.write(buffer, 0, toWrite)
                                                    segmentCursors[index].addAndGet(toWrite.toLong())
                                                    val now = System.currentTimeMillis()
                                                    val prev = lastReportAt.get()
                                                    if (now - prev >= 150L && lastReportAt.compareAndSet(prev, now)) {
                                                        onProgress(currentDownloadedBytes().coerceAtMost(totalBytes), totalBytes)
                                                    }
                                                    val prevMeta = lastMetaPersistAt.get()
                                                    if (now - prevMeta >= 500L && lastMetaPersistAt.compareAndSet(prevMeta, now)) {
                                                        synchronized(metaWriteLock) {
                                                            writeParallelMeta(metaFile, buildMetaSnapshot())
                                                        }
                                                    }
                                                }
                                            }
                                        } finally {
                                            runCatching { raf.fd.sync() }
                                        }
                                    }
                                }
                                if (segmentCursors[index].get() <= seg.end) {
                                    throw IOException("Segment ended early at ${segmentCursors[index].get()} <= ${seg.end}")
                                }
                                return@withPermit
                            } catch (error: Throwable) {
                                if (error is CancellationException || error is ParallelRangeIgnoredException) throw error
                                ensureActive()
                                val transient = when (error) {
                                    is DownloadHttpException -> error.statusCode == 408 || error.statusCode == 429 || error.statusCode in 500..599
                                    is IOException -> true
                                    else -> false
                                }
                                if (!transient || attempt >= 2) throw error
                                attempt++
                                delay(350L * attempt)
                            } finally {
                                segmentCalls.remove(call)
                                runCatching { call.cancel() }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        val allDone = initialSegments.indices.all { idx -> segmentCursors[idx].get() > initialSegments[idx].end }
        if (!allDone || partial.length() != totalBytes) {
            synchronized(metaWriteLock) {
                writeParallelMeta(metaFile, buildMetaSnapshot())
            }
            throw IOException("Parallel download incomplete: ${currentDownloadedBytes()} / $totalBytes")
        }
        metaFile.delete()
        onProgress(totalBytes, totalBytes)
        ParallelAttemptResult.Completed
    } catch (error: Throwable) {
        segmentCalls.forEach { call -> runCatching { call.cancel() } }
        // PAUSE != CANCEL != DELETE: preserve .part and .part.meta so resume continues from exact byte offsets.
        synchronized(metaWriteLock) {
            writeParallelMeta(metaFile, buildMetaSnapshot())
        }
        when {
            error is CancellationException -> throw error
            error is ParallelRangeIgnoredException -> ParallelAttemptResult.ServerIgnoredRange
            existingMeta == null -> ParallelAttemptResult.UnsupportedFallback
            error is Exception -> throw error
            else -> throw IOException(error.message ?: "Parallel download failed", error)
        }
    } finally {
        cancelHook?.dispose()
    }
}

internal fun parseDownloadContentRange(value: String): Pair<Long, Long?>? {
    val match = Regex("bytes (\\d+)-(\\d+)/(\\d+|\\*)").matchEntire(value.trim()) ?: return null
    val start = match.groupValues[1].toLongOrNull() ?: return null
    val end = match.groupValues[2].toLongOrNull() ?: return null
    val total = match.groupValues[3].toLongOrNull()
    return start to total
}

private fun preserveContiguousProgressForSingleFallback(partial: File, metaFile: File): Long {
    val meta = readParallelMeta(metaFile)
    val contiguous = if (meta != null && partial.isFile) {
        var offset = 0L
        for (seg in meta.segments.sortedBy { it.start }) {
            if (seg.start != offset) break
            val segDone = seg.current.coerceIn(seg.start, seg.end + 1L)
            offset = segDone
            if (segDone <= seg.end) break
        }
        runCatching {
            RandomAccessFile(partial, "rw").use { raf ->
                if (raf.length() > offset) raf.setLength(offset)
            }
        }
        offset
    } else {
        partial.takeIf(File::isFile)?.length() ?: 0L
    }
    metaFile.delete()
    return contiguous
}
