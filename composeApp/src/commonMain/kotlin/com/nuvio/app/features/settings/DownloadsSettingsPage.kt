package com.nuvio.app.features.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.downloads.DownloadPermissionPlatform
import com.nuvio.app.features.downloads.DownloadSaveLocation
import com.nuvio.app.features.downloads.DownloadSettingsRepository
import com.nuvio.app.features.downloads.DownloadStatus
import com.nuvio.app.features.downloads.DownloadsLiveStatusPlatform
import com.nuvio.app.features.downloads.DownloadsPlatformDownloader
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.formatBytes
import com.nuvio.app.features.downloads.sizeOnDiskBytes

/**
 * Full iOS 27 internal Settings page for Downloads, backed directly by
 * [DownloadSettingsRepository], [DownloadsRepository], and platform download helpers.
 */
internal fun LazyListScope.downloadsSettingsContent(
    isTablet: Boolean,
    onOpenDownloads: (() -> Unit)? = null,
) {
    item(key = "downloads_settings_hero") {
        IosSettingsHeroHeader(
            title = "Downloads",
            subtitle = "Manage offline storage location, parallel connection speed, Wi-Fi rules, permissions, and active queue.",
            icon = Icons.Rounded.Download,
            iconColor = Color(0xFF30D158),
            isTablet = isTablet,
        )
    }

    item(key = "downloads_settings_stats") {
        val downloadsState by remember {
            DownloadsRepository.ensureLoaded()
            DownloadsRepository.uiState
        }.collectAsStateWithLifecycle()
        val totalBytes = downloadsState.items.sumOf { it.sizeOnDiskBytes }
        val completedCount = downloadsState.completedItems.size
        val activeCount = downloadsState.items.size - completedCount
        val ratio = if (downloadsState.items.isEmpty()) 0f else (completedCount.toFloat() / downloadsState.items.size.toFloat())

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IosSettingsStatTile(
                    label = "Completed",
                    value = completedCount.toString(),
                    accent = Color(0xFF30D158),
                    modifier = Modifier.weight(1f),
                )
                IosSettingsStatTile(
                    label = "Active",
                    value = activeCount.toString(),
                    accent = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f),
                )
                IosSettingsStatTile(
                    label = "On Disk",
                    value = formatBytes(totalBytes),
                    accent = Color(0xFFF97316),
                    modifier = Modifier.weight(1f),
                )
            }
            if (downloadsState.items.isNotEmpty()) {
                IosSettingsProgressBar(fraction = ratio, color = Color(0xFF30D158))
            }
        }
    }

    item(key = "downloads_settings_location_speed") {
        val settings by DownloadSettingsRepository.state.collectAsStateWithLifecycle()
        val horizontalPad = if (isTablet) 20.dp else 16.dp
        val dirLabel = remember(settings.saveLocation) {
            DownloadPermissionPlatform.currentSaveDirectoryLabel()
        }

        SettingsSection(
            title = "Storage & Speed",
            isTablet = isTablet,
            footer = "Active directory: $dirLabel",
        ) {
            SettingsGroup(isTablet = isTablet) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Save Location",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.nuvio.colors.textPrimary,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DownloadSaveLocation.entries.forEach { loc ->
                            IosSettingsOptionPill(
                                label = loc.displayName,
                                selected = settings.saveLocation == loc,
                                onClick = {
                                    DownloadSettingsRepository.update { it.copy(saveLocation = loc) }
                                },
                            )
                        }
                    }
                    Text(
                        text = settings.saveLocation.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.nuvio.colors.textMuted,
                    )
                }
                SettingsGroupDivider(isTablet = isTablet)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Parallel Connections",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.nuvio.colors.textPrimary,
                        )
                        IosSettingsValueText(text = "${settings.parallelConnections}x")
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            1 to "1x Standard",
                            2 to "2x Fast",
                            4 to "4x Turbo",
                            8 to "8x Ultra",
                            16 to "16x Max",
                            32 to "32x Extreme",
                            64 to "64x Hyper",
                        ).forEach { (count, label) ->
                            IosSettingsOptionPill(
                                label = label,
                                selected = settings.parallelConnections == count,
                                onClick = {
                                    DownloadSettingsRepository.update { it.copy(parallelConnections = count) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "downloads_settings_behavior") {
        val settings by DownloadSettingsRepository.state.collectAsStateWithLifecycle()
        SettingsSection(
            title = "Behavior",
            isTablet = isTablet,
            footer = "Higher parallel counts accelerate direct streams but may use more battery and bandwidth.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = "Wi-Fi Only",
                    description = "Pause automatic transfers on cellular data",
                    checked = settings.wifiOnly,
                    isTablet = isTablet,
                    icon = Icons.Rounded.Wifi,
                    iconColor = Color(0xFF0EA5E9),
                    onCheckedChange = { checked ->
                        DownloadSettingsRepository.update { it.copy(wifiOnly = checked) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Ask Where to Save",
                    description = "Show folder picker before starting a download",
                    checked = settings.askWhereToSave,
                    isTablet = isTablet,
                    icon = Icons.Rounded.QuestionAnswer,
                    iconColor = Color(0xFF8B5CF6),
                    onCheckedChange = { checked ->
                        DownloadSettingsRepository.update { it.copy(askWhereToSave = checked) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Auto-Delete Watched Downloads",
                    description = "Automatically remove completed episodes after watching",
                    checked = settings.autoDeleteWatched,
                    isTablet = isTablet,
                    icon = Icons.Rounded.AutoDelete,
                    iconColor = Color(0xFFEF4444),
                    onCheckedChange = { checked ->
                        DownloadSettingsRepository.update { it.copy(autoDeleteWatched = checked) }
                    },
                )
            }
        }
    }

    item(key = "downloads_settings_actions") {
        val downloadsState by remember {
            DownloadsRepository.ensureLoaded()
            DownloadsRepository.uiState
        }.collectAsStateWithLifecycle()
        val hasPermissions = remember { DownloadPermissionPlatform.hasRequiredPermissions() }
        val canPromoted = remember { DownloadsLiveStatusPlatform.canPostPromotedNotifications() }
        val hasActive = downloadsState.items.any { it.status == DownloadStatus.Downloading }
        val hasPaused = downloadsState.items.any { it.status == DownloadStatus.Paused }

        SettingsSection(
            title = "Queue & System",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                if (onOpenDownloads != null) {
                    SettingsNavigationRow(
                        title = "Manage Downloads",
                        description = "Open active transfers, series folders & offline media",
                        value = "${downloadsState.items.size}",
                        icon = Icons.Rounded.Download,
                        iconColor = Color(0xFF30D158),
                        isTablet = isTablet,
                        onClick = onOpenDownloads,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                }
                SettingsNavigationRow(
                    title = "Open Downloads Folder",
                    description = "Reveal downloaded files in system file manager",
                    icon = Icons.Rounded.Folder,
                    iconColor = Color(0xFF38BDF8),
                    isTablet = isTablet,
                    onClick = {
                        if (!DownloadsPlatformDownloader.openDownloadsDirectory()) {
                            NuvioToastController.show("Unable to open downloads folder")
                        }
                    },
                )
                if (hasActive) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = "Pause All Active Downloads",
                        description = null,
                        icon = Icons.Rounded.Pause,
                        iconColor = Color(0xFFF59E0B),
                        isTablet = isTablet,
                        onClick = {
                            DownloadsRepository.pauseActiveDownloads()
                            NuvioToastController.show("Downloads paused")
                        },
                    )
                }
                if (hasPaused) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = "Resume All Paused Downloads",
                        description = null,
                        icon = Icons.Rounded.PlayArrow,
                        iconColor = Color(0xFF10B981),
                        isTablet = isTablet,
                        onClick = {
                            DownloadsRepository.resumePausedDownloads()
                            NuvioToastController.show("Downloads resumed")
                        },
                    )
                }
                if (!hasPermissions) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = "Grant Storage & Notification Permissions",
                        description = "Required for background transfers and public folder access",
                        icon = Icons.Rounded.Security,
                        iconColor = Color(0xFFEF4444),
                        isTablet = isTablet,
                        onClick = { DownloadPermissionPlatform.requestPermissionsIfNeeded() },
                    )
                }
                if (!canPromoted) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = "Enable Live Alerts / Dynamic Island",
                        description = "Show live download progress in promoted notifications",
                        icon = Icons.Rounded.NotificationsActive,
                        iconColor = Color(0xFF6366F1),
                        isTablet = isTablet,
                        onClick = { DownloadsLiveStatusPlatform.openPromotedNotificationSettings() },
                    )
                }
            }
        }
    }
}
