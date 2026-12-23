package com.nuvio.app.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf

internal data class PickedLocalVideo(
    val uri: String,
    val displayName: String,
)

internal data class DirectMediaPlaybackRequest(
    val sourceUrl: String,
    val title: String,
    val subtitle: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val isLocalFile: Boolean = false,
    val filename: String? = null,
)

internal data class RecentNetworkStream(
    val url: String,
    val title: String,
    val headers: Map<String, String> = emptyMap(),
)

internal object RecentNetworkStreamsStore {
    private const val MAX_RECENT = 10
    val items = mutableStateListOf<RecentNetworkStream>()

    fun record(url: String, title: String, headers: Map<String, String>) {
        items.removeAll { it.url == url }
        items.add(0, RecentNetworkStream(url = url, title = title, headers = headers))
        while (items.size > MAX_RECENT) {
            items.removeAt(items.lastIndex)
        }
    }
}

internal val LocalDirectMediaLauncher = staticCompositionLocalOf<((DirectMediaPlaybackRequest) -> Unit)?> { null }

@Composable
internal expect fun rememberLocalVideoPicker(
    onPicked: (PickedLocalVideo) -> Unit,
    onError: (String) -> Unit,
): () -> Unit

private val SUPPORTED_NETWORK_SCHEMES = setOf(
    "http",
    "https",
    "rtsp",
    "rtmp",
    "rtmps",
    "mms",
    "mmsh",
    "udp",
    "rtp",
    "srt",
    "smb",
    "ftp",
    "sftp",
)

internal fun normalizeNetworkStreamUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
    val schemeSeparator = trimmed.indexOf("://")
    if (schemeSeparator >= 0) {
        val scheme = trimmed.substring(0, schemeSeparator).lowercase()
        if (scheme !in SUPPORTED_NETWORK_SCHEMES) return null
        val remainder = trimmed.substring(schemeSeparator + 3)
        if (remainder.isBlank()) return null
        return "$scheme://$remainder"
    }
    if (trimmed.contains('.') || trimmed.startsWith("localhost", ignoreCase = true)) {
        return "https://$trimmed"
    }
    return null
}

internal fun deriveTitleFromFilename(filename: String): String {
    val clean = filename.trim().substringAfterLast('/').substringAfterLast('\\')
    if (clean.isBlank()) return "Local Video"
    val dot = clean.lastIndexOf('.')
    return if (dot > 0 && clean.length - dot <= 6) {
        clean.substring(0, dot).ifBlank { clean }
    } else {
        clean
    }
}

internal fun deriveTitleFromStreamUrl(url: String): String {
    val withoutFragment = url.substringBefore('#')
    val withoutQuery = withoutFragment.substringBefore('?')
    val afterScheme = withoutQuery.substringAfter("://", withoutQuery)
    val path = afterScheme.substringAfter('/', "")
    val lastSegment = path.substringAfterLast('/').trim()
    if (lastSegment.isNotBlank() && lastSegment != "playlist.m3u8" && lastSegment != "manifest.mpd") {
        return deriveTitleFromFilename(lastSegment)
    }
    val host = afterScheme.substringBefore('/').substringBefore(':').trim()
    return host.ifBlank { "Network Stream" }
}

internal fun sanitizeHeaderValue(raw: String): String =
    raw.replace("\r", "")
        .replace("\n", "")
        .filter { ch -> ch >= ' ' && ch != '\u007F' }
        .trim()

internal data class M3uPlaylistEntry(
    val title: String,
    val url: String,
)

internal fun parseM3uPlaylist(content: String): List<M3uPlaylistEntry> {
    val lines = content.lines()
    val entries = mutableListOf<M3uPlaylistEntry>()
    var pendingTitle: String? = null
    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#EXTINF:", ignoreCase = true)) {
            pendingTitle = line.substringAfter(',', "").trim().takeIf { it.isNotEmpty() }
        } else if (!line.startsWith("#")) {
            val normalized = normalizeNetworkStreamUrl(line)
            if (normalized != null) {
                entries.add(
                    M3uPlaylistEntry(
                        title = pendingTitle ?: deriveTitleFromStreamUrl(normalized),
                        url = normalized,
                    ),
                )
            }
            pendingTitle = null
        }
    }
    return entries
}
