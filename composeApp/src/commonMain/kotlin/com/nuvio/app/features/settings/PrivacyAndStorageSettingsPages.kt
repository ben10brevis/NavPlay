package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.diagnostics.DiagnosticsLogStore
import kotlinx.coroutines.launch
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassButtonStyle
import com.nuvio.app.core.ui.glass.LiquidGlassDialog
import com.nuvio.app.core.ui.glass.NativeStyleSettingsRow
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.downloads.DownloadPermissionPlatform
import com.nuvio.app.features.downloads.DownloadsPlatformDownloader
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.downloads.formatBytes
import com.nuvio.app.features.downloads.sizeOnDiskBytes
import com.nuvio.app.features.search.SearchHistoryRepository

internal fun LazyListScope.privacySettingsContent(
    isTablet: Boolean,
) {
    item(key = "privacy_ios_hero") {
        IosSettingsHeroHeader(
            title = "Privacy & Security",
            subtitle = "Manage diagnostics, local search history, profile isolation, and PIN lock preferences.",
            icon = Icons.Rounded.Lock,
            iconColor = Color(0xFF6366F1),
            isTablet = isTablet,
        )
    }

    item(key = "privacy_diagnostics_group") {
        val searchHistoryState by remember {
            SearchHistoryRepository.ensureLoaded()
            SearchHistoryRepository.uiState
        }.collectAsStateWithLifecycle()
        val horizontalPad = if (isTablet) 20.dp else 16.dp
        var showClearSearchConfirm by remember { mutableStateOf(false) }

        SettingsSection(
            title = "Privacy & Data",
            isTablet = isTablet,
            footer = "Anonymous crash diagnostics never include personal media URLs or credentials.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                if (SentrySettingsRepository.isSupported) {
                    val sentryEnabled by remember {
                        SentrySettingsRepository.ensureLoaded()
                        SentrySettingsRepository.enabled
                    }.collectAsStateWithLifecycle()
                    SettingsSwitchRow(
                        title = "Crash Reports & Diagnostics",
                        description = "Help improve NavPlay by sending anonymous crash diagnostics",
                        checked = sentryEnabled,
                        isTablet = isTablet,
                        icon = Icons.Rounded.Security,
                        iconColor = Color(0xFF10B981),
                        horizontalPadding = horizontalPad,
                        onCheckedChange = { SentrySettingsRepository.setEnabled(it) },
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                }

                NativeStyleSettingsRow(
                    title = "Clear Search History",
                    subtitle = if (searchHistoryState.isEmpty()) {
                        "No recent searches saved"
                    } else {
                        "${searchHistoryState.size} recent search item(s) saved locally"
                    },
                    icon = Icons.Rounded.History,
                    iconColor = Color(0xFF6366F1),
                    showChevron = true,
                    enabled = searchHistoryState.isNotEmpty(),
                    horizontalPadding = horizontalPad,
                    onClick = { showClearSearchConfirm = true },
                )
            }
        }

        if (showClearSearchConfirm) {
            val tokens = MaterialTheme.nuvio
            LiquidGlassDialog(
                onDismissRequest = { showClearSearchConfirm = false },
                title = "Clear Search History?",
                subtitle = "This removes all recent search terms saved on this profile.",
                actions = {
                    GlassButton(
                        onClick = { showClearSearchConfirm = false },
                        variant = GlassButtonStyle.SUBTLE,
                    ) {
                        Text("Cancel", color = tokens.colors.textPrimary)
                    }
                    GlassButton(
                        onClick = {
                            searchHistoryState.toList().forEach { SearchHistoryRepository.removeSearch(it) }
                            showClearSearchConfirm = false
                            NuvioToastController.show("Search history cleared")
                        },
                        variant = GlassButtonStyle.ACCENT_GRADIENT,
                    ) {
                        Text("Clear", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                },
            ) {
                Text(
                    text = "Your watch history and library items will not be affected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                )
            }
        }
    }

    item(key = "privacy_bug_report_group") {
        val diagState by remember {
            DiagnosticsLogStore.ensureLoaded()
            DiagnosticsLogStore.uiState
        }.collectAsStateWithLifecycle()
        val coroutineScope = rememberCoroutineScope()
        val clipboardManager = LocalClipboardManager.current
        val horizontalPad = if (isTablet) 20.dp else 16.dp
        val tokens = MaterialTheme.nuvio
        var userNote by remember { mutableStateOf("") }
        var showLogPreview by remember { mutableStateOf(false) }

        SettingsSection(
            title = "Automated Bug & Crash Gatherer",
            isTablet = isTablet,
            footer = "Automatically captures crash stack traces, active route, and error logs so you can send them directly from the app.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                NativeStyleSettingsRow(
                    title = if (diagState.lastCrash != null) "Crash Log Captured" else "Automatic Crash & Log Gatherer",
                    subtitle = diagState.lastCrash?.let { crash ->
                        "Route: ${crash.route} · ${crash.exceptionTitle}"
                    } ?: "Active · ${diagState.recentEvents.size} diagnostic event(s) recorded",
                    icon = Icons.Rounded.BugReport,
                    iconColor = if (diagState.lastCrash != null) Color(0xFFEF4444) else Color(0xFF38BDF8),
                    showChevron = true,
                    horizontalPadding = horizontalPad,
                    onClick = { showLogPreview = !showLogPreview },
                )
                SettingsGroupDivider(isTablet = isTablet)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = userNote,
                        onValueChange = { userNote = it },
                        label = { Text("Describe what happened (optional)") },
                        placeholder = { Text("e.g. App closed when tapping Cricket channel or poster") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (showLogPreview) {
                        val previewText = remember(diagState, userNote) {
                            DiagnosticsLogStore.buildBugReport(userNote)
                        }
                        Text(
                            text = previewText.take(1800),
                            color = tokens.colors.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                    diagState.lastSendStatus?.let { status ->
                        Text(
                            text = status,
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassButton(
                            onClick = {
                                if (!diagState.isSending) {
                                    coroutineScope.launch {
                                        val result = DiagnosticsLogStore.sendBugReport(userNote)
                                        clipboardManager.setText(AnnotatedString(result.fullReport))
                                        NuvioToastController.show(
                                            if (result.sentToBackend) {
                                                "Bug report sent & copied to clipboard"
                                            } else {
                                                "Bug log copied to clipboard"
                                            },
                                        )
                                    }
                                }
                            },
                            variant = GlassButtonStyle.ACCENT_GRADIENT,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (diagState.isSending) "Sending..." else "Send Bug Report",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        GlassButton(
                            onClick = {
                                val report = DiagnosticsLogStore.buildBugReport(userNote)
                                clipboardManager.setText(AnnotatedString(report))
                                NuvioToastController.show("Full crash log copied")
                            },
                            variant = GlassButtonStyle.SUBTLE,
                        ) {
                            Text("Copy", color = tokens.colors.textPrimary)
                        }
                        if (diagState.lastCrash != null || diagState.recentEvents.isNotEmpty()) {
                            GlassButton(
                                onClick = {
                                    DiagnosticsLogStore.clearLogs()
                                    NuvioToastController.show("Diagnostics cleared")
                                },
                                variant = GlassButtonStyle.SUBTLE,
                            ) {
                                Text("Clear", color = tokens.colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    item(key = "privacy_info_group") {
        SettingsSection(
            title = "Security",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                NativeStyleSettingsRow(
                    title = "Local Storage Isolation",
                    subtitle = "Profiles, search history, and preferences are scoped per active profile",
                    icon = Icons.Rounded.Security,
                    iconColor = Color(0xFF10B981),
                    showChevron = false,
                    onClick = {},
                )
                SettingsGroupDivider(isTablet = isTablet)
                NativeStyleSettingsRow(
                    title = "Profile PIN Protection",
                    subtitle = "Configure PIN lock from Switch Profile or Profile Settings",
                    icon = Icons.Rounded.Lock,
                    iconColor = Color(0xFF3B82F6),
                    showChevron = false,
                    onClick = {},
                )
            }
        }
    }
}

internal fun LazyListScope.storageSettingsContent(
    isTablet: Boolean,
    onOpenDownloads: (() -> Unit)? = null,
) {
    item(key = "storage_ios_hero") {
        IosSettingsHeroHeader(
            title = "Storage",
            subtitle = "Inspect offline media usage, open your active save directory, and clear local search cache.",
            icon = Icons.Rounded.Storage,
            iconColor = Color(0xFFF97316),
            isTablet = isTablet,
        )
    }

    item(key = "storage_stats_row") {
        val downloadsState by remember {
            DownloadsRepository.ensureLoaded()
            DownloadsRepository.uiState
        }.collectAsStateWithLifecycle()
        val totalBytes = downloadsState.items.sumOf { it.sizeOnDiskBytes }
        val completedCount = downloadsState.completedItems.size
        val activeCount = downloadsState.items.size - completedCount
        val ratio = if (downloadsState.items.isEmpty()) 0f else completedCount.toFloat() / downloadsState.items.size.toFloat()

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IosSettingsStatTile(
                    label = "Total Used",
                    value = formatBytes(totalBytes),
                    accent = Color(0xFFF97316),
                    modifier = Modifier.weight(1f),
                )
                IosSettingsStatTile(
                    label = "Completed",
                    value = completedCount.toString(),
                    accent = Color(0xFF30D158),
                    modifier = Modifier.weight(1f),
                )
                IosSettingsStatTile(
                    label = "In Progress",
                    value = activeCount.toString(),
                    accent = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f),
                )
            }
            if (downloadsState.items.isNotEmpty()) {
                IosSettingsProgressBar(fraction = ratio, color = Color(0xFFF97316))
            }
        }
    }

    item(key = "storage_overview_group") {
        val downloadsState by remember {
            DownloadsRepository.ensureLoaded()
            DownloadsRepository.uiState
        }.collectAsStateWithLifecycle()
        val totalBytes = downloadsState.items.sumOf { it.sizeOnDiskBytes }
        val completedCount = downloadsState.completedItems.size
        val activeCount = downloadsState.items.size - completedCount
        val horizontalPad = if (isTablet) 20.dp else 16.dp

        SettingsSection(
            title = "Offline Storage",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                NativeStyleSettingsRow(
                    title = "Downloaded Media",
                    subtitle = "$completedCount completed • $activeCount active/paused",
                    trailingValue = formatBytes(totalBytes),
                    icon = Icons.Rounded.Storage,
                    iconColor = Color(0xFFF97316),
                    showChevron = onOpenDownloads != null,
                    horizontalPadding = horizontalPad,
                    onClick = { onOpenDownloads?.invoke() },
                )
                SettingsGroupDivider(isTablet = isTablet)
                NativeStyleSettingsRow(
                    title = "Save Directory",
                    subtitle = DownloadPermissionPlatform.currentSaveDirectoryLabel(),
                    icon = Icons.Rounded.Folder,
                    iconColor = Color(0xFF38BDF8),
                    showChevron = true,
                    horizontalPadding = horizontalPad,
                    onClick = {
                        if (!DownloadsPlatformDownloader.openDownloadsDirectory()) {
                            NuvioToastController.show("Unable to open downloads folder")
                        }
                    },
                )
            }
        }
    }

    item(key = "storage_cleanup_group") {
        val searchHistoryState by remember {
            SearchHistoryRepository.ensureLoaded()
            SearchHistoryRepository.uiState
        }.collectAsStateWithLifecycle()
        val horizontalPad = if (isTablet) 20.dp else 16.dp
        var diagnostics by remember { mutableStateOf(StorageDiagnosticsPlatform.inspect()) }

        SettingsSection(
            title = "Diagnostics & Cache",
            isTablet = isTablet,
            footer = "Clearing image or video cache frees space immediately without removing downloads or watch history.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                NativeStyleSettingsRow(
                    title = "Available Device Storage",
                    subtitle = "Free space on internal app storage",
                    trailingValue = formatBytes(diagnostics.freeDeviceBytes),
                    icon = Icons.Rounded.Storage,
                    iconColor = Color(0xFF10B981),
                    showChevron = false,
                    horizontalPadding = horizontalPad,
                    onClick = { diagnostics = StorageDiagnosticsPlatform.inspect() },
                )
                SettingsGroupDivider(isTablet = isTablet)
                NativeStyleSettingsRow(
                    title = "Clear Image Cache",
                    subtitle = "Poster & artwork disk cache",
                    trailingValue = formatBytes(diagnostics.imageCacheBytes),
                    icon = Icons.Rounded.DeleteSweep,
                    iconColor = Color(0xFF38BDF8),
                    horizontalPadding = horizontalPad,
                    onClick = {
                        StorageDiagnosticsPlatform.clearImageCache()
                        diagnostics = StorageDiagnosticsPlatform.inspect()
                        NuvioToastController.show("Image cache cleared")
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                NativeStyleSettingsRow(
                    title = "Clear Video & Update Cache",
                    subtitle = "Temporary playback & APK update cache",
                    trailingValue = formatBytes(diagnostics.videoCacheBytes),
                    icon = Icons.Rounded.DeleteSweep,
                    iconColor = Color(0xFFF97316),
                    horizontalPadding = horizontalPad,
                    onClick = {
                        StorageDiagnosticsPlatform.clearVideoCache()
                        diagnostics = StorageDiagnosticsPlatform.inspect()
                        NuvioToastController.show("Video & update cache cleared")
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                NativeStyleSettingsRow(
                    title = "Clear Search Cache",
                    subtitle = "Removes ${searchHistoryState.size} saved search entries",
                    icon = Icons.Rounded.DeleteSweep,
                    iconColor = Color(0xFFEF4444),
                    enabled = searchHistoryState.isNotEmpty(),
                    horizontalPadding = horizontalPad,
                    onClick = {
                        searchHistoryState.toList().forEach { SearchHistoryRepository.removeSearch(it) }
                        NuvioToastController.show("Search history cleared")
                    },
                )
            }
        }
    }
}
