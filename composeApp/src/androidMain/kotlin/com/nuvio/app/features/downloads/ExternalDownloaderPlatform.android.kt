package com.nuvio.app.features.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle

internal actual object ExternalDownloaderPlatform {
    private var appContext: Context? = null

    private val preferredDownloaderPackages = listOf(
        "org.freedownloadmanager.fdm",
        "idm.internet.download.manager",
        "idm.internet.download.manager.plus",
        "com.dv.adm",
        "com.dv.adm.pay",
        "com.downloadmanager.adm",
    )

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    actual fun openInExternalDownloader(
        url: String,
        fileName: String,
        headers: Map<String, String>,
    ): Boolean {
        val context = appContext ?: return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val mimeType = inferMimeType(fileName, url)

        val baseIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(Intent.EXTRA_TITLE, fileName)
            putExtra("title", fileName)
            putExtra("filename", fileName)
            if (headers.isNotEmpty()) {
                val flatHeaders = headers.entries.flatMap { listOf(it.key, it.value) }.toTypedArray()
                putExtra("headers", flatHeaders)
                val headerBundle = Bundle().apply {
                    headers.forEach { (k, v) -> putString(k, v) }
                }
                putExtra("android.media.intent.extra.HTTP_HEADERS", headerBundle)
                headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.let {
                    putExtra("User-Agent", it.value)
                }
                headers.entries.firstOrNull { it.key.equals("Referer", ignoreCase = true) }?.let {
                    putExtra("Referer", it.value)
                }
                headers.entries.firstOrNull { it.key.equals("Cookie", ignoreCase = true) }?.let {
                    putExtra("Cookie", it.value)
                }
            }
        }

        val pm = context.packageManager
        val matchingDownloaderPackages = preferredDownloaderPackages.filter { pkg ->
            val probe = Intent(baseIntent).setPackage(pkg)
            probe.resolveActivity(pm) != null
        }

        return runCatching {
            when (matchingDownloaderPackages.size) {
                1 -> {
                    baseIntent.setPackage(matchingDownloaderPackages.first())
                    context.startActivity(baseIntent)
                    true
                }
                else -> {
                    val chooser = Intent.createChooser(baseIntent, "Download with…").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                    true
                }
            }
        }.getOrDefault(false)
    }

    private fun inferMimeType(fileName: String, url: String): String {
        val lower = (fileName.ifBlank { url }).lowercase()
        return when {
            lower.endsWith(".mp4") || lower.contains(".mp4?") -> "video/mp4"
            lower.endsWith(".mkv") || lower.contains(".mkv?") -> "video/x-matroska"
            lower.endsWith(".webm") || lower.contains(".webm?") -> "video/webm"
            lower.endsWith(".avi") || lower.contains(".avi?") -> "video/x-msvideo"
            else -> "video/*"
        }
    }
}
