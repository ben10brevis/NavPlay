package com.nuvio.app.features.addons

import com.nuvio.app.core.storage.DesktopStorageSupport
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private const val ADDON_STORE = "nuvio_addons"
private val addonJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

private val desktopAddonHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

internal actual object AddonStorage {
    actual fun loadInstalledAddonUrls(profileId: Int): List<String> {
        val raw = DesktopStorageSupport.getString(ADDON_STORE, "urls_p$profileId") ?: return emptyList()
        return runCatching { addonJson.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    actual fun saveInstalledAddonUrls(profileId: Int, urls: List<String>) {
        DesktopStorageSupport.putString(ADDON_STORE, "urls_p$profileId", addonJson.encodeToString(urls))
    }

    actual fun loadAddonEnabledStates(profileId: Int): Map<String, Boolean> {
        val raw = DesktopStorageSupport.getString(ADDON_STORE, "enabled_p$profileId") ?: return emptyMap()
        return runCatching { addonJson.decodeFromString<Map<String, Boolean>>(raw) }.getOrDefault(emptyMap())
    }

    actual fun saveAddonEnabledStates(profileId: Int, states: Map<String, Boolean>) {
        DesktopStorageSupport.putString(ADDON_STORE, "enabled_p$profileId", addonJson.encodeToString(states))
    }

    actual fun hasSeededDefaultCatalogAddon(profileId: Int): Boolean =
        DesktopStorageSupport.getBoolean(ADDON_STORE, "seeded_default_p$profileId", false)

    actual fun markDefaultCatalogAddonSeeded(profileId: Int) {
        DesktopStorageSupport.putBoolean(ADDON_STORE, "seeded_default_p$profileId", true)
    }
}

actual suspend fun httpGetText(url: String): String =
    httpGetTextWithHeaders(url, emptyMap())

actual suspend fun httpPostJson(url: String, body: String): String =
    httpPostJsonWithHeaders(url, body, emptyMap())

actual suspend fun httpGetTextWithHeaders(
    url: String,
    headers: Map<String, String>,
): String {
    val resp = httpRequestRaw("GET", url, headers, "", followRedirects = true, maxResponseBodyBytes = 8 * 1024 * 1024)
    if (resp.status !in 200..299) {
        throw IOException("HTTP ${resp.status} for $url")
    }
    return resp.body
}

actual suspend fun httpPostJsonWithHeaders(
    url: String,
    body: String,
    headers: Map<String, String>,
): String {
    val merged = LinkedHashMap(headers)
    if (merged.keys.none { it.equals("Content-Type", ignoreCase = true) }) {
        merged["Content-Type"] = "application/json; charset=utf-8"
    }
    val resp = httpRequestRaw("POST", url, merged, body, followRedirects = true, maxResponseBodyBytes = 8 * 1024 * 1024)
    if (resp.status !in 200..299) {
        throw IOException("HTTP ${resp.status} for $url")
    }
    return resp.body
}

actual suspend fun httpRequestRaw(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String,
    followRedirects: Boolean,
    maxResponseBodyBytes: Int,
    bodyBytes: ByteArray?,
): RawHttpResponse = withContext(Dispatchers.IO) {
    val upperMethod = method.uppercase()
    val client = if (followRedirects) {
        desktopAddonHttpClient
    } else {
        desktopAddonHttpClient.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }
    val reqBuilder = Request.Builder().url(url)
    headers.forEach { (k, v) -> reqBuilder.header(k, v) }
    val requestBody = when (upperMethod) {
        "GET", "HEAD" -> null
        else -> {
            val bytes = bodyBytes ?: body.encodeToByteArray()
            val contentType = headers.entries.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }?.value
                ?: "application/json; charset=utf-8"
            bytes.toRequestBody(contentType.toMediaTypeOrNull())
        }
    }
    reqBuilder.method(upperMethod, requestBody)
    client.newCall(reqBuilder.build()).execute().use { resp ->
        val rawBytes = resp.body?.bytes() ?: ByteArray(0)
        val clipped = if (rawBytes.size > maxResponseBodyBytes) {
            rawBytes.copyOf(maxResponseBodyBytes)
        } else {
            rawBytes
        }
        val headerMap = LinkedHashMap<String, String>()
        resp.headers.names().forEach { name ->
            headerMap[name] = resp.headers.values(name).joinToString(", ")
        }
        RawHttpResponse(
            status = resp.code,
            statusText = resp.message,
            url = resp.request.url.toString(),
            body = clipped.decodeToString(),
            headers = headerMap,
            bodyBytes = clipped,
        )
    }
}
