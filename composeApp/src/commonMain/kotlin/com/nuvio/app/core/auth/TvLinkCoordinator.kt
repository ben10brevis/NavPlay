package com.nuvio.app.core.auth

import com.nuvio.app.core.network.SupabaseProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val TV_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

object TvLinkCoordinator {
    fun uniqueAccountCode(userId: String): String {
        if (userId.isBlank()) return "NP-0000-0000"
        var h = -0x340d631b7bdddcdbL
        for (ch in userId) {
            h = h xor ch.code.toLong()
            h *= 0x100000001b3L
        }
        val chars = CharArray(8)
        var v = h
        for (i in 0 until 8) {
            val idx = ((v ushr (i * 5)) and 0x1FL).toInt() % TV_CODE_ALPHABET.length
            chars[i] = TV_CODE_ALPHABET[idx]
        }
        return "NP-${chars.concatToString(0, 4)}-${chars.concatToString(4, 8)}"
    }

    fun parseTvQrPayload(raw: String): Pair<String, String>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("navplay://tv-link", ignoreCase = true)) return null
        val query = trimmed.substringAfter('?', "")
        if (query.isBlank()) return null
        val params = query.split('&').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null else part.substring(0, eq) to part.substring(eq + 1)
        }.toMap()
        val sessionId = params["s"]?.trim().orEmpty()
        val secret = params["k"]?.trim().orEmpty()
        if (sessionId.isBlank() || secret.isBlank()) return null
        return sessionId to secret
    }

    suspend fun approveTvSession(sessionId: String, secret: String): Result<Unit> =
        com.nuvio.app.core.concurrent.suspendRunCatching {
        val session = SupabaseProvider.client.auth.currentSessionOrNull()
            ?: error("Sign in to your NavPlay account first.")
        val refreshToken = session.refreshToken.takeIf { it.isNotBlank() }
            ?: error("Active session has no refresh token. Please sign out and sign in again.")
        val encrypted = xorEncryptToBase64(refreshToken, secret)
        val channel = SupabaseProvider.client.realtime.channel("tv-link:$sessionId")
        channel.subscribe(blockUntilSubscribed = true)
        try {
            channel.broadcast(
                event = "auth_grant",
                message = buildJsonObject {
                    put("payload", encrypted)
                    put("email", session.user?.email.orEmpty())
                },
            )
        } finally {
            runCatching { channel.unsubscribe() }
        }
    }

    suspend fun listenForAccountCodeRequests(
        accountCode: String,
        onStatus: (String) -> Unit,
    ) {
        val normalized = accountCode.trim().uppercase()
        val channel = SupabaseProvider.client.realtime.channel("tv-account:$normalized")
        val requests: Flow<Pair<String, String>> = channel.broadcastFlow<JsonObject>(event = "tv_link_request")
            .mapNotNull { msg ->
                val sid = msg["sessionId"]?.jsonPrimitive?.content?.trim().orEmpty()
                val sec = msg["secret"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (sid.isNotBlank() && sec.isNotBlank()) sid to sec else null
            }
        channel.subscribe(blockUntilSubscribed = true)
        try {
            requests.collect { (sessionId, secret) ->
                val result = approveTvSession(sessionId, secret)
                if (result.isSuccess) {
                    onStatus("TV linked successfully!")
                } else {
                    onStatus("TV link failed: ${result.exceptionOrNull()?.message ?: "Unknown error"}")
                }
            }
        } finally {
            runCatching { channel.unsubscribe() }
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun xorEncryptToBase64(plainText: String, secret: String): String {
        val data = plainText.encodeToByteArray()
        val key = secret.encodeToByteArray()
        val out = ByteArray(data.size)
        for (i in data.indices) {
            out[i] = (data[i].toInt() xor key[i % key.size].toInt()).toByte()
        }
        return Base64.encode(out)
    }
}
