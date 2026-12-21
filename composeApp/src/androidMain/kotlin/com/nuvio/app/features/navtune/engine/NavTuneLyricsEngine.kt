/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord) — GPL-3.0.
 */
package com.nuvio.app.features.navtune.engine

import com.nuvio.app.features.navtune.NavTuneLyricLine
import com.nuvio.app.features.navtune.NavTuneLyricWord
import com.nuvio.app.features.navtune.NavTuneLyrics
import com.nuvio.app.features.navtune.NavTuneSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.ConcurrentHashMap

internal object NavTuneLyricsEngine {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, NavTuneLyrics>()
    private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")

    suspend fun fetchLyrics(song: NavTuneSong): Result<NavTuneLyrics?> = withContext(Dispatchers.IO) {
        cache[song.id]?.let { return@withContext Result.success(it) }

        runCatching {
            coroutineScope {
                val betterJob = async { withTimeoutOrNull(4500L) { fetchBetterLyrics(song) } }
                val lrcLibJob = async { withTimeoutOrNull(4500L) { fetchLrcLib(song) } }
                val simpJob = async { withTimeoutOrNull(4500L) { fetchSimpMusic(song.id) } }
                val ytJob = async { withTimeoutOrNull(4500L) { fetchYouTube(song.id) } }

                val candidates = listOfNotNull(
                    betterJob.await(),
                    simpJob.await(),
                    lrcLibJob.await(),
                    ytJob.await(),
                )
                val best = candidates.firstOrNull { it.isSynced && it.lines.any { l -> l.words.isNotEmpty() } }
                    ?: candidates.firstOrNull { it.isSynced && it.lines.isNotEmpty() }
                    ?: candidates.firstOrNull()
                if (best != null) {
                    cache[song.id] = best
                }
                best
            }
        }
    }

    private fun fetchLrcLib(song: NavTuneSong): NavTuneLyrics? {
        return runCatching {
            val urlBuilder = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", song.title)
                .addQueryParameter("artist_name", song.artist.substringBefore(",").trim())
            if (!song.album.isNullOrBlank()) {
                urlBuilder.addQueryParameter("album_name", song.album)
            }
            if (song.durationMs > 0L) {
                urlBuilder.addQueryParameter("duration", (song.durationMs / 1000L).toString())
            }
            val req = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "NavPlay/2.0 (NavTune)")
                .build()
            NavTuneInnertubeClient.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val obj = json.parseToJsonElement(body).jsonObject
                val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
                if (!synced.isNullOrBlank()) {
                    val lines = parseLrc(synced)
                    if (lines.isNotEmpty()) {
                        return NavTuneLyrics(provider = "LrcLib", isSynced = true, lines = lines)
                    }
                }
                val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull
                if (!plain.isNullOrBlank()) {
                    return NavTuneLyrics(
                        provider = "LrcLib",
                        isSynced = false,
                        lines = plain.lines().filter { it.isNotBlank() }.map { NavTuneLyricLine(0L, it.trim()) },
                        plainText = plain,
                    )
                }
                null
            }
        }.getOrNull()
    }

    private fun fetchBetterLyrics(song: NavTuneSong): NavTuneLyrics? {
        return runCatching {
            val url = "https://lyrics-api.boidu.dev/getLyrics".toHttpUrl().newBuilder()
                .addQueryParameter("s", song.title)
                .addQueryParameter("a", song.artist.substringBefore(",").trim())
                .apply {
                    if (song.durationMs > 0L) addQueryParameter("d", (song.durationMs / 1000L).toString())
                }
                .build()
            val req = Request.Builder().url(url).build()
            NavTuneInnertubeClient.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val obj = json.parseToJsonElement(body).jsonObject
                val ttml = obj["ttml"]?.jsonPrimitive?.contentOrNull ?: return null
                val lines = parseTtml(ttml)
                if (lines.isEmpty()) null
                else NavTuneLyrics(provider = "BetterLyrics", isSynced = true, lines = lines)
            }
        }.getOrNull()
    }

    private fun fetchSimpMusic(videoId: String): NavTuneLyrics? {
        return runCatching {
            val req = Request.Builder()
                .url("https://api-lyrics.simpmusic.org/v1/$videoId")
                .build()
            NavTuneInnertubeClient.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val obj = json.parseToJsonElement(body).jsonObject
                val data = obj["data"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
                val synced = data["syncedLyrics"]?.jsonPrimitive?.contentOrNull
                if (!synced.isNullOrBlank()) {
                    val lines = parseLrc(synced)
                    if (lines.isNotEmpty()) {
                        return NavTuneLyrics(provider = "SimpMusic", isSynced = true, lines = lines)
                    }
                }
                val plain = data["plainLyric"]?.jsonPrimitive?.contentOrNull
                if (!plain.isNullOrBlank()) {
                    return NavTuneLyrics(
                        provider = "SimpMusic",
                        isSynced = false,
                        lines = plain.lines().filter { it.isNotBlank() }.map { NavTuneLyricLine(0L, it.trim()) },
                        plainText = plain,
                    )
                }
                null
            }
        }.getOrNull()
    }

    private suspend fun fetchYouTube(videoId: String): NavTuneLyrics? {
        val text = NavTuneInnertubeClient.fetchLyricsFromYouTube(videoId) ?: return null
        val lines = text.lines().filter { it.isNotBlank() }.map { NavTuneLyricLine(0L, it.trim()) }
        if (lines.isEmpty()) return null
        return NavTuneLyrics(provider = "YouTube Music", isSynced = false, lines = lines, plainText = text)
    }

    private fun parseLrc(raw: String): List<NavTuneLyricLine> {
        val result = mutableListOf<NavTuneLyricLine>()
        for (line in raw.lines()) {
            val match = lrcLineRegex.find(line.trim()) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracRaw = match.groupValues[3]
            val msPart = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val timeMs = min * 60_000L + sec * 1_000L + msPart
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                result += NavTuneLyricLine(timeMs = timeMs, text = text)
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun parseTtml(ttml: String): List<NavTuneLyricLine> {
        val doc = Jsoup.parse(ttml, "", org.jsoup.parser.Parser.xmlParser())
        val paragraphs = doc.select("p")
        val lines = mutableListOf<NavTuneLyricLine>()
        for (p in paragraphs) {
            val lineBegin = parseTtmlTimeMs(p.attr("begin")) ?: continue
            val spans = p.select("span[begin][end]")
            val words = spans.mapNotNull { span ->
                val start = parseTtmlTimeMs(span.attr("begin")) ?: return@mapNotNull null
                val end = parseTtmlTimeMs(span.attr("end")) ?: start
                val wordText = span.text()
                if (wordText.isBlank()) null else NavTuneLyricWord(wordText, start, end)
            }
            val lineText = if (words.isNotEmpty()) words.joinToString(" ") { it.text.trim() } else p.text().trim()
            if (lineText.isNotBlank()) {
                lines += NavTuneLyricLine(timeMs = lineBegin, text = lineText, words = words)
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun parseTtmlTimeMs(raw: String): Long? {
        val clean = raw.trim().removeSuffix("s")
        if (clean.isEmpty()) return null
        if (!clean.contains(':')) {
            return (clean.toDoubleOrNull()?.times(1000.0))?.toLong()
        }
        val parts = clean.split(':')
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val s = parts[1].toDoubleOrNull() ?: return null
                (m * 60_000L) + (s * 1000.0).toLong()
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val s = parts[2].toDoubleOrNull() ?: return null
                (h * 3_600_000L) + (m * 60_000L) + (s * 1000.0).toLong()
            }
            else -> null
        }
    }
}
