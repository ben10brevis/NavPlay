package com.nuvio.app.features.downloads

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.util.LruCache
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nuvio.app.core.deeplink.buildDownloadsDeepLinkUrl
import com.nuvio.app.features.settings.AppIconPlatform
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import okhttp3.Request
import org.jetbrains.compose.resources.getString

internal actual object DownloadsLiveStatusPlatform {
    private const val channelId = "downloads_live_status_v2"
    private const val legacyChannelId = "downloads_live_status"
    private const val notificationsPrefName = "nuvio_download_live_notifications"
    private const val trackedDownloadIdsKey = "tracked_download_ids"
    private const val completedAccentColor = 0xFF22C55E.toInt()
    private const val downloadingAccentColor = 0xFF3B82F6.toInt()

    private const val POSTER_CACHE_MAX_ENTRIES = 20
    private var appContext: Context? = null
    private val lastRenderStateById = ConcurrentHashMap<String, RenderState>()
    private val posterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val posterMemoryCache = LruCache<String, Bitmap>(POSTER_CACHE_MAX_ENTRIES)
    private val circularProgressCache = LruCache<Int, Bitmap>(32)
    private val posterWithProgressCache = LruCache<String, Bitmap>(POSTER_CACHE_MAX_ENTRIES)
    private val capsulePosterCache = LruCache<Int, Bitmap>(POSTER_CACHE_MAX_ENTRIES)
    private val posterInFlight = ConcurrentHashMap.newKeySet<String>()
    private val speedById = ConcurrentHashMap<String, SpeedSample>()
    private val lastNotifyAtMsById = ConcurrentHashMap<String, Long>()
    private const val PROGRESS_NOTIFY_MIN_INTERVAL_MS = 750L

    @Volatile private var pauseActionLabel: String = "Pause"
    @Volatile private var resumeActionLabel: String = "Resume"
    @Volatile private var failedLabel: String = "Failed"
    @Volatile private var pausedLabelFallback: String = "Paused"
    @Volatile private var byteUnits: Array<String> = arrayOf("B", "KB", "MB", "GB", "TB")
    @Volatile private var channelNameLabel: String = "Downloads"
    @Volatile private var channelDescriptionLabel: String = "Active and completed downloads"
    @Volatile private var stringsPreloaded = false

    fun initialize(context: Context) {
        appContext = context.applicationContext
        preloadStrings()
        ensureNotificationChannel()
    }

    private fun preloadStrings() {
        if (stringsPreloaded) return
        stringsPreloaded = true
        posterScope.launch {
            runCatching { pauseActionLabel = getString(Res.string.compose_action_pause) }
            runCatching { resumeActionLabel = getString(Res.string.action_resume) }
            runCatching { failedLabel = getString(Res.string.downloads_live_failed) }
            runCatching { pausedLabelFallback = getString(Res.string.downloads_live_paused, "").trim().ifBlank { "Paused" } }
            runCatching {
                byteUnits = arrayOf(
                    getString(Res.string.unit_bytes_b),
                    getString(Res.string.unit_bytes_kb),
                    getString(Res.string.unit_bytes_mb),
                    getString(Res.string.unit_bytes_gb),
                    getString(Res.string.unit_bytes_tb),
                )
            }
            runCatching {
                val name = getString(Res.string.downloads_channel_name)
                val desc = getString(Res.string.downloads_channel_description)
                channelNameLabel = name
                channelDescriptionLabel = desc
                updateNotificationChannelLabels(name, desc)
            }
        }
    }

    actual fun onItemsChanged(items: List<DownloadItem>) {
        val context = appContext ?: return
        if (!canPostNotifications(context)) return

        val manager = NotificationManagerCompat.from(context)
        val trackedBefore = preferences(context)
            .getStringSet(trackedDownloadIdsKey, emptySet())
            .orEmpty()
            .toMutableSet()

        val activeItems = items.filter { item ->
            item.status == DownloadStatus.Downloading ||
                item.status == DownloadStatus.Paused ||
                item.status == DownloadStatus.Failed
        }
        val managedIds = DownloadsPlatformDownloader.managedTransfers().map { it.item.id }.toSet()

        val trackedNow = managedIds.toMutableSet()
        activeItems.filterNot { it.id in managedIds }.forEach { item ->
            val renderState = RenderState(
                status = item.status,
                progressPercent = progressPercent(item),
                downloadedBucket = item.downloadedBytes / (512L * 1024L),
                totalBytes = item.totalBytes,
                errorMessage = item.errorMessage,
            )

            val existingState = lastRenderStateById[item.id]
            if (existingState == renderState) {
                trackedNow += item.id
                return@forEach
            }

            manager.notify(notificationId(item.id), buildNotification(context, item))
            lastRenderStateById[item.id] = renderState
            trackedNow += item.id
        }

        val staleIds = trackedBefore - trackedNow
        staleIds.forEach { downloadId ->
            manager.cancel(notificationId(downloadId))
            lastRenderStateById.remove(downloadId)
        }

        preferences(context)
            .edit()
            .putStringSet(trackedDownloadIdsKey, trackedNow)
            .apply()
    }

    internal fun notifyTransfer(item: DownloadItem) {
        val context = appContext ?: return
        if (!canPostNotifications(context)) return
        val manager = NotificationManagerCompat.from(context)
        if (item.status == DownloadStatus.Completed) {
            speedById.remove(item.id)
            lastNotifyAtMsById.remove(item.id)
            manager.cancel(notificationId(item.id))
            manager.cancel(notificationId("inactive:${item.id}"))
            manager.notify(notificationId("completed:${item.id}"), buildNotification(context, item))
        } else {
            val active = item.status == DownloadStatus.Downloading
            if (active) {
                val nowMs = SystemClock.elapsedRealtime()
                val prevMs = lastNotifyAtMsById[item.id] ?: 0L
                if (nowMs - prevMs < PROGRESS_NOTIFY_MIN_INTERVAL_MS) return
                lastNotifyAtMsById[item.id] = nowMs
            } else {
                speedById.remove(item.id)
                lastNotifyAtMsById.remove(item.id)
            }
            manager.cancel(notificationId(if (active) "inactive:${item.id}" else item.id))
            manager.notify(notificationId(if (active) item.id else "inactive:${item.id}"), buildNotification(context, item))
        }
    }

    internal fun removeNotification(downloadId: String) {
        val context = appContext ?: return
        speedById.remove(downloadId)
        NotificationManagerCompat.from(context).apply {
            cancel(notificationId(downloadId))
            cancel(notificationId("inactive:$downloadId"))
            cancel(notificationId("completed:$downloadId"))
        }
    }

    internal fun buildNotification(context: Context, item: DownloadItem): Notification {
        val speedBps = if (item.status == DownloadStatus.Downloading) updateSpeedBps(item) else 0.0
        val subtitle = buildSubtitle(item, speedBps)
        val posterBitmap = resolveCachedPosterBitmap(context, item)
        val launchIntent = Intent().apply {
            component = AppIconPlatform.currentLauncherComponent(context)
            action = Intent.ACTION_VIEW
            data = android.net.Uri.parse(buildDownloadsDeepLinkUrl())
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val launchPendingIntent = PendingIntent.getActivity(
            context,
            notificationId(item.id),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val progress = progressPercent(item)
        if (Build.VERSION.SDK_INT >= 36) {
            buildPromotedPlatformNotification(
                context = context,
                item = item,
                subtitle = subtitle,
                progress = progress,
                posterBitmap = posterBitmap,
                launchPendingIntent = launchPendingIntent,
            )?.let { return it }
        }

        val notificationBuilder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(com.nuvio.app.R.drawable.ic_notification_small)
            .setContentTitle(item.title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setOnlyAlertOnce(true)
            .setContentIntent(launchPendingIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .apply {
                if (posterBitmap != null) {
                    val badged = when (item.status) {
                        DownloadStatus.Downloading if progress >= 0 ->
                            createPosterWithCircularProgressBitmap(posterBitmap, progress, completed = false)
                        DownloadStatus.Completed ->
                            createPosterWithCircularProgressBitmap(posterBitmap, 100, completed = true)
                        else -> posterBitmap
                    }
                    setLargeIcon(badged)
                }
            }

        when (item.status) {
            DownloadStatus.Downloading -> {
                notificationBuilder
                    .setOngoing(true)
                    .setColor(downloadingAccentColor)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .addAction(
                        0,
                        pauseActionLabel,
                        buildActionPendingIntent(
                            context = context,
                            action = DownloadsNotificationActionReceiver.actionPause,
                            downloadId = item.id,
                            fileName = item.fileName,
                        ),
                    )
                    .addAction(
                        0,
                        "Cancel",
                        buildActionPendingIntent(
                            context = context,
                            action = DownloadsNotificationActionReceiver.actionCancel,
                            downloadId = item.id,
                            fileName = item.fileName,
                        ),
                    )

                if (progress >= 0) {
                    notificationBuilder.setProgress(100, progress, false)
                } else {
                    notificationBuilder.setProgress(100, 0, true)
                }
            }

            DownloadStatus.Paused,
            DownloadStatus.Failed,
            -> {
                notificationBuilder
                    .setOngoing(false)
                    .setAutoCancel(false)
                    .setPriority(
                        if (item.status == DownloadStatus.Failed) {
                            NotificationCompat.PRIORITY_DEFAULT
                        } else {
                            NotificationCompat.PRIORITY_LOW
                        },
                    )
                    .setProgress(100, progress.coerceAtLeast(0), false)
                    .addAction(
                        0,
                        resumeActionLabel,
                        buildActionPendingIntent(
                            context = context,
                            action = DownloadsNotificationActionReceiver.actionResume,
                            downloadId = item.id,
                            fileName = item.fileName,
                        ),
                    )
                    .addAction(
                        0,
                        "Cancel",
                        buildActionPendingIntent(
                            context = context,
                            action = DownloadsNotificationActionReceiver.actionCancel,
                            downloadId = item.id,
                            fileName = item.fileName,
                        ),
                    )
            }

            DownloadStatus.Completed -> {
                notificationBuilder
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .setColor(completedAccentColor)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setProgress(0, 0, false)
            }
        }

        return notificationBuilder.build()
    }

    private fun buildPromotedPlatformNotification(
        context: Context,
        item: DownloadItem,
        subtitle: String,
        progress: Int,
        posterBitmap: Bitmap?,
        launchPendingIntent: PendingIntent,
    ): Notification? = runCatching {
        val smallIcon = if (item.status == DownloadStatus.Downloading && progress >= 0) {
            Icon.createWithBitmap(createCircularProgressBitmap(progress = progress, completed = false))
        } else if (item.status == DownloadStatus.Completed) {
            Icon.createWithBitmap(createCircularProgressBitmap(progress = 100, completed = true))
        } else if (posterBitmap != null) {
            Icon.createWithBitmap(createCapsulePosterBitmap(posterBitmap))
        } else {
            Icon.createWithResource(context, com.nuvio.app.R.drawable.ic_notification_small)
        }
        val largePoster = if (posterBitmap != null) {
            when (item.status) {
                DownloadStatus.Downloading if progress >= 0 ->
                    createPosterWithCircularProgressBitmap(posterBitmap, progress, completed = false)
                DownloadStatus.Completed ->
                    createPosterWithCircularProgressBitmap(posterBitmap, 100, completed = true)
                else -> posterBitmap
            }
        } else null

        val builder = Notification.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(item.title)
            .setContentText(subtitle)
            .setOnlyAlertOnce(true)
            .setContentIntent(launchPendingIntent)
            .setCategory(Notification.CATEGORY_PROGRESS)
        if (largePoster != null) {
            builder.setLargeIcon(largePoster)
        }
        if (item.status == DownloadStatus.Downloading && progress >= 0) {
            builder.setSubText("$progress%")
        }

        // Android 16+ / ColorOS 17 Live Alerts / Fluid Cloud promoted ongoing capsule.
        runCatching {
            val method = Notification.Builder::class.java.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
            method.invoke(builder, item.status == DownloadStatus.Downloading)
        }
        val shortText = when (item.status) {
            DownloadStatus.Downloading -> if (progress >= 0) "$progress%" else "..."
            DownloadStatus.Paused -> "Paused"
            DownloadStatus.Failed -> "Failed"
            DownloadStatus.Completed -> "Done"
        }
        runCatching {
            val method = Notification.Builder::class.java.getMethod("setShortCriticalText", CharSequence::class.java)
            method.invoke(builder, shortText)
        }

        when (item.status) {
            DownloadStatus.Downloading -> {
                builder.setOngoing(true)
                builder.setColor(downloadingAccentColor)
                val progressStyleClass = Class.forName("android.app.Notification\$ProgressStyle")
                val style = progressStyleClass.getDeclaredConstructor().newInstance()
                runCatching {
                    progressStyleClass.getMethod("setStyledByProgress", Boolean::class.javaPrimitiveType)
                        .invoke(style, true)
                }
                if (progress >= 0) {
                    runCatching {
                        progressStyleClass.getMethod("setProgress", Int::class.javaPrimitiveType)
                            .invoke(style, progress)
                    }
                } else {
                    runCatching {
                        progressStyleClass.getMethod("setProgressIndeterminate", Boolean::class.javaPrimitiveType)
                            .invoke(style, true)
                    }
                }
                builder.setStyle(style as Notification.Style)
                builder.addAction(
                    Notification.Action.Builder(
                        null as Icon?,
                        pauseActionLabel,
                        buildActionPendingIntent(context, DownloadsNotificationActionReceiver.actionPause, item.id, item.fileName),
                    ).build(),
                )
                builder.addAction(
                    Notification.Action.Builder(
                        null as Icon?,
                        "Cancel",
                        buildActionPendingIntent(context, DownloadsNotificationActionReceiver.actionCancel, item.id, item.fileName),
                    ).build(),
                )
            }
            DownloadStatus.Paused, DownloadStatus.Failed -> {
                builder.setOngoing(false)
                builder.setAutoCancel(false)
                if (progress >= 0) builder.setProgress(100, progress, false)
                builder.addAction(
                    Notification.Action.Builder(
                        null as Icon?,
                        resumeActionLabel,
                        buildActionPendingIntent(context, DownloadsNotificationActionReceiver.actionResume, item.id, item.fileName),
                    ).build(),
                )
                builder.addAction(
                    Notification.Action.Builder(
                        null as Icon?,
                        "Cancel",
                        buildActionPendingIntent(context, DownloadsNotificationActionReceiver.actionCancel, item.id, item.fileName),
                    ).build(),
                )
            }
            DownloadStatus.Completed -> {
                builder.setOngoing(false)
                builder.setAutoCancel(true)
                builder.setColor(completedAccentColor)
            }
        }
        builder.build()
    }.getOrNull()

    private fun updateSpeedBps(item: DownloadItem): Double {
        val now = SystemClock.elapsedRealtime()
        val prev = speedById[item.id]
        if (prev == null || item.downloadedBytes < prev.bytes) {
            speedById[item.id] = SpeedSample(item.downloadedBytes, now, 0.0)
            return 0.0
        }
        val dtMs = now - prev.timeMs
        if (dtMs < 400L) return prev.bytesPerSec
        val deltaBytes = (item.downloadedBytes - prev.bytes).coerceAtLeast(0L)
        val instantBps = (deltaBytes.toDouble() * 1000.0) / dtMs.toDouble()
        val smoothed = if (prev.bytesPerSec <= 0.0) instantBps else (prev.bytesPerSec * 0.65) + (instantBps * 0.35)
        speedById[item.id] = SpeedSample(item.downloadedBytes, now, smoothed)
        return smoothed
    }

    private fun buildSubtitle(item: DownloadItem, speedBps: Double): String {
        val detail = item.displaySubtitle
        return when (item.status) {
            DownloadStatus.Downloading -> {
                val downloaded = formatBytes(item.downloadedBytes)
                val totalBytes = item.totalBytes?.takeIf { it > 0L }
                val total = totalBytes?.let(::formatBytes)
                val pct = progressPercent(item)
                val speedText = if (speedBps >= 1024.0) "${formatBytes(speedBps.toLong())}/s" else null
                val etaText = if (speedBps >= 1024.0 && totalBytes != null && totalBytes > item.downloadedBytes) {
                    formatEta(((totalBytes - item.downloadedBytes).toDouble() / speedBps).toLong())
                } else null
                val parts = buildList {
                    if (pct >= 0) add("$pct%")
                    if (total != null) add("$downloaded / $total") else add(downloaded)
                    speedText?.let(::add)
                    etaText?.let(::add)
                }
                parts.joinToString(" • ").ifBlank { detail }
            }

            DownloadStatus.Paused -> {
                val pct = progressPercent(item)
                val downloaded = formatBytes(item.downloadedBytes)
                val total = item.totalBytes?.takeIf { it > 0L }?.let(::formatBytes)
                if (pct >= 0 && total != null) "Paused ($pct%) • $downloaded / $total"
                else if (detail.isNotBlank()) "$pausedLabelFallback • $detail" else pausedLabelFallback
            }
            DownloadStatus.Failed -> item.errorMessage?.takeIf { it.isNotBlank() } ?: failedLabel
            DownloadStatus.Completed -> "Download complete • Tap to open"
        }
    }

    private fun formatEta(seconds: Long): String {
        val safe = seconds.coerceAtLeast(1L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return when {
            hours > 0L -> "${hours}h ${mins}m left"
            mins > 0L -> "${mins}m ${secs}s left"
            else -> "${secs}s left"
        }
    }

    private fun resolveCachedPosterBitmap(context: Context, item: DownloadItem): Bitmap? {
        val url = item.poster?.trim()?.takeIf { it.startsWith("http") }
            ?: item.episodeThumbnail?.trim()?.takeIf { it.startsWith("http") }
            ?: item.background?.trim()?.takeIf { it.startsWith("http") }
            ?: return null
        posterMemoryCache.get(url)?.let { return it }

        val cacheDir = File(context.cacheDir, "download_posters")
        val file = File(cacheDir, "${sha256Hex(url)}.img")
        if (file.isFile && file.length() > 0L) {
            decodeSampledBitmap(file)?.let { bmp ->
                posterMemoryCache.put(url, bmp)
                return bmp
            }
        }

        if (posterInFlight.add(url)) {
            posterScope.launch {
                try {
                    if (!cacheDir.isDirectory) cacheDir.mkdirs()
                    val req = Request.Builder().url(url).build()
                    downloadHttpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val bytes = resp.body?.bytes()
                            if (bytes != null && bytes.isNotEmpty()) {
                                file.writeBytes(bytes)
                                decodeSampledBitmap(file)?.let { bmp ->
                                    posterMemoryCache.put(url, bmp)
                                    val latest = DownloadsPlatformDownloader.managedTransfers()
                                        .firstOrNull { it.item.id == item.id }
                                        ?.item
                                        ?: DownloadsRepository.uiState.value.items.firstOrNull { it.id == item.id }
                                    if (latest != null &&
                                        (latest.status == DownloadStatus.Downloading ||
                                            latest.status == DownloadStatus.Paused ||
                                            latest.status == DownloadStatus.Failed)
                                    ) {
                                        notifyTransfer(latest)
                                    }
                                }
                            }
                        }
                    }
                } catch (error: Throwable) {
                    android.util.Log.d("DownloadsLiveStatus", "Failed caching poster bitmap for $url", error)
                } finally {
                    posterInFlight.remove(url)
                }
            }
        }
        return null
    }

    private fun createCircularProgressBitmap(progress: Int, completed: Boolean): Bitmap {
        val clamped = progress.coerceIn(0, 100)
        val cacheKey = if (completed) 101 else clamped
        circularProgressCache.get(cacheKey)?.let { return it }
        val size = 96
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)
        val center = size / 2f
        val radius = size / 2f - 8f

        val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE60D121F.toInt()
            style = android.graphics.Paint.Style.FILL
        }
        canvas.drawCircle(center, center, radius + 4f, bgPaint)

        val trackPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x4DFFFFFF
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 9f
        }
        canvas.drawCircle(center, center, radius, trackPaint)

        val arcPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (completed) completedAccentColor else downloadingAccentColor
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 9f
            strokeCap = android.graphics.Paint.Cap.ROUND
        }
        val oval = android.graphics.RectF(center - radius, center - radius, center + radius, center + radius)
        canvas.drawArc(oval, -90f, 360f * (clamped / 100f), false, arcPaint)

        val label = if (completed) "100" else "$clamped%"
        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = if (label.length >= 4) 22f else 26f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val textY = center - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, center, textY, textPaint)
        circularProgressCache.put(cacheKey, output)
        return output
    }

    private fun createPosterWithCircularProgressBitmap(
        source: Bitmap,
        progress: Int,
        completed: Boolean,
    ): Bitmap {
        val clamped = progress.coerceIn(0, 100)
        val cacheKey = "${System.identityHashCode(source)}:${if (completed) 101 else clamped}"
        posterWithProgressCache.get(cacheKey)?.let { return it }
        val size = 192
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)
        val center = size / 2f
        val ringRadius = size / 2f - 8f
        val posterRadius = ringRadius - 8f

        // Draw circular-cropped poster inside the progress ring.
        val posterLayer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val posterCanvas = android.graphics.Canvas(posterLayer)
        val clipPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        posterCanvas.drawCircle(center, center, posterRadius, clipPaint)
        clipPaint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
        val scale = maxOf(
            (posterRadius * 2f) / source.width.coerceAtLeast(1),
            (posterRadius * 2f) / source.height.coerceAtLeast(1),
        )
        val w = source.width * scale
        val h = source.height * scale
        posterCanvas.drawBitmap(
            source,
            null,
            android.graphics.RectF(center - w / 2f, center - h / 2f, center + w / 2f, center + h / 2f),
            clipPaint,
        )
        canvas.drawBitmap(posterLayer, 0f, 0f, null)
        posterLayer.recycle()

        // Circular progress track + arc.
        val trackPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55FFFFFF
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawCircle(center, center, ringRadius, trackPaint)

        val arcPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (completed) completedAccentColor else downloadingAccentColor
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = android.graphics.Paint.Cap.ROUND
        }
        val oval = android.graphics.RectF(center - ringRadius, center - ringRadius, center + ringRadius, center + ringRadius)
        canvas.drawArc(oval, -90f, 360f * (clamped / 100f), false, arcPaint)

        // Crisp percentage pill at bottom edge of poster.
        val pillText = if (completed) "Done" else "$clamped%"
        val pillBg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE60B101A.toInt()
        }
        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 26f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val pillW = textPaint.measureText(pillText) + 26f
        val pillH = 38f
        val pillRect = android.graphics.RectF(center - pillW / 2f, size - pillH - 4f, center + pillW / 2f, size - 4f)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBg)
        val textY = pillRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(pillText, center, textY, textPaint)
        posterWithProgressCache.put(cacheKey, output)
        return output
    }

    private fun createCapsulePosterBitmap(source: Bitmap): Bitmap {
        val cacheKey = System.identityHashCode(source)
        capsulePosterCache.get(cacheKey)?.let { return it }
        val size = 96
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val rect = android.graphics.RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawRoundRect(rect, 24f, 24f, paint)
        paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
        val scale = maxOf(size.toFloat() / source.width.coerceAtLeast(1), size.toFloat() / source.height.coerceAtLeast(1))
        val w = source.width * scale
        val h = source.height * scale
        val left = (size - w) / 2f
        val top = (size - h) / 2f
        canvas.drawBitmap(source, null, android.graphics.RectF(left, top, left + w, top + h), paint)
        capsulePosterCache.put(cacheKey, output)
        return output
    }

    private fun decodeSampledBitmap(file: File): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 256) sample *= 2
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        )
    }.getOrNull()

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private data class SpeedSample(
        val bytes: Long,
        val timeMs: Long,
        val bytesPerSec: Double,
    )

    private fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        val units = byteUnits
        var value = safe
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex += 1
        }
        return if (unitIndex == 0) {
            "${value.toLong()} ${units[unitIndex]}"
        } else {
            "${"%.1f".format(value)} ${units[unitIndex]}"
        }
    }

    private fun progressPercent(item: DownloadItem): Int {
        val total = item.totalBytes?.takeIf { it > 0L } ?: return -1
        return ((item.downloadedBytes.toDouble() / total.toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 100)
    }

    private fun buildActionPendingIntent(
        context: Context,
        action: String,
        downloadId: String,
        fileName: String,
    ): PendingIntent {
        val intent = Intent(context, DownloadsNotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(DownloadsNotificationActionReceiver.extraDownloadId, downloadId)
            putExtra(AndroidDownloadScheduler.FILE_NAME, fileName)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationId("$action:$downloadId"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureNotificationChannel() {
        val context = appContext ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        runCatching {
            if (manager.getNotificationChannel(legacyChannelId) != null) {
                manager.deleteNotificationChannel(legacyChannelId)
            }
        }
        val existing = manager.getNotificationChannel(channelId)
        if (existing != null && existing.importance >= NotificationManager.IMPORTANCE_DEFAULT) return

        manager.createNotificationChannel(
            NotificationChannel(
                channelId,
                channelNameLabel,
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = channelDescriptionLabel
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }

    private fun updateNotificationChannelLabels(name: String, desc: String) {
        val context = appContext ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.createNotificationChannel(
            NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = desc
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }

    actual fun canPostPromotedNotifications(): Boolean =
        appContext?.let(::canPostPromotedNotifications) ?: true

    actual fun openPromotedNotificationSettings() {
        appContext?.let(::openPromotedNotificationSettings)
    }

    internal fun canPostPromotedNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return runCatching {
            NotificationManager::class.java.getMethod("canPostPromotedNotifications")
                .invoke(manager) as? Boolean ?: false
        }.getOrDefault(false)
    }

    internal fun openPromotedNotificationSettings(context: Context) {
        if (Build.VERSION.SDK_INT < 36) return
        val intent = Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionState = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            )
            if (permissionState != PackageManager.PERMISSION_GRANTED) {
                return false
            }
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(notificationsPrefName, Context.MODE_PRIVATE)

    internal fun notificationId(downloadId: String): Int = (downloadId.hashCode() and Int.MAX_VALUE).coerceAtLeast(1)

    private data class RenderState(
        val status: DownloadStatus,
        val progressPercent: Int,
        val downloadedBucket: Long,
        val totalBytes: Long?,
        val errorMessage: String?,
    )
}
