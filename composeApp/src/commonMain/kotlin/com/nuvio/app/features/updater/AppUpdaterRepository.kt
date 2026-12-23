package com.nuvio.app.features.updater

import com.nuvio.app.features.addons.httpRequestRaw
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.updates_github_api_error
import org.jetbrains.compose.resources.getString

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String? = null,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("html_url") val htmlUrl: String? = null,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
internal data class GitHubAssetDto(
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    val size: Long? = null,
    @SerialName("content_type") val contentType: String? = null,
)

internal class NoChannelReleaseException : IllegalStateException("No release found for this channel")

internal object AppUpdaterRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun getLatestChannelUpdate(
        channel: UpdateChannel,
        isLiteBuild: Boolean,
    ): Result<AppUpdate> = runCatching {
        val abis = AppUpdaterPlatform.getSupportedAbis()
        val response = httpRequestRaw(
            method = "GET",
            url = "https://api.github.com/repos/ben10brevis/NavPlay/${releasePath(channel)}",
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "User-Agent" to "NuvioMobile",
            ),
            body = "",
        )
        currentCoroutineContext().ensureActive()
        if (response.status in 200..299) {
            selectUpdate(response.body, channel, abis, isLiteBuild)?.let { return@runCatching it }
        }

        if (channel == UpdateChannel.STABLE && response.status in 200..299) {
            val fallbackResponse = httpRequestRaw(
                method = "GET",
                url = "https://api.github.com/repos/ben10brevis/NavPlay/releases?per_page=20",
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "User-Agent" to "NuvioMobile",
                ),
                body = "",
            )
            currentCoroutineContext().ensureActive()
            if (fallbackResponse.status in 200..299) {
                val releases = json.decodeFromString<List<GitHubReleaseDto>>(fallbackResponse.body)
                selectUpdateFromList(releases, channel, abis, isLiteBuild)?.let { return@runCatching it }
            }
        }

        // GitHub API can return 403/429 under unauthenticated rate limits; fall back to GitHub web Atom + expanded_assets.
        fetchFromGitHubWebFallback(channel, abis, isLiteBuild)?.let { return@runCatching it }

        if (response.status !in 200..299 && response.status != 404) {
            error(getString(Res.string.updates_github_api_error, response.status))
        }
        throw NoChannelReleaseException()
    }

    internal fun releasePath(channel: UpdateChannel): String = when (channel) {
        UpdateChannel.STABLE -> "releases/latest"
        UpdateChannel.BETA -> "releases?per_page=100"
    }

    internal fun selectUpdate(
        responseBody: String,
        channel: UpdateChannel,
        supportedAbis: List<String>,
        isLiteBuild: Boolean = false,
    ): AppUpdate? {
        val releases = when (channel) {
            UpdateChannel.STABLE -> listOf(json.decodeFromString<GitHubReleaseDto>(responseBody))
            UpdateChannel.BETA -> json.decodeFromString<List<GitHubReleaseDto>>(responseBody)
        }
        return selectUpdateFromList(releases, channel, supportedAbis, isLiteBuild)
    }

    private fun selectUpdateFromList(
        releases: List<GitHubReleaseDto>,
        channel: UpdateChannel,
        supportedAbis: List<String>,
        isLiteBuild: Boolean,
    ): AppUpdate? = ReleaseSelector.eligibleReleases(releases, channel).firstNotNullOfOrNull { release ->
            val asset = chooseBestApkAsset(release.assets, supportedAbis, isLiteBuild) ?: return@firstNotNullOfOrNull null
            val tag = release.tagName?.takeIf { VersionUtils.parse(it) != null }
                ?: release.name.orEmpty()
            AppUpdate(
                tag = tag,
                title = release.name?.takeIf { it.isNotBlank() } ?: tag,
                notes = release.body.orEmpty()
                    .replace("<!-- navplay-force-update -->", "", ignoreCase = true)
                    .replace(Regex("(?im)^\\s*NAVPLAY-FORCE-UPDATE\\s*:\\s*true\\s*$"), "")
                    .trim(),
                releaseUrl = release.htmlUrl,
                assetName = asset.name,
                assetUrl = asset.browserDownloadUrl,
                assetSizeBytes = asset.size,
                isForced = release.body.orEmpty().contains("<!-- navplay-force-update -->", ignoreCase = true) ||
                    Regex("(?im)^\\s*NAVPLAY-FORCE-UPDATE\\s*:\\s*true\\s*$").containsMatchIn(release.body.orEmpty()),
            )
        }

    private fun chooseBestApkAsset(
        assets: List<GitHubAssetDto>,
        supportedAbis: List<String>,
        isLiteBuild: Boolean,
    ): GitHubAssetDto? {
        val apkAssets = assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) ||
                asset.contentType == "application/vnd.android.package-archive"
        }
        val variantAssets = apkAssets.filter { asset ->
            val isLiteAsset = asset.name.contains("-lite", ignoreCase = true)
            isLiteAsset == isLiteBuild
        }
        if (variantAssets.isEmpty()) return null
        val preferredAssets = variantAssets
        for (abi in supportedAbis) {
            preferredAssets.firstOrNull { it.name.contains(abi, ignoreCase = true) }?.let { return it }
        }
        return preferredAssets.firstOrNull { asset ->
            val name = asset.name.lowercase()
            name.contains("universal") || name.contains("all")
        } ?: preferredAssets.firstOrNull { asset ->
            val name = asset.name.lowercase()
            !name.contains("arm64") && !name.contains("armeabi") && !name.contains("x86")
        }
    }

    private suspend fun fetchFromGitHubWebFallback(
        channel: UpdateChannel,
        supportedAbis: List<String>,
        isLiteBuild: Boolean,
    ): AppUpdate? {
        val atomResponse = httpRequestRaw(
            method = "GET",
            url = "https://github.com/ben10brevis/NavPlay/releases.atom",
            headers = mapOf("User-Agent" to "NuvioMobile"),
            body = "",
        )
        currentCoroutineContext().ensureActive()
        if (atomResponse.status !in 200..299) return null

        val entries = Regex("<entry>([\\s\\S]*?)</entry>")
            .findAll(atomResponse.body)
            .mapNotNull { match ->
                val block = match.groupValues[1]
                val href = Regex("""<link[^>]*href="([^"]+/releases/tag/([^"]+))"""")
                    .find(block)
                    ?: return@mapNotNull null
                val releaseUrl = href.groupValues[1]
                val tag = href.groupValues[2]
                val title = Regex("""<title>([\s\S]*?)</title>""")
                    .find(block)?.groupValues?.get(1)?.trim().orEmpty().ifBlank { tag }
                val rawContent = Regex("""<content[^>]*>([\s\S]*?)</content>""")
                    .find(block)?.groupValues?.get(1).orEmpty()
                val notes = decodeBasicEntities(rawContent)
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                val version = VersionUtils.parse(tag) ?: return@mapNotNull null
                val isPrerelease = version.prerelease.isNotEmpty() ||
                    Regex("(?:^|[\\s._-])(alpha|beta|rc|preview)(?:[\\s._-]|$)", RegexOption.IGNORE_CASE)
                        .containsMatchIn(title)
                if (channel != UpdateChannel.BETA && isPrerelease) return@mapNotNull null
                Triple(tag, version, Triple(title, releaseUrl, notes))
            }
            .sortedByDescending { it.second }
            .toList()

        for ((tag, _, meta) in entries) {
            val (title, releaseUrl, notes) = meta
            val assetsResponse = httpRequestRaw(
                method = "GET",
                url = "https://github.com/ben10brevis/NavPlay/releases/expanded_assets/$tag",
                headers = mapOf("User-Agent" to "NuvioMobile"),
                body = "",
            )
            currentCoroutineContext().ensureActive()
            if (assetsResponse.status !in 200..299) continue
            val assets = Regex("""href="([^"]+/releases/download/[^"]+\.apk)"""")
                .findAll(assetsResponse.body)
                .map { m ->
                    val path = m.groupValues[1]
                    val fullUrl = if (path.startsWith("http")) path else "https://github.com$path"
                    val fileName = fullUrl.substringAfterLast('/')
                    GitHubAssetDto(name = fileName, browserDownloadUrl = fullUrl)
                }
                .toList()
            val chosen = chooseBestApkAsset(assets, supportedAbis, isLiteBuild) ?: continue
            return AppUpdate(
                tag = tag,
                title = title,
                notes = notes,
                releaseUrl = releaseUrl,
                assetName = chosen.name,
                assetUrl = chosen.browserDownloadUrl,
                assetSizeBytes = chosen.size,
                isForced = false,
            )
        }
        return null
    }

    private fun decodeBasicEntities(text: String): String =
        text.replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
}
