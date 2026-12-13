package com.nuvio.app.core.network

import com.nuvio.app.core.storage.DesktopStorageSupport
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val SERVER_CONFIG_STORE = "nuvio_server_configuration"
private val serverConfigJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class PersistedDesktopServerConfig(
    val backendUrl: String,
    val publishableKey: String,
    val emailPasswordAuth: Boolean = true,
    val tvLogin: Boolean = true,
    val watchParty: Boolean = true,
    val discoveryUrl: String? = null,
    val fallbackBackendUrl: String? = null,
)

internal actual object ServerConfigurationStorage {
    actual fun loadCustom(): ServerConfiguration? {
        val raw = DesktopStorageSupport.loadPayload(SERVER_CONFIG_STORE) ?: return null
        val dto = runCatching { serverConfigJson.decodeFromString<PersistedDesktopServerConfig>(raw) }.getOrNull()
            ?: return null
        if (dto.backendUrl.isBlank() || dto.publishableKey.isBlank()) return null
        return ServerConfiguration(
            backendUrl = dto.backendUrl,
            publishableKey = dto.publishableKey,
            capabilities = ServerCapabilities(
                emailPasswordAuth = dto.emailPasswordAuth,
                tvLogin = dto.tvLogin,
                watchParty = dto.watchParty,
            ),
            isCustom = true,
            discoveryUrl = dto.discoveryUrl,
            fallbackBackendUrl = dto.fallbackBackendUrl,
        )
    }

    actual fun saveCustom(configuration: ServerConfiguration): Boolean = runCatching {
        val dto = PersistedDesktopServerConfig(
            backendUrl = configuration.backendUrl,
            publishableKey = configuration.publishableKey,
            emailPasswordAuth = configuration.capabilities.emailPasswordAuth,
            tvLogin = configuration.capabilities.tvLogin,
            watchParty = configuration.capabilities.watchParty,
            discoveryUrl = configuration.discoveryUrl,
            fallbackBackendUrl = configuration.fallbackBackendUrl,
        )
        DesktopStorageSupport.savePayload(SERVER_CONFIG_STORE, serverConfigJson.encodeToString(dto))
        true
    }.getOrDefault(false)

    actual fun useOfficial(): Boolean {
        DesktopStorageSupport.savePayload(SERVER_CONFIG_STORE, null)
        return true
    }
}
