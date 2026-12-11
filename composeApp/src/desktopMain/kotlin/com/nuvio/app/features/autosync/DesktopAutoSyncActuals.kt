package com.nuvio.app.features.autosync

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private val autoSyncClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

internal actual suspend fun <T> autoSyncHttpGet(
    url: String,
    headers: Map<String, String>,
    kind: AutoSyncHttpClientKind,
    timeoutMs: Long?,
    block: suspend (AutoSyncHttpResponse) -> T,
): T {
    val client = if (timeoutMs != null && timeoutMs > 0L) {
        autoSyncClient.newBuilder()
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()
    } else autoSyncClient

    val req = Request.Builder().url(url).apply {
        headers.forEach { (k, v) -> header(k, v) }
    }.build()

    val resp = withContext(Dispatchers.IO) { client.newCall(req).execute() }
    return resp.use { r ->
        val stream = r.body?.byteStream()
        val body = object : AutoSyncHttpBody {
            override suspend fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                withContext(Dispatchers.IO) {
                    stream?.read(buffer, offset, length) ?: -1
                }
        }
        val headerMap = LinkedHashMap<String, String>()
        r.headers.names().forEach { name ->
            headerMap[name.lowercase()] = r.headers.values(name).joinToString(",")
        }
        block(
            AutoSyncHttpResponse(
                status = r.code,
                statusText = r.message,
                finalUrl = r.request.url.toString(),
                headers = headerMap,
                body = body,
            ),
        )
    }
}

internal actual fun autoSyncIsCharsetSupported(charsetName: String): Boolean =
    runCatching { Charset.isSupported(charsetName) }.getOrDefault(false)

internal actual fun autoSyncDecodeBytes(
    bytes: ByteArray,
    offset: Int,
    length: Int,
    charsetName: String,
    strict: Boolean,
): String? = runCatching {
    val charset = Charset.forName(charsetName)
    val decoder = charset.newDecoder()
    if (strict) {
        decoder.onMalformedInput(CodingErrorAction.REPORT)
        decoder.onUnmappableCharacter(CodingErrorAction.REPORT)
    } else {
        decoder.onMalformedInput(CodingErrorAction.REPLACE)
        decoder.onUnmappableCharacter(CodingErrorAction.REPLACE)
    }
    decoder.decode(ByteBuffer.wrap(bytes, offset, length)).toString()
}.getOrNull()
