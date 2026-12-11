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

internal class NoChannelReleaseException : IllegalStateException()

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
        if (response.status != 404) {
            if (response.status !in 200..299) {
                error(getString(Res.string.updates_github_api_error, response.status))
            }
            selectUpdate(response.body, channel, abis, isLiteBuild)?.let { return@runCatching it }
        }

        if (channel == UpdateChannel.STABLE) {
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
            if (fallbackResponse.status == 404) throw NoChannelReleaseException()
            if (fallbackResponse.status !in 200..299) {
                error(getString(Res.string.updates_github_api_error, fallbackResponse.status))
            }
            val releases = json.decodeFromString<List<GitHubReleaseDto>>(fallbackResponse.body)
            selectUpdateFromList(releases, channel, abis, isLiteBuild)?.let { return@runCatching it }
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
            val isLiteAsset = asset.name.contains("-Lite-", ignoreCase = true)
            isLiteAsset == isLiteBuild
        }
        if (variantAssets.isEmpty()) return null
        for (abi in supportedAbis) {
            variantAssets.firstOrNull { it.name.contains(abi, ignoreCase = true) }?.let { return it }
        }
        return variantAssets.firstOrNull { asset ->
            val name = asset.name.lowercase()
            name.contains("universal") || name.contains("all")
        } ?: variantAssets.firstOrNull()
    }
}
