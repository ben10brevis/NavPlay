package com.nuvio.app

import android.content.Intent
import android.content.res.Configuration
import com.nuvio.app.features.audiosync.AudioSyncFallback
import com.nuvio.app.features.autosync.AutoSyncPreferencesAndroid
import android.os.Bundle
import androidx.activity.compose.setContent

import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.SystemBarStyle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.network.ServerConfigurationStorage
import com.nuvio.app.core.deeplink.handleAppUrl
import com.nuvio.app.core.storage.PlatformLocalAccountDataCleaner
import com.nuvio.app.core.sync.SyncClientIdentityStorage
import com.nuvio.app.features.addons.AddonHttpClientProvider
import com.nuvio.app.features.addons.AddonStorage
import com.nuvio.app.features.collection.CollectionMobileSettingsStorage
import com.nuvio.app.features.collection.CollectionStorage
import com.nuvio.app.features.debrid.DebridSettingsStorage
import com.nuvio.app.features.downloads.DownloadsLiveStatusPlatform
import com.nuvio.app.features.downloads.DownloadsPlatformDownloader
import com.nuvio.app.features.downloads.DownloadsStorage
import com.nuvio.app.features.library.LibraryDisplaySettingsStorage
import com.nuvio.app.features.membership.MemberAssetStorage
import com.nuvio.app.features.calendar.CalendarStorage
import com.nuvio.app.features.library.LibraryStorage
import com.nuvio.app.features.details.MetaScreenSettingsStorage
import com.nuvio.app.features.home.HomeCatalogSettingsStorage
import com.nuvio.app.features.mdblist.MdbListSettingsStorage
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationPlatform
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationsStorage
import com.nuvio.app.features.player.PlayerSettingsStorage
import com.nuvio.app.features.player.PlayerTrackPreferenceStorage
import com.nuvio.app.features.player.ExternalPlayerPlatform
import com.nuvio.app.features.player.SubtitleFileCache
import com.nuvio.app.features.player.PlayerPictureInPictureManager
import com.nuvio.app.features.player.PipRemoteActionReceiver
import com.nuvio.app.features.p2p.P2pSettingsStorage
import com.nuvio.app.features.p2p.P2pStreamingEngine
import com.nuvio.app.features.plugins.PluginStorage
import com.nuvio.app.features.profiles.AvatarStorage
import com.nuvio.app.features.profiles.ProfilePinCacheStorage
import com.nuvio.app.features.profiles.ProfileStorage
import com.nuvio.app.features.details.SeasonViewModeStorage
import com.nuvio.app.features.search.DiscoverSelectionStorage
import com.nuvio.app.features.search.SearchHistoryStorage
import com.nuvio.app.features.settings.SentrySettingsStorage
import com.nuvio.app.features.settings.AppIconPlatform
import com.nuvio.app.features.settings.ThemeSettingsStorage
import com.nuvio.app.features.trakt.TraktAuthStorage
import com.nuvio.app.features.trakt.TraktCommentsStorage
import com.nuvio.app.features.trakt.TraktLibraryStorage
import com.nuvio.app.features.trakt.TraktSettingsStorage
import com.nuvio.app.features.mdblist.PlatformMdbListAuthPersistence
import com.nuvio.app.features.mdblist.PlatformMdbListSyncStorage
import com.nuvio.app.features.servers.ServerStorage
import com.nuvio.app.features.simkl.SimklAuthStorage
import com.nuvio.app.features.simkl.SimklSyncStorage
import com.nuvio.app.features.tmdb.TmdbSettingsStorage
import com.nuvio.app.features.updater.AndroidAppUpdaterPlatform
import com.nuvio.app.core.ui.CardDepthStyleStorage
import com.nuvio.app.core.ui.PosterCardStyleStorage
import com.nuvio.app.core.poster.CustomPosterUrlStorage
import com.nuvio.app.features.usenet.UsenetPlatform
import com.nuvio.app.features.watched.WatchedStorage
import com.nuvio.app.features.streams.StreamLinkCacheStorage
import com.nuvio.app.features.streams.StreamBadgeSettingsStorage
import com.nuvio.app.features.streams.BingeGroupCacheStorage
import com.nuvio.app.features.watchprogress.ContinueWatchingEnrichmentStorage
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesStorage
import com.nuvio.app.features.watchprogress.ResumePromptStorage
import com.nuvio.app.features.watchprogress.WatchProgressStorage

open class MainActivity : AppCompatActivity() {
    private var pipRemoteActionReceiver: PipRemoteActionReceiver? = null
    private val downloadPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        com.nuvio.app.features.downloads.DownloadPermissionPlatform.onPermissionsResult(results)
    }
    private val voicePermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        com.nuvio.app.features.party.PartyVoicePlatform.onPermissionResult(granted)
    }
    private val cameraPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        com.nuvio.app.features.party.PartyVideoPlatform.onPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            installSplashScreen()
        } else {
            val appThemeId = resources.getIdentifier("Theme.Nuvio", "style", packageName)
            if (appThemeId != 0) setTheme(appThemeId)
        }
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.dark(
                scrim = 0xFF020404.toInt(),
            ),
        )
        ThemeSettingsStorage.initialize(applicationContext)
        com.nuvio.app.core.ui.appearance.AppearanceSettingsStorage.initialize(applicationContext)
        AppIconPlatform.initialize(applicationContext)
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(R.color.nuvio_background)
        applyMaxRefreshRate()
        pipRemoteActionReceiver = PipRemoteActionReceiver.register(this)
        SyncClientIdentityStorage.initialize(applicationContext)
        AddonHttpClientProvider.initialize(applicationContext)
        AddonStorage.initialize(applicationContext)
        AuthStorage.initialize(applicationContext)
        ServerConfigurationStorage.initialize(applicationContext)
        LibraryStorage.initialize(applicationContext)
        WatchedStorage.initialize(applicationContext)
        HomeCatalogSettingsStorage.initialize(applicationContext)
        PlayerSettingsStorage.initialize(applicationContext)
        PlayerTrackPreferenceStorage.initialize(applicationContext)
        P2pSettingsStorage.initialize(applicationContext)
        P2pStreamingEngine.initialize(applicationContext)
        UsenetPlatform.initialize(applicationContext)
        ExternalPlayerPlatform.initialize(applicationContext)
        SubtitleFileCache.initialize(applicationContext)
        ProfileStorage.initialize(applicationContext)
        AvatarStorage.initialize(applicationContext)
        ProfilePinCacheStorage.initialize(applicationContext)
        DebridSettingsStorage.initialize(applicationContext)
        TmdbSettingsStorage.initialize(applicationContext)
        TraktAuthStorage.initialize(applicationContext)
        TraktSettingsStorage.initialize(applicationContext)
        ServerStorage.initialize(applicationContext)
        SimklAuthStorage.initialize(applicationContext)
        LibraryDisplaySettingsStorage.initialize(applicationContext)
        ContinueWatchingPreferencesStorage.initialize(applicationContext)
        WatchProgressStorage.initialize(applicationContext)
        StreamBadgeSettingsStorage.initialize(applicationContext)
        val downloadLauncherRef = WeakReference(downloadPermissionLauncher)
        com.nuvio.app.features.downloads.DownloadPermissionPlatform.initialize(
            applicationContext,
            createDownloadLauncherCallback(downloadLauncherRef),
        )
        val voiceLauncherRef = WeakReference(voicePermissionLauncher)
        com.nuvio.app.features.party.PartyVoicePlatform.initialize(
            applicationContext,
            createPermissionLauncherCallback(voiceLauncherRef, android.Manifest.permission.RECORD_AUDIO),
        )
        val cameraLauncherRef = WeakReference(cameraPermissionLauncher)
        com.nuvio.app.features.party.PartyVideoPlatform.initialize(
            applicationContext,
            createPermissionLauncherCallback(cameraLauncherRef, android.Manifest.permission.CAMERA),
        )
        PlatformLocalAccountDataCleaner.initialize(applicationContext)
        EpisodeReleaseNotificationPlatform.initialize(applicationContext)
        EpisodeReleaseNotificationPlatform.bindActivity(this)
        if (savedInstanceState == null) {
            handleIncomingAppIntent(intent)
        }

        val appContext = applicationContext
        DownloadsStorage.initialize(appContext)
        com.nuvio.app.features.downloads.DownloadSettingsStorage.initialize(appContext)
        DownloadsPlatformDownloader.initialize(appContext)
        DownloadsLiveStatusPlatform.initialize(appContext)
        PluginStorage.initialize(appContext)
        MetaScreenSettingsStorage.initialize(appContext)
        ResumePromptStorage.initialize(appContext)
        CalendarStorage.initialize(appContext)
        CollectionStorage.initialize(appContext)
        CollectionMobileSettingsStorage.initialize(appContext)

        setContent {
            App()
        }

        lifecycleScope.launch(Dispatchers.IO) {
            AutoSyncPreferencesAndroid.initialize(appContext)
            AudioSyncFallback.initialize(appContext)
            com.nuvio.app.features.shuffle.EpisodeShuffleStorage.initialize(appContext)
            com.nuvio.app.features.downloads.ExternalDownloaderPlatform.initialize(appContext)
            MemberAssetStorage.initialize(appContext)
            DiscoverSelectionStorage.initialize(appContext)
            SearchHistoryStorage.initialize(appContext)
            SeasonViewModeStorage.initialize(appContext)
            PosterCardStyleStorage.initialize(appContext)
            CustomPosterUrlStorage.initialize(appContext)
            CardDepthStyleStorage.initialize(appContext)
            MdbListSettingsStorage.initialize(appContext)
            TraktCommentsStorage.initialize(appContext)
            TraktLibraryStorage.initialize(appContext)
            PlatformMdbListAuthPersistence.initialize(appContext)
            PlatformMdbListSyncStorage.initialize(appContext)
            SimklSyncStorage.initialize(appContext)
            ContinueWatchingEnrichmentStorage.initialize(appContext)
            EpisodeReleaseNotificationsStorage.initialize(appContext)
            StreamLinkCacheStorage.initialize(appContext)
            BingeGroupCacheStorage.initialize(appContext)
            com.nuvio.app.features.settings.StorageDiagnosticsPlatform.initialize(appContext)
            AndroidAppUpdaterPlatform.initialize(appContext)
            registerDynamicAppShortcuts(appContext)
        }
    }

    private fun registerDynamicAppShortcuts(context: android.content.Context) {
        runCatching {
            fun shortcutIntent(url: String): Intent = Intent(context, LinkActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = android.net.Uri.parse(url)
            }
            val shortcuts = listOf(
                androidx.core.content.pm.ShortcutInfoCompat.Builder(context, "navplay_search")
                    .setShortLabel("Search")
                    .setLongLabel("Search Movies & Series")
                    .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(context, android.R.drawable.ic_menu_search))
                    .setIntent(shortcutIntent("navplay://search"))
                    .build(),
                androidx.core.content.pm.ShortcutInfoCompat.Builder(context, "navplay_downloads")
                    .setShortLabel("Downloads")
                    .setLongLabel("Offline Downloads")
                    .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(context, android.R.drawable.stat_sys_download_done))
                    .setIntent(shortcutIntent("navplay://downloads"))
                    .build(),
                androidx.core.content.pm.ShortcutInfoCompat.Builder(context, "navplay_library")
                    .setShortLabel("Library")
                    .setLongLabel("Watchlist & Library")
                    .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(context, android.R.drawable.ic_menu_agenda))
                    .setIntent(shortcutIntent("navplay://library"))
                    .build(),
            )
            androidx.core.content.pm.ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingAppIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        PlayerPictureInPictureManager.onUserLeaveHint(this)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PlayerPictureInPictureManager.onPictureInPictureModeChanged(this, isInPictureInPictureMode)
    }

    override fun onDestroy() {
        com.nuvio.app.features.party.PartyVoicePlatform.clearPermissionRequester()
        com.nuvio.app.features.party.PartyVideoPlatform.clearPermissionRequester()
        EpisodeReleaseNotificationPlatform.unbindActivity(this)
        val receiver = pipRemoteActionReceiver
        if (receiver != null) {
            runCatching { unregisterReceiver(receiver) }
            pipRemoteActionReceiver = null
        }
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        if (EpisodeReleaseNotificationPlatform.handlePermissionRequestResult(requestCode, grantResults)) {
            return
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    private fun applyMaxRefreshRate() {
        runCatching {
            val currentDisplay = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val currentMode = currentDisplay.mode
            val maxRate = currentDisplay.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxOfOrNull { it.refreshRate }
                ?: currentMode.refreshRate

            if (maxRate > 0f) {
                window.attributes = window.attributes.apply {
                    preferredRefreshRate = maxRate
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                window.setFrameRatePowerSavingsBalanced(false)
                window.decorView.requestedFrameRate = maxRate
            }
        }
    }

    private fun handleIncomingAppIntent(intent: Intent?) {
        val appUrl = (intent?.dataString ?: intent?.getStringExtra(LinkActivity.EXTRA_LINK))?.trim().orEmpty()
        if (appUrl.isBlank()) return
        handleAppUrl(appUrl)
    }

    private companion object {
        fun createDownloadLauncherCallback(
            launcherRef: WeakReference<ActivityResultLauncher<Array<String>>>,
        ): (Array<String>) -> Unit = { perms ->
            launcherRef.get()?.launch(perms)
        }

        fun createPermissionLauncherCallback(
            launcherRef: WeakReference<ActivityResultLauncher<String>>,
            permission: String,
        ): () -> Unit = {
            launcherRef.get()?.launch(permission)
        }
    }
}
