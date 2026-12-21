package com.nuvio.app.features.navtune

import androidx.compose.runtime.Composable
import com.nuvio.app.features.navtune.engine.NavTuneDownloadManager
import com.nuvio.app.features.navtune.engine.NavTuneInnertubeClient
import com.nuvio.app.features.navtune.engine.NavTuneLocalLibrary
import com.nuvio.app.features.navtune.engine.NavTuneLyricsEngine
import com.nuvio.app.features.navtune.engine.NavTuneMediaCoordinator
import com.nuvio.app.features.navtune.engine.NavTunePlaybackService
import com.nuvio.app.features.navtune.engine.YtMusicConnectDialog
import com.nuvio.app.features.navtune.engine.YtMusicSessionStore
import com.nuvio.app.features.player.PlayerSettingsStorage
import kotlinx.coroutines.flow.StateFlow

internal actual object NavTunePlatform {
    private const val STATE_PREFS = "navtune_user_state_prefs"

    private fun appContext(): android.content.Context =
        checkNotNull(PlayerSettingsStorage.applicationContext()) {
            "Application context not initialized"
        }

    actual val playerState: StateFlow<NavTunePlayerState>
        get() = NavTunePlaybackService.playerState

    actual val ytMusicAccount: StateFlow<YtMusicAccountInfo>
        get() = YtMusicSessionStore.account

    actual val downloads: StateFlow<List<NavTuneDownloadItem>>
        get() = NavTuneDownloadManager.downloads

    actual fun initialize() {
        val ctx = PlayerSettingsStorage.applicationContext() ?: return
        NavTuneInnertubeClient.init(ctx)
        YtMusicSessionStore.init(ctx)
        NavTuneDownloadManager.init(ctx)
        NavTunePlaybackService.registerCoordinator()
    }

    actual suspend fun fetchHomeFeed(chipParams: String?): Result<NavTuneHomeFeed> =
        NavTuneInnertubeClient.fetchHomeFeed(chipParams)

    actual suspend fun search(query: String, filter: NavTuneSearchFilter): Result<NavTuneSearchResults> =
        NavTuneInnertubeClient.search(query, filter)

    actual suspend fun fetchAlbumDetail(albumId: String): Result<NavTuneAlbumDetail> =
        NavTuneInnertubeClient.fetchAlbumDetail(albumId)

    actual suspend fun fetchArtistDetail(artistId: String): Result<NavTuneArtistDetail> =
        NavTuneInnertubeClient.fetchArtistDetail(artistId)

    actual suspend fun fetchPlaylistSongs(playlistId: String): Result<NavTunePlaylist> =
        NavTuneInnertubeClient.fetchPlaylistSongs(playlistId)

    actual suspend fun fetchRadioQueue(videoId: String): Result<List<NavTuneSong>> =
        NavTuneInnertubeClient.fetchRadioQueue(videoId)

    actual suspend fun fetchLyrics(song: NavTuneSong): Result<NavTuneLyrics?> =
        NavTuneLyricsEngine.fetchLyrics(song)

    actual suspend fun scanLocalAudio(): List<NavTuneSong> =
        NavTuneLocalLibrary.scanLocalAudio(appContext())

    actual fun playQueue(songs: List<NavTuneSong>, startIndex: Int) {
        NavTunePlaybackService.playQueue(appContext(), songs, startIndex)
    }

    actual fun enqueueNext(song: NavTuneSong) = NavTunePlaybackService.enqueueNext(song)
    actual fun addToQueue(song: NavTuneSong) = NavTunePlaybackService.addToQueue(song)
    actual fun removeFromQueue(index: Int) = NavTunePlaybackService.removeFromQueue(index)
    actual fun moveQueueItem(fromIndex: Int, toIndex: Int) = NavTunePlaybackService.moveQueueItem(fromIndex, toIndex)
    actual fun togglePlayPause() = NavTunePlaybackService.togglePlayPause()
    actual fun pause() = NavTunePlaybackService.pause()
    actual fun seekTo(positionMs: Long) = NavTunePlaybackService.seekTo(positionMs)
    actual fun skipNext() = NavTunePlaybackService.skipNext()
    actual fun skipPrevious() = NavTunePlaybackService.skipPrevious()
    actual fun toggleShuffle() = NavTunePlaybackService.toggleShuffle()
    actual fun cycleRepeatMode() = NavTunePlaybackService.cycleRepeatMode()
    actual fun clearQueue() = NavTunePlaybackService.clearQueue()
    actual fun setSleepTimerMinutes(minutes: Int?) = NavTunePlaybackService.setSleepTimerMinutes(minutes)
    actual fun applySettings(settings: NavTuneSettings) = NavTunePlaybackService.applySettings(settings)

    actual fun startDownload(song: NavTuneSong, quality: NavTuneAudioQuality) =
        NavTuneDownloadManager.startDownload(song, quality)

    actual fun pauseDownload(songId: String) = NavTuneDownloadManager.pauseDownload(songId)
    actual fun resumeDownload(songId: String) =
        NavTuneDownloadManager.resumeDownload(songId, NavTuneRepository.settings.value.downloadQuality)

    actual fun cancelDownload(songId: String) = NavTuneDownloadManager.cancelDownload(songId)
    actual fun deleteDownload(songId: String) = NavTuneDownloadManager.deleteDownload(songId)
    actual fun getOfflineFilePath(songId: String): String? = NavTuneDownloadManager.getOfflineFilePath(songId)
    actual fun getCacheSizeBytes(): Long = NavTuneDownloadManager.getTotalSizeBytes()
    actual fun clearCache() = NavTuneInnertubeClient.clearStreamCache()

    actual fun loadLocalStateJson(key: String): String? =
        PlayerSettingsStorage.applicationContext()
            ?.getSharedPreferences(STATE_PREFS, android.content.Context.MODE_PRIVATE)
            ?.getString(key, null)

    actual fun saveLocalStateJson(key: String, value: String) {
        PlayerSettingsStorage.applicationContext()
            ?.getSharedPreferences(STATE_PREFS, android.content.Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(key, value)
            ?.apply()
    }

    actual fun disconnectYtMusic() = YtMusicSessionStore.disconnect()

    actual fun notifyMoviePlaybackStarted() = NavTuneMediaCoordinator.onMoviePlaybackStarted()
    actual fun notifyMusicPlaybackStarted() = NavTuneMediaCoordinator.onMusicPlaybackStarted()
}

@Composable
internal actual fun YtMusicConnectSheet(
    onConnected: () -> Unit,
    onDismiss: () -> Unit,
) {
    YtMusicConnectDialog(
        onConnected = onConnected,
        onDismiss = onDismiss,
    )
}
