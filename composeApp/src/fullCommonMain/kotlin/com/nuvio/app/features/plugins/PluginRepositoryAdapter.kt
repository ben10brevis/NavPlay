package com.nuvio.app.features.plugins

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

internal enum class PluginRepositoryStage(val label: String) {
    URL_VALIDATION("URL Validation"),
    MANIFEST("Manifest Fetch"),
    PLUGIN_LIST("Plugin List Fetch"),
    PROVIDER_DOWNLOAD("Provider Download"),
    PARSING("Manifest Parsing"),
}

internal class PluginRepositoryException(
    val stage: PluginRepositoryStage,
    val failedUrl: String,
    val httpStatusCode: Int? = null,
    val reason: String,
    cause: Throwable? = null,
) : IllegalStateException(
    buildString {
        append("[${stage.label}]")
        if (httpStatusCode != null) {
            append(" HTTP $httpStatusCode")
        }
        if (failedUrl.isNotBlank()) {
            append(" • $failedUrl")
        }
        if (reason.isNotBlank()) {
            append(" — $reason")
        }
    },
    cause,
)

@Serializable
internal data class CncVerseManifest(
    val name: String,
    val iconUrl: String? = null,
    val description: String? = null,
    val manifestVersion: Int = 1,
    val pluginLists: List<String> = emptyList(),
)

@Serializable
internal data class CncVerseProviderEntry(
    val name: String = "",
    val internalName: String? = null,
    val description: String? = null,
    val url: String = "",
    val iconUrl: String? = null,
    val language: String? = null,
    val tvTypes: List<String> = emptyList(),
    @SerialName("version") val version: JsonPrimitive? = null,
    val apiVersion: Int? = null,
    val fileHash: String? = null,
    val status: Int? = null,
    val authors: List<String> = emptyList(),
    val fileSize: Long? = null,
    val repositoryUrl: String? = null,
) {
    val versionString: String
        get() = version?.content?.takeIf { it.isNotBlank() } ?: "1"
}

internal sealed interface ParsedRepositoryManifest {
    data class Nuvio(val manifest: PluginManifest) : ParsedRepositoryManifest
    data class CncVerse(val manifest: CncVerseManifest) : ParsedRepositoryManifest
    data class DirectCncVerseList(val name: String, val entries: List<CncVerseProviderEntry>) : ParsedRepositoryManifest
}

internal object PluginUrlNormalizer {
    private val httpStatusRegex = Regex("""\bHTTP\s+(\d{3})\b|\bstatus\s+(\d{3})\b|\b(\d{3})\b""", RegexOption.IGNORE_CASE)

    fun normalizeManifestUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "Enter a plugin repository URL" }

        val withoutFragment = trimmed.substringBefore("#").trim()
        require(withoutFragment.isNotEmpty()) { "Enter a valid plugin repository URL" }

        val schemeMatch = Regex("""^([a-zA-Z][a-zA-Z0-9+.-]*)://(.*)$""").matchEntire(withoutFragment)
        val normalizedSchemeUrl = if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase()
            if (scheme != "http" && scheme != "https") {
                throw IllegalArgumentException("Unsupported URL scheme '$scheme'. Only HTTP and HTTPS are supported.")
            }
            "$scheme://${schemeMatch.groupValues[2]}"
        } else {
            "https://$withoutFragment"
        }

        val query = normalizedSchemeUrl.substringAfter("?", "")
        val pathPart = normalizedSchemeUrl.substringBefore("?").trimEnd('/')
        val afterScheme = pathPart.substringAfter("://")
        val host = afterScheme.substringBefore("/")
        require(host.isNotBlank() && (host.contains('.') || host.equals("localhost", ignoreCase = true) || host.contains(':'))) {
            "Enter a valid HTTP or HTTPS repository URL"
        }

        return if (query.isEmpty()) pathPart else "$pathPart?$query"
    }

    fun manifestFallbackUrl(normalizedUrl: String): String? {
        val query = normalizedUrl.substringAfter("?", "")
        val pathPart = normalizedUrl.substringBefore("?").trimEnd('/')
        val lastSegment = pathPart.substringAfterLast('/')
        if (pathPart.endsWith(".json", ignoreCase = true)) return null
        // Don't append /manifest.json to raw paste/gist/file URLs that already point to a specific paste or file.
        if (lastSegment.contains('.') && !lastSegment.equals(pathPart.substringAfter("://"), ignoreCase = true)) {
            return null
        }
        val fallbackPath = "$pathPart/manifest.json"
        return if (query.isEmpty()) fallbackPath else "$fallbackPath?$query"
    }

    fun ensureNormalizedForDedupe(url: String): String =
        runCatching { normalizeManifestUrl(url) }.getOrElse { url.trim() }

    fun resolveUrl(baseUrl: String, target: String): String {
        val trimmed = target.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed.substringBefore("#")
        }
        val cleanBase = baseUrl.substringBefore("#").substringBefore("?")
        if (trimmed.startsWith("/")) {
            val scheme = cleanBase.substringBefore("://")
            val host = cleanBase.substringAfter("://").substringBefore("/")
            return "$scheme://$host$trimmed"
        }
        val baseDir = if (cleanBase.endsWith(".json", ignoreCase = true)) {
            cleanBase.substringBeforeLast('/')
        } else {
            cleanBase.trimEnd('/')
        }
        return "$baseDir/${trimmed.trimStart('/')}"
    }

    fun extractHttpStatusCode(message: String?): Int? {
        if (message.isNullOrBlank()) return null
        val match = httpStatusRegex.find(message) ?: return null
        return match.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.toIntOrNull()
            ?.takeIf { it in 100..599 }
    }
}

internal object PluginFormatDetector {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseManifest(payload: String, manifestUrl: String): ParsedRepositoryManifest {
        val element = try {
            json.parseToJsonElement(payload)
        } catch (error: Throwable) {
            throw PluginRepositoryException(
                stage = PluginRepositoryStage.PARSING,
                failedUrl = manifestUrl,
                reason = error.message ?: "Invalid JSON manifest",
                cause = error,
            )
        }

        if (element is JsonArray) {
            val entries = parseCncVersePluginList(payload, manifestUrl)
            if (entries.isEmpty()) {
                throw PluginRepositoryException(
                    stage = PluginRepositoryStage.PARSING,
                    failedUrl = manifestUrl,
                    reason = "Plugin list is empty",
                )
            }
            val lastSegment = manifestUrl
                .substringBefore("?")
                .trimEnd('/')
                .substringAfterLast('/')
            val inferredName = lastSegment
                .substringBeforeLast('.')
                .ifBlank {
                    manifestUrl.substringAfter("://").substringBefore("/")
                }
            return ParsedRepositoryManifest.DirectCncVerseList(
                name = inferredName,
                entries = entries,
            )
        }

        val obj = element as? JsonObject
            ?: throw PluginRepositoryException(
                stage = PluginRepositoryStage.PARSING,
                failedUrl = manifestUrl,
                reason = "Repository manifest must be a JSON object or plugin array",
            )

        if (obj["pluginLists"] is JsonArray) {
            val cnc = try {
                json.decodeFromJsonElement(CncVerseManifest.serializer(), obj)
            } catch (error: Throwable) {
                throw PluginRepositoryException(
                    stage = PluginRepositoryStage.PARSING,
                    failedUrl = manifestUrl,
                    reason = "Failed to parse CNCVerse repository manifest: ${error.message}",
                    cause = error,
                )
            }
            if (cnc.name.isBlank()) {
                throw PluginRepositoryException(
                    stage = PluginRepositoryStage.PARSING,
                    failedUrl = manifestUrl,
                    reason = "CNCVerse repository manifest is missing 'name'",
                )
            }
            if (cnc.pluginLists.isEmpty()) {
                throw PluginRepositoryException(
                    stage = PluginRepositoryStage.PARSING,
                    failedUrl = manifestUrl,
                    reason = "CNCVerse repository manifest has an empty 'pluginLists'",
                )
            }
            return ParsedRepositoryManifest.CncVerse(cnc)
        }

        return try {
            ParsedRepositoryManifest.Nuvio(PluginManifestParser.parse(payload))
        } catch (error: Throwable) {
            throw PluginRepositoryException(
                stage = PluginRepositoryStage.PARSING,
                failedUrl = manifestUrl,
                reason = error.message ?: "Failed to parse plugin manifest",
                cause = error,
            )
        }
    }

    fun parseCncVersePluginList(payload: String, listUrl: String): List<CncVerseProviderEntry> {
        return try {
            json.decodeFromString<List<CncVerseProviderEntry>>(payload)
        } catch (error: Throwable) {
            throw PluginRepositoryException(
                stage = PluginRepositoryStage.PARSING,
                failedUrl = listUrl,
                reason = "Failed to parse CNCVerse plugin list: ${error.message}",
                cause = error,
            )
        }
    }
}

internal object CncVerseProviderAdapter {
    fun adapt(
        entry: CncVerseProviderEntry,
        repositoryUrl: String,
        resolvedDownloadUrl: String,
        fetchedJsCode: String?,
        previousScraper: PluginScraper?,
        cs3Supported: Boolean = supportsCs3Plugins(),
        cs3Downloaded: Boolean = false,
    ): PluginScraper {
        val cleanName = entry.name.ifBlank { entry.internalName ?: "Unnamed Provider" }
        val cleanId = (entry.internalName ?: cleanName)
            .lowercase()
            .replace(Regex("[^a-z0-9_-]"), "_")
        val scraperId = "${repositoryUrl.lowercase()}:cnc:$cleanId"

        val ext = resolvedDownloadUrl.substringBefore("?").substringAfterLast('.', "").lowercase()
        val isJsFormat = ext == "js" || ext == "mjs"
        val isCs3Format = ext == "cs3"
        val isCompatible = when {
            isJsFormat -> !fetchedJsCode.isNullOrBlank()
            isCs3Format -> cs3Supported && cs3Downloaded
            else -> false
        }

        val unsupportedReason = when {
            isCs3Format && !cs3Supported -> "CloudStream (.cs3) bytecode plugin — only supported on Android"
            isCs3Format && !cs3Downloaded -> "CloudStream (.cs3) plugin could not be downloaded"
            !isJsFormat && !isCs3Format -> "Unsupported provider format '.$ext' — NavPlay requires JavaScript/WASM or .cs3 plugins"
            isJsFormat && fetchedJsCode.isNullOrBlank() -> "Provider JavaScript source could not be loaded"
            else -> null
        }

        val mappedTypes = entry.tvTypes
            .map(::mapCncTvType)
            .distinct()
            .ifEmpty { listOf("movie", "tv") }

        val languages = listOfNotNull(entry.language?.trim()?.takeIf { it.isNotBlank() })
        val manifestActive = entry.status == null || entry.status != 0
        val enabled = if (isCompatible && manifestActive) {
            previousScraper?.enabled ?: true
        } else {
            false
        }

        return PluginScraper(
            id = scraperId,
            repositoryUrl = repositoryUrl,
            name = cleanName,
            description = entry.description?.takeIf { it.isNotBlank() }
                ?: buildString {
                    if (entry.authors.isNotEmpty()) {
                        append("By ${entry.authors.joinToString(", ")}")
                    }
                    entry.internalName?.takeIf { it.isNotBlank() && it != cleanName }?.let {
                        if (isNotEmpty()) append(" • ")
                        append(it)
                    }
                },
            version = entry.versionString,
            filename = resolvedDownloadUrl,
            supportedTypes = mappedTypes,
            enabled = enabled,
            manifestEnabled = isCompatible && manifestActive,
            hasSettings = false,
            logo = entry.iconUrl?.takeIf { it.isNotBlank() },
            contentLanguage = languages,
            formats = listOfNotNull(ext.takeIf { it.isNotBlank() }),
            code = if (isCompatible) fetchedJsCode.orEmpty() else "",
            compatibility = if (isCompatible) PluginProviderCompatibility.COMPATIBLE else PluginProviderCompatibility.UNSUPPORTED,
            unsupportedReason = unsupportedReason,
            sourceUrl = resolvedDownloadUrl,
            internalName = entry.internalName,
            fileHash = entry.fileHash,
            apiVersion = entry.apiVersion,
            providerStatus = entry.status,
        )
    }

    private fun mapCncTvType(tvType: String): String = when (tvType.trim().lowercase()) {
        "movie", "animemovie" -> "movie"
        "tvseries", "anime", "ova", "asian_drama", "cartoons", "documentary", "tv" -> "tv"
        else -> tvType.trim().lowercase()
    }
}
