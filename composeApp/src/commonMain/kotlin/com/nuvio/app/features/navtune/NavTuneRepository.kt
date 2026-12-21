package com.nuvio.app.features.navtune

import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class PersistedNavTuneUserState(
    val likedSongs: List<NavTuneSong> = emptyList(),
    val recentlyPlayed: List<NavTuneSong> = emptyList(),
    val playlists: List<NavTunePlaylist> = emptyList(),
    val likedAlbumIds: Set<String> = emptySet(),
    val searchHistory: List<String> = emptyList(),
    val settings: NavTuneSettings = NavTuneSettings(),
)

enum class NavTuneNavTab {
    HOME,
    SEARCH,
    LIBRARY,
    DOWNLOADS,
    SETTINGS,
}

object NavTuneModeController {
    private val _isNavTuneMode = MutableStateFlow(false)
    val isNavTuneMode: StateFlow<Boolean> = _isNavTuneMode.asStateFlow()

    private val _activeTab = MutableStateFlow(NavTuneNavTab.HOME)
    val activeTab: StateFlow<NavTuneNavTab> = _activeTab.asStateFlow()

    fun enterNavTune(tab: NavTuneNavTab = NavTuneNavTab.HOME) {
        if (NavTunePlatform.openBitChord()) return
        _isNavTuneMode.value = true
        _activeTab.value = tab
    }

    fun exitNavTune() {
        _isNavTuneMode.value = false
    }

    fun selectTab(tab: NavTuneNavTab) {
        _activeTab.value = tab
    }
}

object NavTuneRepository {
    private const val STORAGE_PREFIX = "navtune_user_state_"
    private const val GUEST_SCOPE_KEY = "guest"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var initialized = false
    private var activeScopeKey: String = GUEST_SCOPE_KEY

    private val _homeFeed = MutableStateFlow(NavTuneHomeFeed())
    val homeFeed: StateFlow<NavTuneHomeFeed> = _homeFeed.asStateFlow()

    private val _homeLoading = MutableStateFlow(false)
    val homeLoading: StateFlow<Boolean> = _homeLoading.asStateFlow()

    private val _homeError = MutableStateFlow<String?>(null)
    val homeError: StateFlow<String?> = _homeError.asStateFlow()

    private val _selectedChipParams = MutableStateFlow<String?>(null)
    val selectedChipParams: StateFlow<String?> = _selectedChipParams.asStateFlow()

    private val _likedSongs = MutableStateFlow<List<NavTuneSong>>(emptyList())
    val likedSongs: StateFlow<List<NavTuneSong>> = _likedSongs.asStateFlow()

    private val _recentlyPlayed = MutableStateFlow<List<NavTuneSong>>(emptyList())
    val recentlyPlayed: StateFlow<List<NavTuneSong>> = _recentlyPlayed.asStateFlow()

    private val _playlists = MutableStateFlow<List<NavTunePlaylist>>(emptyList())
    val playlists: StateFlow<List<NavTunePlaylist>> = _playlists.asStateFlow()

    private val _likedAlbumIds = MutableStateFlow<Set<String>>(emptySet())
    val likedAlbumIds: StateFlow<Set<String>> = _likedAlbumIds.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _localSongs = MutableStateFlow<List<NavTuneSong>>(emptyList())
    val localSongs: StateFlow<List<NavTuneSong>> = _localSongs.asStateFlow()

    private val _settings = MutableStateFlow(NavTuneSettings())
    val settings: StateFlow<NavTuneSettings> = _settings.asStateFlow()

    private val _miniPlayerDismissed = MutableStateFlow(false)
    val miniPlayerDismissed: StateFlow<Boolean> = _miniPlayerDismissed.asStateFlow()

    private val _fullPlayerOpen = MutableStateFlow(false)
    val fullPlayerOpen: StateFlow<Boolean> = _fullPlayerOpen.asStateFlow()

    private val _lyrics = MutableStateFlow<NavTuneLyrics?>(null)
    val lyrics: StateFlow<NavTuneLyrics?> = _lyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    private val _lyricsError = MutableStateFlow<String?>(null)
    val lyricsError: StateFlow<String?> = _lyricsError.asStateFlow()

    val playerState: StateFlow<NavTunePlayerState>
        get() = NavTunePlatform.playerState

    val ytMusicAccount: StateFlow<YtMusicAccountInfo>
        get() = NavTunePlatform.ytMusicAccount

    val downloads: StateFlow<List<NavTuneDownloadItem>>
        get() = NavTunePlatform.downloads

    private var lastLoadedLyricsSongId: String? = null

    fun initialize() {
        if (initialized) return
        initialized = true
        NavTunePlatform.initialize()

        // Observe unified NavPlay AuthState for seamless identity + guest-to-Google upgrade
        scope.launch {
            AuthRepository.state.collect { authState ->
                handleAuthStateChange(authState)
            }
        }

        // Track recently played + lyrics automatically ONLY when currentSong.id changes
        scope.launch {
            NavTunePlatform.playerState.collect { state ->
                val song = state.currentSong
                if (song != null) {
                    if (lastLoadedLyricsSongId != song.id) {
                        lastLoadedLyricsSongId = song.id
                        recordRecentlyPlayed(song)
                        loadLyricsForSong(song)
                    }
                } else {
                    lastLoadedLyricsSongId = null
                    _lyrics.value = null
                    _lyricsError.value = null
                }
            }
        }
    }

    private fun handleAuthStateChange(authState: AuthState) {
        val newScopeKey = when (authState) {
            is AuthState.Authenticated -> if (authState.isAnonymous) GUEST_SCOPE_KEY else "user_${authState.userId}"
            else -> GUEST_SCOPE_KEY
        }

        if (newScopeKey == activeScopeKey) {
            if (_likedSongs.value.isEmpty() && _playlists.value.isEmpty() && _recentlyPlayed.value.isEmpty()) {
                loadScopeState(newScopeKey)
            }
            return
        }

        val previousScopeKey = activeScopeKey
        if (previousScopeKey == GUEST_SCOPE_KEY && newScopeKey.startsWith("user_")) {
            // Guest-to-Google upgrade: migrate guest playlists, likes, history, settings safely without duplicates
            val guestState = readScopeState(GUEST_SCOPE_KEY)
            val targetState = readScopeState(newScopeKey)
            val merged = mergeUserStates(target = targetState, guest = guestState)
            writeScopeState(newScopeKey, merged)
            applyPersistedState(merged)
            activeScopeKey = newScopeKey
            return
        }

        activeScopeKey = newScopeKey
        loadScopeState(newScopeKey)
    }

    private fun mergeUserStates(
        target: PersistedNavTuneUserState,
        guest: PersistedNavTuneUserState,
    ): PersistedNavTuneUserState {
        val mergedLikes = (target.likedSongs + guest.likedSongs).distinctBy { it.id }
        val mergedRecent = (guest.recentlyPlayed + target.recentlyPlayed).distinctBy { it.id }.take(50)
        val mergedPlaylists = (target.playlists + guest.playlists).distinctBy { it.id }
        val mergedAlbumIds = target.likedAlbumIds + guest.likedAlbumIds
        val mergedHistory = (guest.searchHistory + target.searchHistory).distinct().take(25)
        val mergedSettings = if (target == PersistedNavTuneUserState()) guest.settings else target.settings
        return PersistedNavTuneUserState(
            likedSongs = mergedLikes,
            recentlyPlayed = mergedRecent,
            playlists = mergedPlaylists,
            likedAlbumIds = mergedAlbumIds,
            searchHistory = mergedHistory,
            settings = mergedSettings,
        )
    }

    private fun readScopeState(scopeKey: String): PersistedNavTuneUserState {
        val raw = NavTunePlatform.loadLocalStateJson("$STORAGE_PREFIX$scopeKey") ?: return PersistedNavTuneUserState()
        return runCatching { json.decodeFromString<PersistedNavTuneUserState>(raw) }
            .getOrDefault(PersistedNavTuneUserState())
    }

    private fun writeScopeState(scopeKey: String, state: PersistedNavTuneUserState) {
        runCatching {
            NavTunePlatform.saveLocalStateJson("$STORAGE_PREFIX$scopeKey", json.encodeToString(state))
        }
    }

    private fun loadScopeState(scopeKey: String) {
        applyPersistedState(readScopeState(scopeKey))
    }

    private fun applyPersistedState(state: PersistedNavTuneUserState) {
        _likedSongs.value = state.likedSongs
        _recentlyPlayed.value = state.recentlyPlayed
        _playlists.value = state.playlists
        _likedAlbumIds.value = state.likedAlbumIds
        _searchHistory.value = state.searchHistory
        _settings.value = state.settings
        NavTunePlatform.applySettings(state.settings)
    }

    private fun persistCurrentState() {
        writeScopeState(
            activeScopeKey,
            PersistedNavTuneUserState(
                likedSongs = _likedSongs.value,
                recentlyPlayed = _recentlyPlayed.value,
                playlists = _playlists.value,
                likedAlbumIds = _likedAlbumIds.value,
                searchHistory = _searchHistory.value,
                settings = _settings.value,
            ),
        )
    }

    fun loadHome(force: Boolean = false, chipParams: String? = _selectedChipParams.value) {
        if (_homeLoading.value && !force) return
        if (!force && chipParams == _selectedChipParams.value && _homeFeed.value.shelves.isNotEmpty()) return

        _selectedChipParams.value = chipParams
        _homeLoading.value = true
        _homeError.value = null
        scope.launch {
            NavTunePlatform.fetchHomeFeed(chipParams)
                .onSuccess { feed ->
                    _homeFeed.value = feed
                    _homeError.value = null
                }
                .onFailure { err ->
                    _homeError.value = err.message ?: "Unable to load NavTune music feed."
                }
            _homeLoading.value = false
        }
    }

    suspend fun search(query: String, filter: NavTuneSearchFilter): Result<NavTuneSearchResults> {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            _searchHistory.update { list -> (listOf(trimmed) + list.filterNot { it.equals(trimmed, ignoreCase = true) }).take(25) }
            persistCurrentState()
        }
        return NavTunePlatform.search(trimmed, filter)
    }

    fun removeSearchHistoryItem(query: String) {
        _searchHistory.update { list -> list.filterNot { it == query } }
        persistCurrentState()
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        persistCurrentState()
    }

    fun refreshLocalAudio() {
        scope.launch {
            _localSongs.value = NavTunePlatform.scanLocalAudio()
        }
    }

    fun playSong(song: NavTuneSong, queue: List<NavTuneSong> = listOf(song)) {
        _miniPlayerDismissed.value = false
        val idx = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        NavTunePlatform.playQueue(queue, idx)
    }

    fun playSongs(songs: List<NavTuneSong>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        _miniPlayerDismissed.value = false
        NavTunePlatform.playQueue(songs, startIndex.coerceIn(0, songs.lastIndex))
    }

    fun playRadioFromSong(song: NavTuneSong) {
        _miniPlayerDismissed.value = false
        NavTunePlatform.playQueue(listOf(song), 0)
        scope.launch {
            NavTunePlatform.fetchRadioQueue(song.id).onSuccess { radio ->
                val combined = (listOf(song) + radio.filterNot { it.id == song.id }).distinctBy { it.id }
                combined.drop(1).forEach { NavTunePlatform.addToQueue(it) }
            }
        }
    }

    fun enqueueNext(song: NavTuneSong) = NavTunePlatform.enqueueNext(song)
    fun addToQueue(song: NavTuneSong) = NavTunePlatform.addToQueue(song)
    fun removeFromQueue(index: Int) = NavTunePlatform.removeFromQueue(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = NavTunePlatform.moveQueueItem(fromIndex, toIndex)

    fun togglePlayPause() = NavTunePlatform.togglePlayPause()
    fun pause() = NavTunePlatform.pause()
    fun seekTo(positionMs: Long) = NavTunePlatform.seekTo(positionMs)
    fun skipNext() = NavTunePlatform.skipNext()
    fun skipPrevious() = NavTunePlatform.skipPrevious()
    fun toggleShuffle() = NavTunePlatform.toggleShuffle()
    fun cycleRepeatMode() = NavTunePlatform.cycleRepeatMode()
    fun clearQueue() {
        _fullPlayerOpen.value = false
        _miniPlayerDismissed.value = false
        NavTunePlatform.clearQueue()
    }

    fun setSleepTimerMinutes(minutes: Int?) = NavTunePlatform.setSleepTimerMinutes(minutes)

    fun openFullPlayer() {
        _miniPlayerDismissed.value = false
        _fullPlayerOpen.value = true
    }

    fun closeFullPlayer() {
        _fullPlayerOpen.value = false
    }

    fun dismissMiniPlayer() {
        // Dismisses mini-player UI without stopping background music
        _miniPlayerDismissed.value = true
    }

    fun toggleLikeSong(song: NavTuneSong) {
        _likedSongs.update { list ->
            if (list.any { it.id == song.id }) list.filterNot { it.id == song.id }
            else listOf(song) + list
        }
        persistCurrentState()
    }

    fun isSongLiked(songId: String): Boolean = _likedSongs.value.any { it.id == songId }

    fun toggleLikeAlbum(albumId: String) {
        _likedAlbumIds.update { ids ->
            if (albumId in ids) ids - albumId else ids + albumId
        }
        persistCurrentState()
    }

    private fun recordRecentlyPlayed(song: NavTuneSong) {
        _recentlyPlayed.update { list ->
            if (list.firstOrNull()?.id == song.id) list
            else (listOf(song) + list.filterNot { it.id == song.id }).take(50)
        }
        persistCurrentState()
    }

    fun createPlaylist(title: String, initialSongs: List<NavTuneSong> = emptyList()): NavTunePlaylist {
        val cleanTitle = title.trim().ifBlank { "My Playlist" }
        val playlist = NavTunePlaylist(
            id = "local_${kotlin.random.Random.nextLong().toString(16)}",
            title = cleanTitle,
            songs = initialSongs,
            isLocal = true,
        )
        _playlists.update { listOf(playlist) + it }
        persistCurrentState()
        return playlist
    }

    fun renamePlaylist(playlistId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank()) return
        _playlists.update { list ->
            list.map { if (it.id == playlistId) it.copy(title = clean) else it }
        }
        persistCurrentState()
    }

    fun deletePlaylist(playlistId: String) {
        _playlists.update { list -> list.filterNot { it.id == playlistId } }
        persistCurrentState()
    }

    fun addSongToPlaylist(playlistId: String, song: NavTuneSong) {
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id == playlistId && pl.songs.none { it.id == song.id }) {
                    pl.copy(
                        songs = pl.songs + song,
                        artworkUrl = pl.artworkUrl ?: song.artworkUrl,
                    )
                } else pl
            }
        }
        persistCurrentState()
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id == playlistId) pl.copy(songs = pl.songs.filterNot { it.id == songId }) else pl
            }
        }
        persistCurrentState()
    }

    fun moveSongInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id == playlistId && fromIndex in pl.songs.indices && toIndex in pl.songs.indices) {
                    val mutable = pl.songs.toMutableList()
                    val item = mutable.removeAt(fromIndex)
                    mutable.add(toIndex, item)
                    pl.copy(songs = mutable)
                } else pl
            }
        }
        persistCurrentState()
    }

    fun toggleLikePlaylist(playlistId: String) {
        _playlists.update { list ->
            list.map { if (it.id == playlistId) it.copy(isLiked = !it.isLiked) else it }
        }
        persistCurrentState()
    }

    fun loadLyricsForSong(song: NavTuneSong) {
        _lyricsLoading.value = true
        _lyricsError.value = null
        scope.launch {
            NavTunePlatform.fetchLyrics(song)
                .onSuccess { result ->
                    if (playerState.value.currentSong?.id == song.id) {
                        _lyrics.value = result
                        _lyricsError.value = null
                    }
                }
                .onFailure { err ->
                    if (playerState.value.currentSong?.id == song.id) {
                        _lyrics.value = null
                        _lyricsError.value = err.message ?: "Lyrics unavailable"
                    }
                }
            _lyricsLoading.value = false
        }
    }

    fun updateSettings(transform: (NavTuneSettings) -> NavTuneSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        NavTunePlatform.applySettings(updated)
        persistCurrentState()
    }

    fun downloadSong(song: NavTuneSong) {
        NavTunePlatform.startDownload(song, _settings.value.downloadQuality)
    }

    fun pauseDownload(songId: String) = NavTunePlatform.pauseDownload(songId)
    fun resumeDownload(songId: String) = NavTunePlatform.resumeDownload(songId)
    fun cancelDownload(songId: String) = NavTunePlatform.cancelDownload(songId)
    fun deleteDownload(songId: String) = NavTunePlatform.deleteDownload(songId)

    fun disconnectYtMusic() = NavTunePlatform.disconnectYtMusic()

    fun notifyMoviePlaybackStarted() = NavTunePlatform.notifyMoviePlaybackStarted()
}
