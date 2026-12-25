package com.nuvio.app.core.deeplink

import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.tracking.ensureTrackingProvidersRegistered
import com.nuvio.app.features.party.PARTY_CODE_LENGTH
import com.nuvio.app.features.party.normalizePartyCode
import com.nuvio.app.features.player.infusePlaybackCallbacks
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import io.ktor.http.Url
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface AppDeepLink {
    data class Meta(
        val type: String,
        val id: String,
    ) : AppDeepLink

    data class AddonInstall(
        val manifestUrl: String,
    ) : AppDeepLink

    data object Downloads : AppDeepLink

    data object Search : AppDeepLink

    data object Library : AppDeepLink

    data class Party(
        val code: String,
    ) : AppDeepLink
}

internal object AppDeepLinkRepository {
    private val _pendingDeepLink = MutableStateFlow<AppDeepLink?>(null)
    val pendingDeepLink: StateFlow<AppDeepLink?> = _pendingDeepLink.asStateFlow()

    fun handleUrl(url: String) {
        parseAppDeepLink(url)?.let { deepLink ->
            _pendingDeepLink.value = deepLink
        }
    }

    fun markConsumed(deepLink: AppDeepLink) {
        if (_pendingDeepLink.value == deepLink) {
            _pendingDeepLink.value = null
        }
    }
}

private val deepLinkAuthScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

fun handleAppUrl(url: String) {
    val normalizedUrl = url.trim()
    if (normalizedUrl.isBlank()) return
    if (infusePlaybackCallbacks.handleUrl(normalizedUrl)) return
    if (normalizedUrl.contains("auth/callback", ignoreCase = true) ||
        normalizedUrl.contains("access_token=", ignoreCase = true) ||
        (normalizedUrl.contains("auth", ignoreCase = true) && normalizedUrl.contains("code=", ignoreCase = true))
    ) {
        deepLinkAuthScope.launch {
            AuthRepository.handleAuthDeepLink(normalizedUrl)
        }
        return
    }

    ensureTrackingProvidersRegistered()
    TrackingProviderRegistry.handleAuthCallback(normalizedUrl)
    AppDeepLinkRepository.handleUrl(normalizedUrl)
}

const val NAVPLAY_WEB_BASE_URL = "https://navplay.vercel.app"

private val navPlayWebHosts = setOf(
    "navplay.vercel.app",
    "bingewatch.vercel.app",
    "ben10brevis.github.io",
)

fun buildMetaDeepLinkUrl(
    type: String,
    id: String,
): String = buildString {
    append("navplay://meta?type=")
    append(type.trim().encodeURLParameter())
    append("&id=")
    append(id.trim().encodeURLParameter())
}

fun buildMetaWebShareUrl(
    type: String,
    id: String,
    imdbId: String? = null,
): String {
    val normalizedType = normalizeDeepLinkMediaType(type).ifBlank { type.trim().lowercase().ifBlank { "movie" } }
    val resolvedId = imdbId?.trim()?.takeIf(String::isNotBlank) ?: id.trim()
    return buildString {
        append(NAVPLAY_WEB_BASE_URL)
        append("/?id=")
        append(resolvedId.encodeURLParameter())
        append("&type=")
        append(normalizedType.encodeURLParameter())
    }
}

fun buildDownloadsDeepLinkUrl(): String = "navplay://downloads"

internal fun parseAppDeepLink(url: String): AppDeepLink? {
    val parsedUrl = runCatching { Url(url) }.getOrNull() ?: return null
    val scheme = parsedUrl.protocol.name.lowercase()
    if (scheme == "stremio") {
        return if (looksLikeAddonHost(parsedUrl.host.lowercase())) {
            customSchemeToHttpsUrl(url, scheme)?.let(AppDeepLink::AddonInstall)
        } else {
            null
        }
    }
    val host = parsedUrl.host.lowercase()
    val pathSegments = parsedUrl.pathSegments.map(String::trim).filter(String::isNotBlank)
    if (scheme == "https") {
        if (host == "nuvio.tv" && pathSegments.firstOrNull() == "party") {
            return partyDeepLink(pathSegments.getOrNull(1))
        }
        if (host in navPlayWebHosts) {
            val segments = if (host == "ben10brevis.github.io" && pathSegments.firstOrNull()?.equals("bingewatch", ignoreCase = true) == true) {
                pathSegments.drop(1)
            } else {
                pathSegments
            }
            return parseWebShareDeepLink(parsedUrl, segments)
        }
        return null
    }
    if (scheme != "nuvio" && scheme != "navplay") return null

    return when (host) {
        "meta" -> {
            parseMetaFromParameters(parsedUrl)
                ?: parseMetaFromPath(pathSegments)
        }

        "detail", "details", "open", "watch" -> parseMetaFromPath(pathSegments)

        "movie", "movies", "series", "show", "shows", "tv" -> {
            val type = normalizeDeepLinkMediaType(host)
            val id = pathSegments.firstOrNull()?.let(::normalizeDeepLinkId).orEmpty()
            if (type.isBlank() || id.isBlank()) null else AppDeepLink.Meta(type = type, id = id)
        }

        "imdb", "tmdb" -> parseProviderMetaDeepLink(host, pathSegments, parsedUrl)

        "downloads" -> AppDeepLink.Downloads

        "search" -> AppDeepLink.Search

        "library" -> AppDeepLink.Library

        "party" -> partyDeepLink(pathSegments.firstOrNull() ?: firstParameter(parsedUrl, "code"))

        "auth" -> null

        else -> {
            if (looksLikeAddonHost(host)) {
                customSchemeToHttpsUrl(url, scheme)?.let(AppDeepLink::AddonInstall)
            } else {
                null
            }
        }
    }
}

private fun parseWebShareDeepLink(
    parsedUrl: Url,
    segments: List<String>,
): AppDeepLink? {
    val first = segments.firstOrNull()?.lowercase()
    if (first == "party") {
        return partyDeepLink(segments.getOrNull(1) ?: firstParameter(parsedUrl, "code"))
    }

    // e.g. https://navplay.vercel.app/?id=tt0816692&type=movie
    parseMetaFromParameters(parsedUrl, defaultType = "movie")?.let { return it }

    // e.g. https://navplay.vercel.app/id=tt0816692
    val inlineIdSegment = segments.firstOrNull { it.startsWith("id=", ignoreCase = true) }
    if (inlineIdSegment != null) {
        val id = normalizeDeepLinkId(inlineIdSegment.substringAfter("="))
        if (id.isNotBlank()) {
            val type = firstParameter(parsedUrl, "type", "mediaType", "media_type")
                ?.let(::normalizeDeepLinkMediaType)
                ?.takeIf(String::isNotBlank)
                ?: "movie"
            return AppDeepLink.Meta(type = type, id = id)
        }
    }

    // e.g. https://navplay.vercel.app/movie/tt0816692 or /meta/movie/tt0816692
    if (first == "meta" || first == "detail" || first == "details" || first == "open" || first == "watch") {
        return parseMetaFromPath(segments.drop(1))
    }
    val typeFromPath = first?.let(::normalizeDeepLinkMediaType).orEmpty()
    if (typeFromPath.isNotBlank()) {
        val id = segments.getOrNull(1)?.let(::normalizeDeepLinkId).orEmpty()
        if (id.isNotBlank()) return AppDeepLink.Meta(type = typeFromPath, id = id)
    }
    return null
}

private fun partyDeepLink(code: String?): AppDeepLink.Party? =
    code?.let(::normalizePartyCode)?.takeIf { it.length == PARTY_CODE_LENGTH }?.let(AppDeepLink::Party)

private fun parseMetaFromParameters(
    parsedUrl: Url,
    defaultType: String = "",
): AppDeepLink.Meta? {
    val type = firstParameter(parsedUrl, "type", "mediaType", "media_type")
        ?.let(::normalizeDeepLinkMediaType)
        ?.takeIf(String::isNotBlank)
        ?: defaultType
    val id = firstParameter(parsedUrl, "id", "imdb", "imdbId", "imdb_id")
        ?.let(::normalizeDeepLinkId)
        ?: firstParameter(parsedUrl, "tmdb", "tmdbId", "tmdb_id")
            ?.let { "tmdb:${it.removePrefix("tmdb:").trim()}" }
        ?: ""
    return if (type.isBlank() || id.isBlank()) null else AppDeepLink.Meta(type = type, id = id)
}

private fun parseMetaFromPath(pathSegments: List<String>): AppDeepLink.Meta? {
    if (pathSegments.size < 2) return null
    val type = normalizeDeepLinkMediaType(pathSegments[0])
    val id = normalizeDeepLinkId(pathSegments[1])
    return if (type.isBlank() || id.isBlank()) null else AppDeepLink.Meta(type = type, id = id)
}

private fun parseProviderMetaDeepLink(
    provider: String,
    pathSegments: List<String>,
    parsedUrl: Url,
): AppDeepLink.Meta? {
    val first = pathSegments.firstOrNull().orEmpty()
    val second = pathSegments.getOrNull(1).orEmpty()
    val firstAsType = normalizeDeepLinkMediaType(first)
    val queryType = firstParameter(parsedUrl, "type", "mediaType", "media_type")
        ?.let(::normalizeDeepLinkMediaType)
        .orEmpty()
    val type = firstAsType.ifBlank { queryType }
    val rawId = if (firstAsType.isNotBlank()) second else first
    val id = when (provider) {
        "tmdb" -> rawId.removePrefix("tmdb:").trim().takeIf(String::isNotBlank)?.let { "tmdb:$it" }
        else -> normalizeDeepLinkId(rawId).takeIf(String::isNotBlank)
    }.orEmpty()
    return if (type.isBlank() || id.isBlank()) null else AppDeepLink.Meta(type = type, id = id)
}

private fun firstParameter(parsedUrl: Url, vararg keys: String): String? =
    keys.firstNotNullOfOrNull { key ->
        parsedUrl.parameters[key]?.trim()?.takeIf(String::isNotBlank)
    }

private fun normalizeDeepLinkMediaType(value: String): String =
    when (value.trim().lowercase()) {
        "movie", "movies", "film", "films" -> "movie"
        "series", "show", "shows", "tv", "tvshow", "tvshows" -> "series"
        else -> ""
    }

private fun normalizeDeepLinkId(value: String): String =
    value.trim()
        .removePrefix("imdb:")
        .takeIf(String::isNotBlank)
        .orEmpty()

private fun looksLikeAddonHost(host: String): Boolean =
    host.contains('.') ||
        host.equals("localhost", ignoreCase = true) ||
        host.any(Char::isDigit)

private fun customSchemeToHttpsUrl(url: String, scheme: String): String? {
    val prefix = "$scheme://"
    val rest = url.trim()
        .takeIf { it.startsWith(prefix, ignoreCase = true) }
        ?.substring(prefix.length)
        ?.takeIf { it.isNotBlank() && !it.startsWith("/") }
        ?: return null
    return "https://$rest"
}
