package com.nuvio.app.features.downloads

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidDownloadTransferTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun resumesPartialFileWithRangeAndValidator(): Unit = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 5-10/11")
                .setHeader("ETag", "\"version-1\"").setBody(" world"))
            val directory = temporary.newFolder()
            File(directory, "video.mkv.part").writeText("hello")

            val output = transferAndroidDownload(downloadItem(server.url("/video").toString()), directory,
                "\"version-1\"", onHeaders = { _, _ -> }, onProgress = { _, _ -> })

            assertEquals("hello world", output.readText())
            val request = server.takeRequest()
            assertEquals("bytes=5-", request.getHeader("Range"))
            assertEquals("\"version-1\"", request.getHeader("If-Range"))
            assertEquals("identity", request.getHeader("Accept-Encoding"))
            assertEquals("Bearer test", request.getHeader("Authorization"))
        }
    }

    @Test
    fun ignoredRangeRestartsInsteadOfAppending(): Unit = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("new file"))
            val directory = temporary.newFolder()
            File(directory, "video.mkv.part").writeText("old prefix")
            val output = transferAndroidDownload(downloadItem(server.url("/video").toString()), directory,
                null, onHeaders = { _, _ -> }, onProgress = { _, _ -> })
            assertEquals("new file", output.readText())
        }
    }

    @Test
    fun unsatisfiedRangeRetriesFromZero(): Unit = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(416))
            server.enqueue(MockResponse().setBody("replacement"))
            val directory = temporary.newFolder()
            File(directory, "video.mkv.part").writeText("old prefix")
            val output = transferAndroidDownload(downloadItem(server.url("/video").toString()), directory,
                null, onHeaders = { _, _ -> }, onProgress = { _, _ -> })
            assertEquals("replacement", output.readText())
            assertEquals("bytes=10-", server.takeRequest().getHeader("Range"))
            assertNull(server.takeRequest().getHeader("Range"))
        }
    }

    @Test
    fun mismatchedRangeDoesNotCorruptThePartialFile(): Unit = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 2-4/5").setBody("bad"))
            val directory = temporary.newFolder()
            val partial = File(directory, "video.mkv.part").apply { writeText("hello") }
            assertFailsWith<IOException> {
                transferAndroidDownload(downloadItem(server.url("/video").toString()), directory,
                    null, onHeaders = { _, _ -> }, onProgress = { _, _ -> })
            }
            assertEquals("hello", partial.readText())
        }
    }

    @Test
    fun truncatedResponseNeverBecomesCompletedFile(): Unit = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("abcdefghij").setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
            val directory = temporary.newFolder()
            assertFailsWith<IOException> {
                transferAndroidDownload(downloadItem(server.url("/video").toString()), directory,
                    null, onHeaders = { _, _ -> }, onProgress = { _, _ -> })
            }
            assertFalse(File(directory, "video.mkv").exists())
            assertTrue(File(directory, "video.mkv.part").length() < 10)
        }
    }

    @Test
    fun cancellationClosesBlockedSocketPromptlyAndKeepsPartialBytes(): Unit = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("abcdefghij").throttleBody(1, 10, TimeUnit.SECONDS))
            val directory = temporary.newFolder()
            val task = async(Dispatchers.Default) {
                transferAndroidDownload(downloadItem(server.url("/video").toString()), directory,
                    null, onHeaders = { _, _ -> }, onProgress = { _, _ -> })
            }
            withContext(Dispatchers.IO) { server.takeRequest(5, TimeUnit.SECONDS) }
            withTimeout(5_000) {
                while (File(directory, "video.mkv.part").length() == 0L) delay(10)
            }
            withTimeout(2_000) { task.cancelAndJoin() }
            assertEquals(1L, File(directory, "video.mkv.part").length())
            assertFalse(File(directory, "video.mkv").exists())
        }
    }

    @Test
    fun retryPolicyDistinguishesTransientAndPermanentFailures() {
        assertTrue(shouldRetryAndroidDownload(IOException("connection lost"), 0))
        assertTrue(shouldRetryAndroidDownload(DownloadHttpException(503), 0))
        assertTrue(shouldRetryAndroidDownload(DownloadHttpException(429), 0))
        assertFalse(shouldRetryAndroidDownload(DownloadHttpException(403), 0))
        assertFalse(shouldRetryAndroidDownload(IOException("connection lost"), 4))
    }

    @Test
    fun http403And404ProduceClearMessagesAndFollowRedirectsWithFallbackUserAgent(): Unit = runBlocking {
        assertTrue(DownloadHttpException(403).message.orEmpty().contains("403"))
        assertTrue(DownloadHttpException(404).message.orEmpty().contains("404"))

        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/final.mkv"))
            server.enqueue(MockResponse().setBody("redirected-ok"))
            val directory = temporary.newFolder()
            val output = transferAndroidDownload(
                downloadItem(server.url("/start").toString()),
                directory,
                null,
                onHeaders = { _, _ -> },
                onProgress = { _, _ -> },
            )
            assertEquals("redirected-ok", output.readText())
            val firstReq = server.takeRequest()
            assertTrue(!firstReq.getHeader("User-Agent").isNullOrBlank())
        }
    }

    @Test
    fun singleConnectionModeDoesNotPreallocatePartialFile(): Unit = runBlocking {
        val original = DownloadSettingsRepository.current
        try {
            DownloadSettingsRepository.update { it.copy(parallelConnections = 1) }
            MockWebServer().use { server ->
                val payload = "0123456789".repeat(20)
                server.enqueue(MockResponse().setResponseCode(200).setBody(payload))
                val directory = temporary.newFolder()
                val progressTicks = mutableListOf<Pair<Long, Long?>>()
                val output = transferAndroidDownload(
                    downloadItem(server.url("/video.mkv").toString()),
                    directory,
                    null,
                    onHeaders = { _, _ -> },
                    onProgress = { bytes, total -> progressTicks.add(bytes to total) },
                )
                assertEquals(payload, output.readText())
                assertEquals(1, server.requestCount)
                assertTrue(progressTicks.last().first == payload.length.toLong())
            }
        } finally {
            DownloadSettingsRepository.update { original }
        }
    }

    @Test
    fun parallelDownloadPausePreservesPartAndMetaAndResumesFromExactOffsets(): Unit = runBlocking {
        val original = DownloadSettingsRepository.current
        try {
            DownloadSettingsRepository.update { it.copy(parallelConnections = 2) }
            val totalSize = 5 * 1024 * 1024 // 5 MB (> MULTI_CONN_MIN_BYTES)
            val payload = ByteArray(totalSize) { (it % 251).toByte() }
            val dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
                override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                    val rangeHeader = request.getHeader("Range")
                    if (rangeHeader == null) {
                        return MockResponse()
                            .setResponseCode(200)
                            .setHeader("Accept-Ranges", "bytes")
                            .setHeader("ETag", "\"v-parallel-1\"")
                            .setHeader("Content-Length", totalSize.toString())
                            .setBody(okio.Buffer().write(payload))
                    }
                    val match = Regex("bytes=(\\d+)-(\\d*)").matchEntire(rangeHeader)
                        ?: return MockResponse().setResponseCode(416)
                    val start = match.groupValues[1].toInt()
                    val end = match.groupValues[2].toIntOrNull() ?: (totalSize - 1)
                    val slice = payload.copyOfRange(start, end + 1)
                    return MockResponse()
                        .setResponseCode(206)
                        .setHeader("Accept-Ranges", "bytes")
                        .setHeader("ETag", "\"v-parallel-1\"")
                        .setHeader("Content-Range", "bytes $start-$end/$totalSize")
                        .setHeader("Content-Length", slice.size.toString())
                        .setBody(okio.Buffer().write(slice))
                        .throttleBody(256L * 1024L, 250, TimeUnit.MILLISECONDS)
                }
            }

            MockWebServer().use { server ->
                server.dispatcher = dispatcher
                val directory = temporary.newFolder()
                val item = downloadItem(server.url("/movie.mkv").toString()).copy(fileName = "movie.mkv")

                val firstAttempt = async(Dispatchers.Default) {
                    transferAndroidDownload(
                        item = item,
                        directory = directory,
                        validator = null,
                        onHeaders = { _, _ -> },
                        onProgress = { _, _ -> },
                    )
                }
                val metaFile = parallelMetaFile(directory, "movie.mkv")
                withTimeout(5_000) {
                    while (measurePartialDownloadedBytes(directory, "movie.mkv") < 512 * 1024L) {
                        delay(25)
                    }
                }
                withTimeout(3_000) { firstAttempt.cancelAndJoin() }

                val partial = File(directory, "movie.mkv.part")
                assertTrue(partial.isFile, "PAUSE must preserve .part file")
                assertTrue(metaFile.isFile, "PAUSE must preserve .part.meta file")
                val pausedBytes = measurePartialDownloadedBytes(directory, "movie.mkv")
                assertTrue(pausedBytes >= 512 * 1024L && pausedBytes < totalSize.toLong(), "pausedBytes=$pausedBytes")

                // Second attempt resumes from exact segment offsets in .part.meta
                val resumedProgress = mutableListOf<Long>()
                val completedFile = transferAndroidDownload(
                    item = item,
                    directory = directory,
                    validator = "\"v-parallel-1\"",
                    onHeaders = { _, _ -> },
                    onProgress = { bytes, _ -> resumedProgress.add(bytes) },
                )

                assertTrue(resumedProgress.first() >= pausedBytes, "Resume must start from >= pausedBytes ($pausedBytes), got ${resumedProgress.first()}")
                assertFalse(metaFile.exists(), ".part.meta should be removed after completion")
                assertEquals(totalSize.toLong(), completedFile.length())
                assertTrue(completedFile.readBytes().contentEquals(payload))
            }
        } finally {
            DownloadSettingsRepository.update { original }
        }
    }

    @Test
    fun parallelResumeFailurePreservesPartialProgressWithoutRestartingFromZero(): Unit = runBlocking {
        val original = DownloadSettingsRepository.current
        try {
            DownloadSettingsRepository.update { it.copy(parallelConnections = 2) }
            val totalSize = 5 * 1024 * 1024
            val payload = ByteArray(totalSize) { (it % 251).toByte() }
            var failAllRangeRequests = false
            val dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
                override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                    val rangeHeader = request.getHeader("Range")
                    if (rangeHeader == null) {
                        return MockResponse()
                            .setResponseCode(200)
                            .setHeader("Accept-Ranges", "bytes")
                            .setHeader("ETag", "\"v-keep-progress\"")
                            .setHeader("Content-Length", totalSize.toString())
                            .setBody(okio.Buffer().write(payload))
                    }
                    if (failAllRangeRequests) {
                        return MockResponse().setResponseCode(503)
                    }
                    val match = Regex("bytes=(\\d+)-(\\d*)").matchEntire(rangeHeader)
                        ?: return MockResponse().setResponseCode(416)
                    val start = match.groupValues[1].toInt()
                    val end = match.groupValues[2].toIntOrNull() ?: (totalSize - 1)
                    val slice = payload.copyOfRange(start, end + 1)
                    return MockResponse()
                        .setResponseCode(206)
                        .setHeader("Accept-Ranges", "bytes")
                        .setHeader("ETag", "\"v-keep-progress\"")
                        .setHeader("Content-Range", "bytes $start-$end/$totalSize")
                        .setHeader("Content-Length", slice.size.toString())
                        .setBody(okio.Buffer().write(slice))
                        .throttleBody(256L * 1024L, 250, TimeUnit.MILLISECONDS)
                }
            }

            MockWebServer().use { server ->
                server.dispatcher = dispatcher
                val directory = temporary.newFolder()
                val item = downloadItem(server.url("/movie.mkv").toString()).copy(fileName = "movie.mkv")

                val firstAttempt = async(Dispatchers.Default) {
                    transferAndroidDownload(
                        item = item,
                        directory = directory,
                        validator = null,
                        onHeaders = { _, _ -> },
                        onProgress = { _, _ -> },
                    )
                }
                withTimeout(5_000) {
                    while (measurePartialDownloadedBytes(directory, "movie.mkv") < 512 * 1024L) {
                        delay(25)
                    }
                }
                withTimeout(3_000) { firstAttempt.cancelAndJoin() }
                val pausedBytes = measurePartialDownloadedBytes(directory, "movie.mkv")

                // Even if resume encounters persistent 503 errors, it must NOT reset to 0% or wipe .part/.part.meta
                failAllRangeRequests = true
                val failedResumeProgress = mutableListOf<Long>()
                assertFailsWith<IOException> {
                    transferAndroidDownload(
                        item = item,
                        directory = directory,
                        validator = "\"v-keep-progress\"",
                        onHeaders = { _, _ -> },
                        onProgress = { bytes, _ -> failedResumeProgress.add(bytes) },
                    )
                }
                assertTrue(failedResumeProgress.all { it >= pausedBytes }, "Progress must never reset to 0: $failedResumeProgress")
                assertTrue(parallelMetaFile(directory, "movie.mkv").isFile)
                assertTrue(measurePartialDownloadedBytes(directory, "movie.mkv") >= pausedBytes)

                // Recovering afterward resumes cleanly from pausedBytes to 100%
                failAllRangeRequests = false
                val recoveredProgress = mutableListOf<Long>()
                val completedFile = transferAndroidDownload(
                    item = item,
                    directory = directory,
                    validator = "\"v-keep-progress\"",
                    onHeaders = { _, _ -> },
                    onProgress = { bytes, _ -> recoveredProgress.add(bytes) },
                )
                assertTrue(recoveredProgress.first() >= pausedBytes)
                assertEquals(totalSize.toLong(), completedFile.length())
                assertTrue(completedFile.readBytes().contentEquals(payload))
            }
        } finally {
            DownloadSettingsRepository.update { original }
        }
    }

    @Test
    fun parallelResumeRecoversFromTransientSegmentFailure(): Unit = runBlocking {
        val original = DownloadSettingsRepository.current
        try {
            DownloadSettingsRepository.update { it.copy(parallelConnections = 2) }
            val totalSize = 5 * 1024 * 1024
            val payload = ByteArray(totalSize) { (it % 251).toByte() }
            val rangeAttempts = java.util.concurrent.atomic.AtomicInteger(0)
            var injectTransientFailure = false
            val dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
                override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                    val rangeHeader = request.getHeader("Range")
                    if (rangeHeader == null) {
                        return MockResponse()
                            .setResponseCode(200)
                            .setHeader("Accept-Ranges", "bytes")
                            .setHeader("ETag", "\"v-transient\"")
                            .setHeader("Content-Length", totalSize.toString())
                            .setBody(okio.Buffer().write(payload))
                    }
                    if (injectTransientFailure && rangeAttempts.incrementAndGet() == 1) {
                        return MockResponse().setResponseCode(429)
                    }
                    val match = Regex("bytes=(\\d+)-(\\d*)").matchEntire(rangeHeader)
                        ?: return MockResponse().setResponseCode(416)
                    val start = match.groupValues[1].toInt()
                    val end = match.groupValues[2].toIntOrNull() ?: (totalSize - 1)
                    val slice = payload.copyOfRange(start, end + 1)
                    return MockResponse()
                        .setResponseCode(206)
                        .setHeader("Accept-Ranges", "bytes")
                        .setHeader("ETag", "\"v-transient\"")
                        .setHeader("Content-Range", "bytes $start-$end/$totalSize")
                        .setHeader("Content-Length", slice.size.toString())
                        .setBody(okio.Buffer().write(slice))
                        .throttleBody(256L * 1024L, 200, TimeUnit.MILLISECONDS)
                }
            }

            MockWebServer().use { server ->
                server.dispatcher = dispatcher
                val directory = temporary.newFolder()
                val item = downloadItem(server.url("/movie.mkv").toString()).copy(fileName = "movie.mkv")

                val firstAttempt = async(Dispatchers.Default) {
                    transferAndroidDownload(
                        item = item,
                        directory = directory,
                        validator = null,
                        onHeaders = { _, _ -> },
                        onProgress = { _, _ -> },
                    )
                }
                withTimeout(5_000) {
                    while (measurePartialDownloadedBytes(directory, "movie.mkv") < 512 * 1024L) {
                        delay(25)
                    }
                }
                withTimeout(3_000) { firstAttempt.cancelAndJoin() }
                val pausedBytes = measurePartialDownloadedBytes(directory, "movie.mkv")

                injectTransientFailure = true
                val resumedProgress = mutableListOf<Long>()
                val completedFile = transferAndroidDownload(
                    item = item,
                    directory = directory,
                    validator = "\"v-transient\"",
                    onHeaders = { _, _ -> },
                    onProgress = { bytes, _ -> resumedProgress.add(bytes) },
                )
                assertTrue(resumedProgress.all { it >= pausedBytes }, "Transient segment 429 must retry in-place, not reset to 0: $resumedProgress")
                assertEquals(totalSize.toLong(), completedFile.length())
                assertTrue(completedFile.readBytes().contentEquals(payload))
            }
        } finally {
            DownloadSettingsRepository.update { original }
        }
    }
}

internal fun downloadItem(url: String = "https://example.com/video.mkv", id: String = "test-download") = DownloadItem(
    id = id,
    contentType = "movie",
    parentMetaId = "test-movie",
    parentMetaType = "movie",
    videoId = "test-movie",
    title = "Download test",
    streamTitle = "Test video",
    providerName = "Test",
    sourceUrl = url,
    sourceHeaders = mapOf("Authorization" to "Bearer test"),
    fileName = "video.mkv",
    status = DownloadStatus.Downloading,
    createdAtEpochMs = 1L,
    updatedAtEpochMs = 1L,
)
