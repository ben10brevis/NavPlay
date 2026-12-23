package com.nuvio.app.features.streams

import com.nuvio.app.features.debrid.DebridProviders

internal data class FormattedStreamMeta(
    val displayTitle: String,
    val serverLabel: String?,
    val cleanSubtitle: String?,
    val qualityTag: String?,
    val techTags: List<String>,
)

/**
 * Normalizes raw addon/plugin stream metadata into Euthopiar-style structured source labels,
 * server/CDN tags, and concise codec/audio/delivery pills using pre-compiled regexes.
 */
internal object StreamNameFormatter {
    private val REGEX_4K = Regex("""\b(2160p|4k|uhd)\b""", RegexOption.IGNORE_CASE)
    private val REGEX_1080P = Regex("""\b1080p\b""", RegexOption.IGNORE_CASE)
    private val REGEX_720P = Regex("""\b720p\b""", RegexOption.IGNORE_CASE)
    private val REGEX_480P = Regex("""\b(480p|360p|sd)\b""", RegexOption.IGNORE_CASE)

    private val REGEX_DV = Regex("""\b(dolby[\s._-]?vision|dovi|dv)\b""", RegexOption.IGNORE_CASE)
    private val REGEX_HDR10_PLUS = Regex("""\bhdr10\+|hdr10plus\b""", RegexOption.IGNORE_CASE)
    private val REGEX_HDR = Regex("""\bhdr10?\b""", RegexOption.IGNORE_CASE)

    private val REGEX_HEVC = Regex("""\b(hevc|x265|h\.?265)\b""", RegexOption.IGNORE_CASE)
    private val REGEX_AV1 = Regex("""\bav1\b""", RegexOption.IGNORE_CASE)
    private val REGEX_10BIT = Regex("""\b10[\s._-]?bit\b""", RegexOption.IGNORE_CASE)
    private val REGEX_REMUX = Regex("""\bremux\b""", RegexOption.IGNORE_CASE)

    private val REGEX_ATMOS = Regex("""\batmos\b""", RegexOption.IGNORE_CASE)
    private val REGEX_TRUEHD = Regex("""\btruehd\b""", RegexOption.IGNORE_CASE)
    private val REGEX_DTS_HD = Regex("""\bdts[\s._-]?(hd|ma|x)\b""", RegexOption.IGNORE_CASE)
    private val REGEX_5_1 = Regex("""\b(eac3|ddp|dd\+|5\.1|7\.1)\b""", RegexOption.IGNORE_CASE)

    private val REGEX_DUAL_AUDIO = Regex("""\b(dual[\s._-]?audio|multi[\s._-]?audio|multi)\b""", RegexOption.IGNORE_CASE)
    private val REGEX_BLURAY = Regex("""\b(blu[\s._-]?ray|bdrip|brrip)\b""", RegexOption.IGNORE_CASE)
    private val REGEX_WEBDL = Regex("""\b(web[\s._-]?dl|webrip)\b""", RegexOption.IGNORE_CASE)

    private val LANGUAGE_TAGS = listOf(
        Regex("""\b(hindi|hin)\b""", RegexOption.IGNORE_CASE) to "HI",
        Regex("""\b(tamil|tam)\b""", RegexOption.IGNORE_CASE) to "TA",
        Regex("""\b(telugu|tel)\b""", RegexOption.IGNORE_CASE) to "TE",
        Regex("""\b(japanese|jpn|jap)\b""", RegexOption.IGNORE_CASE) to "JA",
        Regex("""\b(english|eng)\b""", RegexOption.IGNORE_CASE) to "EN",
    )

    private val REGEX_WHITESPACE = Regex("""[ \t]+""")
    private val REGEX_MULTI_NEWLINE = Regex("""\n{2,}""")

    private val KNOWN_CDNS = listOf(
        "fsl" to "FSL R2",
        "r2.dev" to "Cloudflare R2",
        "cloudflare" to "Cloudflare",
        "pixeldrain" to "Pixeldrain",
        "zipdisk" to "ZipDisk",
        "googleusercontent" to "Google CDN",
        "googlevideo" to "Google CDN",
        "bunny" to "BunnyCDN",
        "fastly" to "Fastly",
        "akamai" to "Akamai",
        "real-debrid" to "Real-Debrid",
        "alldebrid" to "AllDebrid",
        "torbox" to "TorBox",
        "premiumize" to "Premiumize",
    )

    fun format(stream: StreamItem): FormattedStreamMeta {
        val rawName = stream.name?.trim().orEmpty()
        val rawTitle = stream.title?.trim().orEmpty()
        val rawDesc = stream.description?.trim().orEmpty()
        val filename = stream.behaviorHints.filename?.trim().orEmpty()
        val combined = buildString {
            append(rawName).append(' ')
            append(rawTitle).append(' ')
            append(rawDesc).append(' ')
            append(filename)
        }

        val qualityTag = when {
            REGEX_4K.containsMatchIn(combined) -> "4K"
            REGEX_1080P.containsMatchIn(combined) -> "1080p"
            REGEX_720P.containsMatchIn(combined) -> "720p"
            REGEX_480P.containsMatchIn(combined) -> "480p"
            else -> null
        }

        val techTags = buildList {
            when {
                REGEX_DV.containsMatchIn(combined) -> add("DV")
                REGEX_HDR10_PLUS.containsMatchIn(combined) -> add("HDR10+")
                REGEX_HDR.containsMatchIn(combined) -> add("HDR")
            }
            when {
                REGEX_REMUX.containsMatchIn(combined) -> add("REMUX")
                REGEX_AV1.containsMatchIn(combined) -> add("AV1")
                REGEX_HEVC.containsMatchIn(combined) -> add("HEVC")
            }
            if (REGEX_10BIT.containsMatchIn(combined)) add("10-bit")
            when {
                REGEX_ATMOS.containsMatchIn(combined) -> add("Atmos")
                REGEX_TRUEHD.containsMatchIn(combined) -> add("TrueHD")
                REGEX_DTS_HD.containsMatchIn(combined) -> add("DTS-HD")
                REGEX_5_1.containsMatchIn(combined) -> add("5.1")
            }
            if (REGEX_DUAL_AUDIO.containsMatchIn(combined)) {
                add("Multi-Audio")
            }
            when {
                REGEX_BLURAY.containsMatchIn(combined) -> add("BluRay")
                REGEX_WEBDL.containsMatchIn(combined) -> add("WEB-DL")
            }
            for ((regex, code) in LANGUAGE_TAGS) {
                if (regex.containsMatchIn(combined)) {
                    add(code)
                    break
                }
            }
            val urlLower = stream.playableDirectUrl?.lowercase().orEmpty()
            when {
                ".m3u8" in urlLower -> add("Adaptive HLS")
                urlLower.endsWith(".mp4") || ".mp4?" in urlLower -> add("Direct MP4")
                urlLower.endsWith(".mkv") || ".mkv?" in urlLower -> add("Direct MKV")
                stream.isUsenet -> add("Usenet")
                stream.isTorrentStream && !stream.isCachedDebridTorrentStream -> add("P2P")
            }
        }

        val serverLabel = resolveServerLabel(stream, combined)

        val cleanedRawName = rawName
            .replace('\n', ' ')
            .replace(REGEX_WHITESPACE, " ")
            .trim()

        val displayTitle = when {
            cleanedRawName.isNotBlank() && !cleanedRawName.equals("Stream", ignoreCase = true) -> {
                if (serverLabel != null && !cleanedRawName.contains(serverLabel, ignoreCase = true)) {
                    "$cleanedRawName • $serverLabel"
                } else {
                    cleanedRawName
                }
            }
            else -> buildString {
                if (qualityTag != null) {
                    append('[').append(qualityTag).append("] ")
                }
                append(serverLabel ?: stream.addonName.ifBlank { "Source" })
            }
        }

        val cleanSubtitle = rawDesc
            .takeIf { it.isNotBlank() }
            ?.replace(REGEX_MULTI_NEWLINE, "\n")
            ?.trim()

        return FormattedStreamMeta(
            displayTitle = displayTitle,
            serverLabel = serverLabel,
            cleanSubtitle = cleanSubtitle,
            qualityTag = qualityTag,
            techTags = techTags.distinct().take(7),
        )
    }

    fun qualityRank(stream: StreamItem): Int = when (format(stream).qualityTag) {
        "4K" -> 4
        "1080p" -> 3
        "720p" -> 2
        "480p" -> 1
        else -> 0
    }

    fun instantChipLabel(stream: StreamItem): String? {
        val status = stream.debridCacheStatus ?: return null
        if (status.state != StreamDebridCacheState.CACHED) return null
        val providerLabel = DebridProviders.shortName(status.providerId)
            .ifBlank { status.providerName.trim() }
            .ifBlank { DebridProviders.displayName(status.providerId) }
        return "⚡ $providerLabel Instant"
    }

    private fun resolveServerLabel(stream: StreamItem, combined: String): String? {
        stream.sourceName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val urlLower = stream.playableDirectUrl?.lowercase().orEmpty()
        val combinedLower = combined.lowercase()
        for ((needle, label) in KNOWN_CDNS) {
            if (needle in urlLower || needle in combinedLower) return label
        }
        return null
    }
}
