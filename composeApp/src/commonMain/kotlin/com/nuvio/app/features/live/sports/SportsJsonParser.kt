package com.nuvio.app.features.live.sports

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

internal object SportsJsonParser {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val hexRegex = Regex("^[0-9a-fA-F]{16,64}$")
    private val hdWordRegex = Regex("(?i)\\b(HD|FHD|UHD|4K)\\b")
    private val sdWordRegex = Regex("(?i)\\bSD\\b")

    fun parseCatalog(rawJson: String, fetchedAtEpochMs: Long): Result<SportsCatalogPayload> = runCatching {
        val parsed = lenientJson.parseToJsonElement(rawJson)
        val root = parsed as? JsonObject
        val lastUpdated = root?.stringOrNull("last_updated")
        val announcement = root?.stringOrNull("announcement")
        val channelsArray = when (parsed) {
            is JsonArray -> parsed
            is JsonObject -> parsed["channels"] as? JsonArray
            else -> null
        } ?: error("Missing or invalid channels array in live catalog")

        val seenIds = LinkedHashSet<String>()
        val channels = ArrayList<SportsChannel>(channelsArray.size)

        for (element in channelsArray) {
            val obj = element as? JsonObject ?: continue
            val channel = parseChannel(obj) ?: continue
            if (seenIds.add(channel.id)) {
                channels.add(channel)
            }
        }

        SportsCatalogPayload(
            lastUpdated = lastUpdated,
            announcement = announcement,
            channels = channels,
            fetchedAtEpochMs = fetchedAtEpochMs,
        )
    }

    private fun parseChannel(obj: JsonObject): SportsChannel? {
        val id = obj.stringOrNull("id") ?: return null
        val name = obj.stringOrNull("name") ?: return null
        val streamUrl = obj.stringOrNull("stream_url")
            ?: obj.stringOrNull("url")
            ?: return null
        if (!isValidStreamUrl(streamUrl)) return null

        val logoUrl = obj.stringOrNull("logo")
            ?: obj.stringOrNull("logo_url")
            ?: obj.stringOrNull("icon")
            ?: obj.stringOrNull("image")

        val category = obj.stringOrNull("category")
        val rawLanguage = obj.stringOrNull("language") ?: obj.stringOrNull("lang")
        val rawQuality = obj.stringOrNull("quality")

        val cookie = obj.stringOrNull("cookie")
        val cookieExpireRaw = obj.longOrNull("cookie_expire")
        val cookieExpireSeconds = cookieExpireRaw?.let { value ->
            if (value > 10_000_000_000L) value / 1000L else value
        }
        val cookieExpireIst = obj.stringOrNull("cookie_expire_ist")
        val keyId = obj.stringOrNull("key_id") ?: obj.stringOrNull("keyId")
        val key = obj.stringOrNull("key")
        val (sonuxsClearKeys, customToken) = parseSonuxsField(obj["sonuxs"])
        val (keysArrayClearKeys, _) = parseSonuxsField(obj["keys"])
        val userAgent = customToken
            ?: obj.stringOrNull("user_agent")
            ?: obj.stringOrNull("userAgent")
            ?: obj.stringOrNull("ua")
        val referer = obj.stringOrNull("referer") ?: obj.stringOrNull("referrer")
        val origin = obj.stringOrNull("origin")
        val extraHeaders = (obj["headers"] as? JsonObject)?.entries
            ?.mapNotNull { (k, v) ->
                val value = (v as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                if (value != null) k to value else null
            }
            ?.toMap()
            .orEmpty()

        val combinedClearKeys = buildList {
            buildClearKeyPair(keyId, key)?.let(::add)
            sonuxsClearKeys?.split(',')?.forEach { pair ->
                if (pair.isNotBlank()) add(pair)
            }
            keysArrayClearKeys?.split(',')?.forEach { pair ->
                if (pair.isNotBlank()) add(pair)
            }
        }.distinct().joinToString(",").ifEmpty { null }

        val authConfig = SportsChannelAuthConfig(
            cookie = cookie,
            cookieExpireEpochSeconds = cookieExpireSeconds,
            cookieExpireDisplay = cookieExpireIst,
            clearKeyPairs = combinedClearKeys,
            customHeaderToken = userAgent,
            referer = referer,
            origin = origin,
            extraHeaders = extraHeaders,
        )

        val resolvedLogoUrl = logoUrl?.takeIf { isValidHttpUrl(it) }
            ?: resolveOnlineChannelLogoUrl(id, name)

        return SportsChannel(
            id = id,
            name = name,
            streamUrl = streamUrl,
            logoUrl = resolvedLogoUrl,
            category = category,
            language = resolveLanguage(rawLanguage, name),
            qualityBadge = resolveQualityBadge(rawQuality, name),
            networkGroup = resolveNetworkGroup(name, category),
            streamTypeHint = inferStreamType(streamUrl),
            authConfig = authConfig,
        )
    }

    internal fun buildClearKeyPair(keyId: String?, key: String?): String? {
        val cleanKid = keyId?.trim()?.replace("-", "")?.takeIf { hexRegex.matches(it) } ?: return null
        val cleanKey = key?.trim()?.replace("-", "")?.takeIf { hexRegex.matches(it) } ?: return null
        return "${cleanKid.lowercase()}:${cleanKey.lowercase()}"
    }

    /**
     * Parses `sonuxs` which may be either an array/object/string of `kid:key` ClearKey pairs
     * or a legacy custom User-Agent token string. Returns `(clearKeyPairs, customHeaderToken)`.
     */
    internal fun parseSonuxsField(element: JsonElement?): Pair<String?, String?> {
        if (element == null) return null to null
        return when (element) {
            is JsonArray -> {
                val pairs = element.flatMap { item ->
                    when (item) {
                        is JsonPrimitive -> parseClearKeyPairsFromText(item.contentOrNull)
                        is JsonObject -> listOfNotNull(
                            buildClearKeyPair(
                                item.stringOrNull("kid")
                                    ?: item.stringOrNull("key_id")
                                    ?: item.stringOrNull("keyId"),
                                item.stringOrNull("k") ?: item.stringOrNull("key"),
                            ),
                        )
                        else -> emptyList()
                    }
                }.distinct()
                pairs.joinToString(",").ifEmpty { null } to null
            }
            is JsonObject -> {
                val pairs = element.entries.mapNotNull { (kid, value) ->
                    buildClearKeyPair(kid, (value as? JsonPrimitive)?.contentOrNull)
                }.distinct()
                pairs.joinToString(",").ifEmpty { null } to null
            }
            is JsonPrimitive -> {
                val text = element.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                    ?: return null to null
                val pairs = parseClearKeyPairsFromText(text)
                if (pairs.isNotEmpty()) {
                    pairs.joinToString(",") to null
                } else {
                    null to text
                }
            }
        }
    }

    private fun parseClearKeyPairsFromText(text: String?): List<String> {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return emptyList()
        return raw.split(',', ';').mapNotNull { entry ->
            val colonIdx = entry.indexOf(':')
            if (colonIdx <= 0 || colonIdx >= entry.lastIndex) return@mapNotNull null
            buildClearKeyPair(entry.substring(0, colonIdx), entry.substring(colonIdx + 1))
        }
    }

    internal fun resolveQualityBadge(rawQuality: String?, name: String): SportsQualityBadge? {
        val explicit = rawQuality?.trim()?.uppercase()
        if (explicit != null) {
            return when {
                explicit.contains("HD") || explicit.contains("4K") -> SportsQualityBadge.HD
                explicit.contains("SD") -> SportsQualityBadge.SD
                else -> null
            }
        }
        return when {
            hdWordRegex.containsMatchIn(name) -> SportsQualityBadge.HD
            sdWordRegex.containsMatchIn(name) -> SportsQualityBadge.SD
            else -> null
        }
    }

    internal fun resolveLanguage(rawLanguage: String?, name: String): String? {
        val explicit = rawLanguage?.trim()?.takeIf { it.isNotBlank() }
        if (explicit != null) {
            return normalizeLanguageLabel(explicit)
        }
        val lower = name.lowercase()
        return when {
            lower.contains("telugu") -> SportsLanguageFilter.TELUGU.displayName
            lower.contains("tamil") -> SportsLanguageFilter.TAMIL.displayName
            lower.contains("hindi") -> SportsLanguageFilter.HINDI.displayName
            lower.contains("kannada") -> SportsLanguageFilter.KANNADA.displayName
            lower.contains("english") -> SportsLanguageFilter.ENGLISH.displayName
            else -> null
        }
    }

    private fun normalizeLanguageLabel(raw: String): String {
        val lower = raw.lowercase()
        return SportsLanguageFilter.entries.firstOrNull {
            it.displayName.lowercase() == lower
        }?.displayName ?: raw.replaceFirstChar { it.uppercaseChar() }
    }

    internal fun resolveNetworkGroup(name: String, category: String?): SportsNetworkGroup {
        val combined = "$name ${category.orEmpty()}".lowercase()
        return when {
            combined.contains("sony") -> SportsNetworkGroup.SONY_SPORTS
            combined.contains("star sports") || combined.contains("starsports") -> SportsNetworkGroup.STAR_SPORTS
            else -> SportsNetworkGroup.OTHER
        }
    }

    internal fun inferStreamType(streamUrl: String): String? {
        val path = streamUrl.substringBefore('?').lowercase()
        return when {
            path.endsWith(".mpd") || path.contains(".mpd") -> "dash"
            path.endsWith(".m3u8") || path.contains(".m3u8") -> "hls"
            path.endsWith(".ism") || path.endsWith(".isml") -> "ss"
            else -> null
        }
    }

    private fun isValidStreamUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    private fun isValidHttpUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.contentOrNull?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.longOrNull ?: primitive.contentOrNull?.trim()?.toLongOrNull()
    }
}
