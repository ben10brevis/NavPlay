package com.nuvio.app.core.sync

import co.touchlab.kermit.Logger
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.core.ui.appearance.AppearanceSettings
import com.nuvio.app.core.ui.appearance.AppearanceSettingsRepository
import com.nuvio.app.core.ui.appearance.AppearanceSettingsStorage
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.AddonStorage
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.collection.CollectionStorage
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.library.LibraryStorage
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsStorage
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.settings.ThemeSettingsStorage
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watched.WatchedStorage
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.WatchProgressStorage
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

private const val KEY_SYNC_PREFS = "navplay_account_sync_prefs"
private const val KEY_CLOUD_SYNC_METADATA = "navplay_cloud_sync_v1"

@Serializable
data class AccountSyncPreferences(
    val playbackProgress: Boolean = true,
    val watchlist: Boolean = true,
    val collections: Boolean = true,
    val settings: Boolean = true,
    val plugins: Boolean = true,
)

data class AccountSyncUiState(
    val isSyncing: Boolean = false,
    val statusText: String = "Ready to sync",
)

@Serializable
private data class CloudSyncBundle(
    val watchProgressPayload: String? = null,
    val watchedPayload: String? = null,
    val libraryPayload: String? = null,
    val collectionsPayload: String? = null,
    val appearanceSettings: AppearanceSettings? = null,
    val selectedTheme: String? = null,
    val amoledEnabled: Boolean? = null,
    val addonUrls: List<String>? = null,
    val addonEnabledStates: Map<String, Boolean>? = null,
)

/**
 * Syncs all 5 Google Account sync categories (Playback & Progress, Watchlist & Bookmarks,
 * Playlists & Collections, Settings & Preferences, Plugins & Add-ons) via Supabase Auth
 * user_metadata so signing into the same Google account on any device restores all data.
 */
object AccountSyncStore {
    private val log = Logger.withTag("AccountSyncStore")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _preferences = MutableStateFlow(loadPreferences())
    val preferences: StateFlow<AccountSyncPreferences> = _preferences.asStateFlow()

    private val _uiState = MutableStateFlow(AccountSyncUiState())
    val uiState: StateFlow<AccountSyncUiState> = _uiState.asStateFlow()

    private var lastAutoPulledUserId: String? = null
    private var scheduledPushJob: kotlinx.coroutines.Job? = null
    private var isApplyingRemotePull = false

    init {
        scope.launch {
            AuthRepository.state.collect { auth ->
                if (auth is AuthState.Authenticated && !auth.isAnonymous) {
                    if (lastAutoPulledUserId != auth.userId) {
                        lastAutoPulledUserId = auth.userId
                        val profileId = ProfileRepository.state.value.activeProfile?.profileIndex ?: 1
                        pullFromGoogleAccount(profileId = profileId, onlyIfLocalEmpty = true)
                    }
                } else if (auth is AuthState.Unauthenticated) {
                    lastAutoPulledUserId = null
                    _uiState.value = AccountSyncUiState()
                }
            }
        }
    }

    fun updatePreferences(transform: (AccountSyncPreferences) -> AccountSyncPreferences) {
        val next = transform(_preferences.value)
        _preferences.value = next
        runCatching {
            AuthStorage.saveString(KEY_SYNC_PREFS, json.encodeToString(next))
        }
    }

    fun schedulePush(profileId: Int = ProfileRepository.activeProfileId) {
        if (isApplyingRemotePull) return
        val auth = AuthRepository.state.value
        if (auth !is AuthState.Authenticated || auth.isAnonymous) return
        scheduledPushJob?.cancel()
        scheduledPushJob = scope.launch {
            kotlinx.coroutines.delay(2_500L)
            val currentAuth = AuthRepository.state.value
            if (currentAuth !is AuthState.Authenticated || currentAuth.isAnonymous) return@launch
            val ok = mutex.withLock {
                pushInternal(profileId = profileId)
            }
            if (ok) {
                _uiState.update { it.copy(statusText = "Synced just now") }
            }
        }
    }

    fun syncNow(profileId: Int) {
        scope.launch {
            val auth = AuthRepository.state.value
            if (auth !is AuthState.Authenticated || auth.isAnonymous) return@launch
            _uiState.update { it.copy(isSyncing = true, statusText = "Syncing...") }
            val ok = mutex.withLock {
                val pulled = pullInternal(profileId = profileId, onlyIfLocalEmpty = true)
                val pushed = pushInternal(profileId = profileId)
                pulled || pushed
            }
            SyncManager.pullAllForProfile(profileId)
            _uiState.value = AccountSyncUiState(
                isSyncing = false,
                statusText = if (ok) "Synced just now" else "Sync failed (check network)",
            )
        }
    }

    fun pullFromGoogleAccount(profileId: Int, onlyIfLocalEmpty: Boolean = false) {
        scope.launch {
            val auth = AuthRepository.state.value
            if (auth !is AuthState.Authenticated || auth.isAnonymous) return@launch
            _uiState.update { it.copy(isSyncing = true, statusText = "Syncing...") }
            val ok = mutex.withLock {
                pullInternal(profileId = profileId, onlyIfLocalEmpty = onlyIfLocalEmpty)
            }
            _uiState.value = AccountSyncUiState(
                isSyncing = false,
                statusText = if (ok) "Synced just now" else "Ready to sync",
            )
        }
    }

    private suspend fun pullInternal(profileId: Int, onlyIfLocalEmpty: Boolean): Boolean {
        isApplyingRemotePull = true
        return try {
            runCatching {
            val user = runCatching { SupabaseProvider.client.auth.retrieveUserForCurrentSession() }
                .getOrNull() ?: SupabaseProvider.client.auth.currentUserOrNull()
                ?: return@runCatching false
            val rawBundle = user.userMetadata?.get(KEY_CLOUD_SYNC_METADATA) ?: return@runCatching false
            val bundle = json.decodeFromJsonElement<CloudSyncBundle>(rawBundle)
            val prefs = _preferences.value

            if (prefs.playbackProgress) {
                bundle.watchProgressPayload?.takeIf { it.isNotBlank() }?.let { remote ->
                    val localEmpty = WatchProgressStorage.loadPayload(profileId).isNullOrBlank()
                    if (!onlyIfLocalEmpty || localEmpty) {
                        WatchProgressStorage.savePayload(profileId, remote)
                        WatchProgressRepository.onProfileChanged(profileId)
                    }
                }
                bundle.watchedPayload?.takeIf { it.isNotBlank() }?.let { remote ->
                    val localEmpty = WatchedStorage.loadPayload(profileId).isNullOrBlank()
                    if (!onlyIfLocalEmpty || localEmpty) {
                        WatchedStorage.savePayload(profileId, remote)
                        WatchedRepository.onProfileChanged(profileId)
                    }
                }
            }

            if (prefs.watchlist) {
                bundle.libraryPayload?.takeIf { it.isNotBlank() }?.let { remote ->
                    val localEmpty = LibraryStorage.loadPayload(profileId).isNullOrBlank()
                    if (!onlyIfLocalEmpty || localEmpty) {
                        LibraryStorage.savePayload(profileId, remote)
                        LibraryRepository.onProfileChanged(profileId)
                    }
                }
            }

            if (prefs.collections) {
                bundle.collectionsPayload?.takeIf { it.isNotBlank() }?.let { remote ->
                    val localEmpty = CollectionStorage.loadPayload().isNullOrBlank()
                    if (!onlyIfLocalEmpty || localEmpty) {
                        CollectionStorage.savePayload(remote)
                        CollectionRepository.onProfileChanged()
                    }
                }
            }

            if (prefs.settings) {
                val localAppearanceEmpty = AppearanceSettingsStorage.loadPayload(profileId).isNullOrBlank()
                if (!onlyIfLocalEmpty || localAppearanceEmpty) {
                    bundle.appearanceSettings?.let { remoteAppearance ->
                        AppearanceSettingsRepository.replace(remoteAppearance)
                    }
                    bundle.selectedTheme?.let { themeName ->
                        ThemeSettingsStorage.saveSelectedTheme(themeName)
                        ThemeSettingsRepository.onProfileChanged()
                    }
                    bundle.amoledEnabled?.let { amoled ->
                        ThemeSettingsRepository.setAmoled(amoled)
                    }
                    PlayerSettingsRepository.onProfileChanged()
                }
            }

            if (prefs.plugins) {
                bundle.addonUrls?.takeIf { it.isNotEmpty() }?.let { remoteUrls ->
                    val localEmpty = AddonStorage.loadInstalledAddonUrls(profileId).isEmpty()
                    if (!onlyIfLocalEmpty || localEmpty) {
                        AddonStorage.saveInstalledAddonUrls(profileId, remoteUrls)
                        bundle.addonEnabledStates?.let { states ->
                            AddonStorage.saveAddonEnabledStates(profileId, states)
                        }
                        AddonRepository.onProfileChanged(profileId)
                    }
                }
            }

            true
        }.onFailure { error ->
            log.w(error) { "Cloud pull failed" }
        }.getOrDefault(false)
        } finally {
            isApplyingRemotePull = false
        }
    }

    private suspend fun pushInternal(profileId: Int): Boolean =
        runCatching {
            val prefs = _preferences.value
            val bundle = CloudSyncBundle(
                watchProgressPayload = if (prefs.playbackProgress) WatchProgressStorage.loadPayload(profileId) else null,
                watchedPayload = if (prefs.playbackProgress) WatchedStorage.loadPayload(profileId) else null,
                libraryPayload = if (prefs.watchlist) LibraryStorage.loadPayload(profileId) else null,
                collectionsPayload = if (prefs.collections) CollectionStorage.loadPayload() else null,
                appearanceSettings = if (prefs.settings) AppearanceSettingsRepository.settings.value else null,
                selectedTheme = if (prefs.settings) ThemeSettingsStorage.loadSelectedTheme() else null,
                amoledEnabled = if (prefs.settings) ThemeSettingsStorage.loadAmoledEnabled() else null,
                addonUrls = if (prefs.plugins) AddonStorage.loadInstalledAddonUrls(profileId) else null,
                addonEnabledStates = if (prefs.plugins) AddonStorage.loadAddonEnabledStates(profileId) else null,
            )
            val bundleElement = json.encodeToJsonElement(bundle)
            SupabaseProvider.client.auth.updateUser {
                data = buildJsonObject {
                    put(KEY_CLOUD_SYNC_METADATA, bundleElement)
                }
            }
            true
        }.onFailure { error ->
            log.w(error) { "Cloud push failed" }
        }.getOrDefault(false)

    private fun loadPreferences(): AccountSyncPreferences {
        val raw = runCatching { AuthStorage.loadString(KEY_SYNC_PREFS) }.getOrNull()?.trim().orEmpty()
        if (raw.isEmpty()) return AccountSyncPreferences()
        return runCatching { json.decodeFromString<AccountSyncPreferences>(raw) }
            .getOrDefault(AccountSyncPreferences())
    }
}
