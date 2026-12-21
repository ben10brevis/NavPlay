package com.nuvio.app.features.navtune.engine

import android.content.Context
import com.nuvio.app.features.navtune.NavTuneAudioQuality
import com.nuvio.app.features.navtune.NavTuneDownloadItem
import com.nuvio.app.features.navtune.NavTuneDownloadStatus
import com.nuvio.app.features.navtune.NavTuneSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

internal object NavTuneDownloadManager {
    private const val PREFS_NAME = "navtune_downloads_prefs"
    private const val KEY_INDEX = "downloads_index"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _downloads = MutableStateFlow<List<NavTuneDownloadItem>>(emptyList())
    val downloads: StateFlow<List<NavTuneDownloadItem>> = _downloads.asStateFlow()

    private var appContext: Context? = null
    private var downloadDir: File? = null

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        downloadDir = File(context.filesDir, "navtune_downloads").apply { mkdirs() }
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_INDEX, null)
        if (!raw.isNullOrBlank()) {
            val loaded = runCatching { json.decodeFromString<List<NavTuneDownloadItem>>(raw) }.getOrDefault(emptyList())
            _downloads.value = loaded.map { item ->
                if (item.status == NavTuneDownloadStatus.DOWNLOADING || item.status == NavTuneDownloadStatus.QUEUED) {
                    item.copy(status = NavTuneDownloadStatus.PAUSED)
                } else {
                    item
                }
            }
        }
    }

    fun getOfflineFilePath(songId: String): String? {
        val item = _downloads.value.firstOrNull {
            it.song.id == songId && it.status == NavTuneDownloadStatus.COMPLETED
        } ?: return null
        val path = item.localFilePath ?: return null
        return path.takeIf { File(it).isFile && File(it).length() > 0L }
    }

    fun startDownload(song: NavTuneSong, quality: NavTuneAudioQuality) {
        val existing = _downloads.value.firstOrNull { it.song.id == song.id }
        if (existing?.status == NavTuneDownloadStatus.COMPLETED && getOfflineFilePath(song.id) != null) {
            return // Duplicate prevention: already downloaded
        }
        if (activeJobs[song.id]?.isActive == true) return

        upsertItem(
            NavTuneDownloadItem(
                song = song,
                status = NavTuneDownloadStatus.QUEUED,
                progress = existing?.progress ?: 0f,
                downloadedBytes = existing?.downloadedBytes ?: 0L,
                totalBytes = existing?.totalBytes ?: 0L,
            ),
        )
        launchDownloadJob(song, quality)
    }

    fun pauseDownload(songId: String) {
        activeJobs.remove(songId)?.cancel()
        updateItem(songId) { it.copy(status = NavTuneDownloadStatus.PAUSED) }
    }

    fun resumeDownload(songId: String, quality: NavTuneAudioQuality) {
        val item = _downloads.value.firstOrNull { it.song.id == songId } ?: return
        if (item.status == NavTuneDownloadStatus.COMPLETED) return
        if (activeJobs[songId]?.isActive == true) return
        launchDownloadJob(item.song, quality)
    }

    fun cancelDownload(songId: String) {
        activeJobs.remove(songId)?.cancel()
        val item = _downloads.value.firstOrNull { it.song.id == songId }
        if (item?.status != NavTuneDownloadStatus.COMPLETED) {
            downloadDir?.let { dir ->
                File(dir, "$songId.part").delete()
                File(dir, "$songId.m4a").delete()
            }
            _downloads.update { list -> list.filterNot { it.song.id == songId } }
            persist()
        }
    }

    fun deleteDownload(songId: String) {
        activeJobs.remove(songId)?.cancel()
        val item = _downloads.value.firstOrNull { it.song.id == songId }
        item?.localFilePath?.let { File(it).delete() }
        downloadDir?.let { File(it, "$songId.part").delete() }
        _downloads.update { list -> list.filterNot { it.song.id == songId } }
        persist()
    }

    fun getTotalSizeBytes(): Long {
        return downloadDir?.listFiles()?.sumOf { it.length() } ?: 0L
    }

    private fun launchDownloadJob(song: NavTuneSong, quality: NavTuneAudioQuality) {
        val job = scope.launch {
            try {
                updateItem(song.id) { it.copy(status = NavTuneDownloadStatus.DOWNLOADING, errorMessage = null) }
                val stream = NavTuneInnertubeClient.resolveAudioStream(song.id, quality.maxKbps).getOrThrow()
                val dir = downloadDir ?: throw IllegalStateException("Download directory unavailable")
                val ext = if (stream.mimeType.contains("webm", ignoreCase = true)) "webm" else "m4a"
                val partFile = File(dir, "${song.id}.part")
                val finalFile = File(dir, "${song.id}.$ext")
                val existingBytes = if (partFile.exists()) partFile.length() else 0L

                val reqBuilder = Request.Builder().url(stream.url)
                stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                NavTuneInnertubeClient.okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty response body")
                    val append = response.code == 206 && existingBytes > 0L
                    val contentLen = body.contentLength().coerceAtLeast(0L)
                    val total = if (append) existingBytes + contentLen else contentLen

                    var written = if (append) existingBytes else 0L
                    FileOutputStream(partFile, append).use { out ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(16 * 1024)
                            while (isActive) {
                                val read = input.read(buf)
                                if (read == -1) break
                                out.write(buf, 0, read)
                                written += read
                                val pct = if (total > 0L) (written.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                updateItem(song.id) {
                                    it.copy(
                                        status = NavTuneDownloadStatus.DOWNLOADING,
                                        progress = pct,
                                        downloadedBytes = written,
                                        totalBytes = total,
                                    )
                                }
                            }
                        }
                    }
                    if (!isActive) return@use
                    if (finalFile.exists()) finalFile.delete()
                    partFile.renameTo(finalFile)
                    updateItem(song.id) {
                        it.copy(
                            status = NavTuneDownloadStatus.COMPLETED,
                            progress = 1f,
                            downloadedBytes = finalFile.length(),
                            totalBytes = finalFile.length(),
                            localFilePath = finalFile.absolutePath,
                            errorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateItem(song.id) {
                    it.copy(
                        status = NavTuneDownloadStatus.FAILED,
                        errorMessage = e.message ?: "Download failed",
                    )
                }
            } finally {
                activeJobs.remove(song.id)
            }
        }
        activeJobs[song.id] = job
    }

    private fun upsertItem(item: NavTuneDownloadItem) {
        _downloads.update { list ->
            val filtered = list.filterNot { it.song.id == item.song.id }
            listOf(item) + filtered
        }
        persist()
    }

    private fun updateItem(songId: String, transform: (NavTuneDownloadItem) -> NavTuneDownloadItem) {
        _downloads.update { list ->
            list.map { if (it.song.id == songId) transform(it) else it }
        }
        persist()
    }

    private fun persist() {
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
        runCatching {
            prefs.edit().putString(KEY_INDEX, json.encodeToString(_downloads.value)).apply()
        }
    }
}
