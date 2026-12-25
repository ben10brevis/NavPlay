package com.nuvio.app.features.downloads

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PersistableBundle
import android.os.StatFs
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool

internal class AndroidDownloadScheduler(val context: Context) {
    init {
        DownloadSettingsStorage.initialize(context.applicationContext)
    }

    val store = AndroidDownloadStore(File(context.filesDir, "download-transfers"))
    val directory: File get() = resolveAndroidDownloadsDirectory(context)
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val immediateJobs = ConcurrentHashMap<String, kotlinx.coroutines.Job>()
    private val inFlightFileNames = ConcurrentHashMap.newKeySet<String>()
    private val activeDownloadsSemaphore = Semaphore(MAX_CONCURRENT_DOWNLOADS)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun enqueue(item: DownloadItem): AndroidDownloadTransfer {
        val previous = store.get(item.fileName)
        val transfer = store.begin(item)
        val existing = previous?.generation == transfer.generation
        if (existing && (immediateJobs[item.fileName]?.isActive == true || item.fileName in inFlightFileNames)) {
            return transfer
        }

        if (canRunImmediateDownload(context)) {
            // Start immediately in-process on Dispatchers.IO for instant responsiveness, while
            // also enqueuing an expedited foreground keeper so Doze/backgrounding doesn't kill it.
            immediateJobs.remove(item.fileName)?.cancel()
            immediateJobs[item.fileName] = cleanupScope.launch {
                DownloadsLiveStatusPlatform.initialize(context)
                try {
                    val shouldRetry = execute(transfer) { updated ->
                        DownloadsLiveStatusPlatform.notifyTransfer(updated.item)
                    }
                    notifyCurrent(item.fileName)
                    if (shouldRetry) {
                        scheduleBackgroundTransfer(transfer, existing = false)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    fail(transfer, error)
                    notifyCurrent(item.fileName)
                }
            }
            if (com.nuvio.app.core.build.AppFeaturePolicy.downloadForegroundServiceEnabled) {
                scheduleExpeditedKeeper(transfer, existing = existing)
            }
        } else {
            scheduleBackgroundTransfer(transfer, existing = existing)
        }
        return store.get(item.fileName) ?: transfer
    }

    private fun scheduleExpeditedKeeper(transfer: AndroidDownloadTransfer, existing: Boolean = false) {
        runCatching {
            val networkType = if (DownloadSettingsRepository.current.wifiOnly) {
                NetworkType.UNMETERED
            } else {
                NetworkType.CONNECTED
            }
            val work = OneTimeWorkRequestBuilder<DownloadsTransferWorker>()
                .setInputData(workDataOf(FILE_NAME to transfer.item.fileName, GENERATION to transfer.generation))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(networkType).build())
                .setExpedited(androidx.work.OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                workName(transfer),
                if (existing) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE,
                work,
            )
        }
    }

    suspend fun awaitOrExecute(
        transfer: AndroidDownloadTransfer,
        onProgress: (AndroidDownloadTransfer) -> Unit,
    ): Boolean {
        val activeJob = immediateJobs[transfer.item.fileName]
        if (activeJob != null && activeJob.isActive) {
            activeJob.join()
            val latest = store.get(transfer.item.fileName)
            if (latest == null || latest.generation != transfer.generation || !isActive(latest)) {
                return false
            }
        }
        return execute(transfer, onProgress = onProgress)
    }

    private fun scheduleBackgroundTransfer(transfer: AndroidDownloadTransfer, existing: Boolean) {
        try {
            val useUserInitiatedJob = Build.VERSION.SDK_INT >= 34 && DownloadPermissionPlatform.hasRequiredPermissions()
            val scheduledJob = if (useUserInitiatedJob) {
                runCatching { jobScheduler().schedule(buildJob(transfer)) == JobScheduler.RESULT_SUCCESS }.getOrDefault(false)
            } else {
                false
            }
            if (!scheduledJob) {
                val networkType = if (DownloadSettingsRepository.current.wifiOnly) {
                    NetworkType.UNMETERED
                } else {
                    NetworkType.CONNECTED
                }
                val work = OneTimeWorkRequestBuilder<DownloadsTransferWorker>()
                    .setInputData(workDataOf(FILE_NAME to transfer.item.fileName, GENERATION to transfer.generation))
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(networkType).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()
                val operation = WorkManager.getInstance(context).enqueueUniqueWork(
                    workName(transfer), if (existing) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE, work,
                )
                operation.result.addListener({
                    try {
                        operation.result.get()
                    } catch (error: Exception) {
                        fail(transfer, error)
                        notifyCurrent(transfer.item.fileName)
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        } catch (error: Exception) {
            fail(transfer, error)
        }
    }

    private fun canRunImmediateDownload(context: Context): Boolean {
        if (!DownloadSettingsRepository.current.wifiOnly) return true
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    @RequiresApi(34)
    internal fun buildJob(transfer: AndroidDownloadTransfer): JobInfo =
        JobInfo.Builder(transfer.jobId, ComponentName(context, DownloadsTransferJobService::class.java))
            .setUserInitiated(true)
            .setRequiredNetworkType(
                if (DownloadSettingsRepository.current.wifiOnly) JobInfo.NETWORK_TYPE_UNMETERED
                else JobInfo.NETWORK_TYPE_ANY,
            )
            .setPersisted(true)
            .setEstimatedNetworkBytes(transfer.item.totalBytes ?: JobInfo.NETWORK_BYTES_UNKNOWN.toLong(), 0L)
            .setBackoffCriteria(30_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
            .setExtras(PersistableBundle().apply {
                putString(FILE_NAME, transfer.item.fileName)
                putString(GENERATION, transfer.generation)
            })
            .build()

    @RequiresApi(34)
    private fun jobScheduler(): JobScheduler =
        context.getSystemService(JobScheduler::class.java).forNamespace(JOB_NAMESPACE)

    fun restore(item: DownloadItem): DownloadItem {
        var transfer = store.get(item.fileName)?.takeIf { it.item.id == item.id }
            ?: return if (item.status == DownloadStatus.Downloading) {
                item.copy(status = DownloadStatus.Paused, errorMessage = null)
            } else item
        if (transfer.item.status == DownloadStatus.Downloading) {
            val isRunningImmediate = immediateJobs[item.fileName]?.isActive == true || item.fileName in inFlightFileNames
            val isScheduled = isRunningImmediate || if (Build.VERSION.SDK_INT >= 34 && DownloadPermissionPlatform.hasRequiredPermissions()) {
                jobScheduler().getPendingJob(transfer.jobId) != null
            } else {
                val future = WorkManager.getInstance(context).getWorkInfosForUniqueWork(workName(transfer))
                if (future.isDone) {
                    runCatching { future.get().any { !it.state.isFinished } }.getOrDefault(false)
                } else {
                    future.addListener({
                        val scheduled = runCatching { future.get().any { !it.state.isFinished } }.getOrDefault(false)
                        if (!scheduled && immediateJobs[item.fileName]?.isActive != true && item.fileName !in inFlightFileNames) {
                            pause(item.fileName)
                        }
                    }, Dispatchers.IO.asExecutor())
                    true
                }
            }
            if (!isScheduled) {
                pause(item.fileName)
                transfer = store.get(item.fileName) ?: transfer
            }
        }
        val currentTransfer = transfer
        if (currentTransfer.item.status != DownloadStatus.Completed) {
            val diskBytes = measurePartialDownloadedBytes(directory, item.fileName)
            if (diskBytes > 0L && diskBytes != currentTransfer.item.downloadedBytes) {
                val reconciled = store.update(item.fileName, currentTransfer.generation) {
                    it.copy(item = it.item.copy(downloadedBytes = diskBytes))
                }
                if (reconciled != null) return reconciled.item
            }
        }
        return currentTransfer.item
    }

    fun pause(fileName: String) {
        val transfer = store.get(fileName) ?: return
        if (transfer.item.status != DownloadStatus.Downloading) return
        immediateJobs.remove(fileName)?.cancel()
        val diskBytes = measurePartialDownloadedBytes(directory, fileName)
        val paused = store.update(fileName, transfer.generation) {
            val bestBytes = maxOf(it.item.downloadedBytes, diskBytes)
            it.copy(item = it.item.copy(status = DownloadStatus.Paused, downloadedBytes = bestBytes, errorMessage = null))
        }
        cancelScheduled(transfer)
        paused?.let { DownloadsLiveStatusPlatform.notifyTransfer(it.item) }
    }

    fun remove(fileName: String) {
        val transfer = store.get(fileName)
        immediateJobs.remove(fileName)?.cancel()
        store.remove(fileName)
        transfer?.let(::cancelScheduled)
        transfer?.let { DownloadsLiveStatusPlatform.removeNotification(it.item.id) }
        cleanupScope.launch {
            lock(fileName).withLock {
                if (store.get(fileName) == null) {
                    File(directory, "$fileName.part").delete()
                    File(directory, "$fileName.part.meta").delete()
                    DownloadSubtitleStorage(File(directory, fileName).toURI().toString()).remove()
                }
            }
        }
    }

    private fun cancelScheduled(transfer: AndroidDownloadTransfer) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 34) jobScheduler().cancel(transfer.jobId)
            else WorkManager.getInstance(context).cancelUniqueWork(workName(transfer))
        }
    }

    suspend fun execute(
        transfer: AndroidDownloadTransfer,
        network: Network? = null,
        onProgress: (AndroidDownloadTransfer) -> Unit,
    ): Boolean {
        val fileName = transfer.item.fileName
        if (!inFlightFileNames.add(fileName)) return false
        return try {
            activeDownloadsSemaphore.withPermit {
                lock(fileName).withLock {
                    if (!isActive(transfer)) return@withLock false
                    if (network == null && !canRunImmediateDownload(context)) {
                        return@withLock true
                    }
                    val destination = File(directory, fileName)
                    val client = if (network != null) {
                        downloadHttpClient.newBuilder()
                            .socketFactory(network.socketFactory)
                            .dns { network.getAllByName(it).toList() }
                            .connectionPool(ConnectionPool())
                            .build()
                    } else downloadHttpClient
                    try {
                        DownloadSubtitles.prepare(transfer.item, destination.toURI().toString())
                        currentCoroutineContext().ensureActive()
                        if (!isActive(transfer)) return@withLock false
                        var lastProgressAt = 0L
                        val existingComplete = destination.isFile &&
                            destination.length() > 0L &&
                            (transfer.item.totalBytes == null || destination.length() == transfer.item.totalBytes)
                        if (!existingComplete) {
                            val partialFile = File(directory, "$fileName.part")
                            val allocatedOnDisk = if (partialFile.isFile) partialFile.length().coerceAtLeast(0L) else 0L
                            val requiredBytes = transfer.item.totalBytes?.let { (it - allocatedOnDisk).coerceAtLeast(0L) + 32L * 1024L * 1024L }
                                ?: (64L * 1024L * 1024L)
                            val availableBytes = runCatching {
                                if (!directory.isDirectory) directory.mkdirs()
                                StatFs(directory.absolutePath).availableBytes
                            }.getOrDefault(Long.MAX_VALUE)
                            if (availableBytes > 0L && availableBytes < requiredBytes) {
                                throw IOException("Insufficient storage space")
                            }
                        }
                        val partial = if (existingComplete) destination else transferAndroidDownload(
                            item = transfer.item,
                            directory = directory,
                            validator = transfer.validator,
                            client = client,
                            onHeaders = { total, validator ->
                                updateActive(transfer) { it.copy(validator = validator, item = it.item.copy(totalBytes = total)) }
                            },
                            onProgress = { bytes, total ->
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastProgressAt >= 350L || bytes == total) {
                                    lastProgressAt = now
                                    updateActive(transfer) {
                                        it.copy(item = it.item.copy(downloadedBytes = bytes, totalBytes = total))
                                    }?.let(onProgress)
                                }
                            },
                        )
                        currentCoroutineContext().ensureActive()
                        updateActive(transfer) { current ->
                            if (partial != destination) {
                                if (destination.exists()) {
                                    destination.delete()
                                }
                                if (!partial.renameTo(destination)) {
                                    partial.copyTo(destination, overwrite = true)
                                    partial.delete()
                                }
                            }
                            File(directory, "${transfer.item.fileName}.part.meta").delete()
                            cancelScheduled(transfer)
                            exportCompletedToMediaStoreIfNeeded(destination, current.item)
                            val bytes = destination.length()
                            current.copy(item = current.item.copy(
                                status = DownloadStatus.Completed,
                                localFileUri = destination.toURI().toString(),
                                downloadedBytes = bytes,
                                totalBytes = bytes,
                                errorMessage = null,
                            ))
                        }
                        false
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        currentCoroutineContext().ensureActive()
                        if (!isActive(transfer)) return@withLock false
                        val retry = shouldRetryAndroidDownload(error, transfer.retryCount)
                        if (retry) updateActive(transfer) { it.copy(retryCount = it.retryCount + 1) }
                        else fail(transfer, error)
                        retry
                    } finally {
                        if (network != null) withContext(NonCancellable + Dispatchers.IO) { client.connectionPool.evictAll() }
                    }
                }
            }
        } finally {
            inFlightFileNames.remove(fileName)
        }
    }

    private fun exportCompletedToMediaStoreIfNeeded(sourceFile: File, item: DownloadItem): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (DownloadSettingsRepository.current.saveLocation != DownloadSaveLocation.PUBLIC_DOWNLOADS) return null
        if (!sourceFile.isFile) return null
        val appPrivateDir = File(context.filesDir, "downloads").absolutePath
        if (!sourceFile.absolutePath.startsWith(appPrivateDir)) return null
        return runCatching {
            val resolver = context.contentResolver
            val relativePath = "${android.os.Environment.DIRECTORY_DOWNLOADS}/NavPlay"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, item.fileName)
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        }.getOrNull()
    }

    fun isActive(transfer: AndroidDownloadTransfer): Boolean = store.get(transfer.item.fileName)?.let {
        it.generation == transfer.generation && it.item.status == DownloadStatus.Downloading
    } == true

    fun fail(transfer: AndroidDownloadTransfer, error: Exception) {
        updateActive(transfer) {
            it.copy(item = it.item.copy(status = DownloadStatus.Failed, errorMessage = error.message ?: "Download failed"))
        }
    }

    fun notifyCurrent(fileName: String) {
        store.get(fileName)?.let { DownloadsLiveStatusPlatform.notifyTransfer(it.item) }
    }

    private fun updateActive(
        transfer: AndroidDownloadTransfer,
        update: (AndroidDownloadTransfer) -> AndroidDownloadTransfer,
    ): AndroidDownloadTransfer? = store.update(transfer.item.fileName, transfer.generation) {
        if (it.item.status == DownloadStatus.Downloading) {
            update(it).let { changed -> changed.copy(item = changed.item.copy(updatedAtEpochMs = System.currentTimeMillis())) }
        } else it
    }

    private fun lock(fileName: String): Mutex = locks.getOrPut(fileName) { Mutex() }
    private fun workName(transfer: AndroidDownloadTransfer) = "nuvio-download-${transfer.jobId}"

    companion object {
        const val FILE_NAME = "download_file_name"
        const val GENERATION = "download_generation"
        const val JOB_NAMESPACE = "nuvio-downloads"
        private const val MAX_CONCURRENT_DOWNLOADS = 2
    }
}

internal fun shouldRetryAndroidDownload(error: Exception, retries: Int): Boolean =
    retries < 4 && when (error) {
        is DownloadHttpException -> error.statusCode == 408 || error.statusCode == 429 || error.statusCode in 500..599
        is IOException -> true
        else -> false
    }
