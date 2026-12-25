package com.nuvio.app.features.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import com.nuvio.app.core.ui.glass.GlassIconButton
import com.nuvio.app.core.ui.glass.LiquidGlassSearchBar
import com.nuvio.app.core.ui.glass.LiquidGlassSegmentedControl
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioActionLabel
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.core.ui.NuvioScreenHeader
import com.nuvio.app.core.ui.NuvioSectionLabel
import com.nuvio.app.core.ui.NuvioStatusModal
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassCard
import com.nuvio.app.core.ui.glass.GlassChip
import com.nuvio.app.core.ui.glass.LocalNavPlayHazeState
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.action_delete
import nuvio.composeapp.generated.resources.action_delete_confirm_message
import nuvio.composeapp.generated.resources.compose_settings_root_downloads_title
import nuvio.composeapp.generated.resources.downloads_delete_message
import nuvio.composeapp.generated.resources.downloads_delete_title
import nuvio.composeapp.generated.resources.downloads_filter_all
import nuvio.composeapp.generated.resources.downloads_filter_completed
import nuvio.composeapp.generated.resources.downloads_filter_downloading
import nuvio.composeapp.generated.resources.downloads_filtered_empty_message
import nuvio.composeapp.generated.resources.downloads_filtered_empty_title
import nuvio.composeapp.generated.resources.downloads_search_action
import nuvio.composeapp.generated.resources.downloads_search_placeholder
import nuvio.composeapp.generated.resources.downloads_settings_action
import nuvio.composeapp.generated.resources.downloads_empty_message
import nuvio.composeapp.generated.resources.downloads_empty_title
import nuvio.composeapp.generated.resources.downloads_episodes
import nuvio.composeapp.generated.resources.downloads_open_directory
import nuvio.composeapp.generated.resources.downloads_open_directory_failed
import nuvio.composeapp.generated.resources.downloads_pause_all
import nuvio.composeapp.generated.resources.downloads_resume_all
import nuvio.composeapp.generated.resources.downloads_section_active
import nuvio.composeapp.generated.resources.downloads_section_downloaded
import nuvio.composeapp.generated.resources.downloads_show_downloads
import nuvio.composeapp.generated.resources.downloads_titles
import nuvio.composeapp.generated.resources.downloads_watched_count
import nuvio.composeapp.generated.resources.episodes_season
import nuvio.composeapp.generated.resources.episodes_specials
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun DownloadsScreen(
    onBack: (() -> Unit)? = null,
    onOpenDownload: (DownloadItem) -> Unit,
    onOpenDetails: (DownloadItem) -> Unit,
    initialShowId: String? = null,
    onNavigateToShow: ((showId: String, title: String) -> Unit)? = null,
    onBackFromShow: (() -> Unit)? = null,
) {
    LaunchedEffect(Unit) {
        DownloadsRepository.ensureLoaded()
        WatchProgressRepository.ensureLoaded()
        WatchedRepository.ensureLoaded()
    }
    val uiState by DownloadsRepository.uiState.collectAsStateWithLifecycle()
    val watchProgressState by WatchProgressRepository.uiState.collectAsStateWithLifecycle()
    val watchedState by WatchedRepository.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.completedItems.size) {
        DownloadsRepository.markCompletedSeen()
    }

    var selectedShowId by rememberSaveable(initialShowId) { mutableStateOf(initialShowId) }
    var actionsItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var showDownloadSettings by rememberSaveable { mutableStateOf(false) }
    var showCustomLinkDialog by rememberSaveable { mutableStateOf(false) }
    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterIndex by rememberSaveable { mutableStateOf(0) } // 0=All, 1=Downloading, 2=Completed
    val downloadSettings by DownloadSettingsRepository.state.collectAsStateWithLifecycle()
    val speeds = rememberDownloadSpeeds(uiState.items)
    val watchStatusOf = remember(watchProgressState, watchedState) {
        { item: DownloadItem -> item.watchStatus(watchProgressState) }
    }
    val openDownloadsDirectoryFailedText = stringResource(Res.string.downloads_open_directory_failed)
    val hazeState = LocalNavPlayHazeState.current
    val selectedShowTitle = remember(selectedShowId, uiState.items) {
        selectedShowId?.let { showId ->
            uiState.items.firstOrNull { it.isEpisode && it.parentMetaId == showId }?.title
        }
    }
    val onOpenActions: (DownloadItem) -> Unit = { actionsItemId = it.id }

    PlatformBackHandler(enabled = selectedShowId != null && onBackFromShow == null) {
        selectedShowId = null
    }

    NuvioScreen {
        stickyHeader {
            NuvioScreenHeader(
                title = if (selectedShowId == null) {
                    stringResource(Res.string.compose_settings_root_downloads_title)
                } else {
                    selectedShowTitle ?: stringResource(Res.string.downloads_show_downloads)
                },
                onBack = if (selectedShowId != null) {
                    { onBackFromShow?.invoke() ?: run { selectedShowId = null } }
                } else {
                    onBack
                },
                actions = {
                    GlassIconButton(
                        onClick = { showCustomLinkDialog = true },
                        icon = Icons.Rounded.AddLink,
                        contentDescription = "Download from link",
                        size = 38.dp,
                        iconSize = 19.dp,
                        selected = showCustomLinkDialog,
                        hazeState = hazeState,
                    )
                    GlassIconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        icon = Icons.Rounded.Search,
                        contentDescription = stringResource(Res.string.downloads_search_action),
                        size = 38.dp,
                        iconSize = 19.dp,
                        selected = showSearchBar,
                        hazeState = hazeState,
                    )
                    GlassIconButton(
                        onClick = { showDownloadSettings = !showDownloadSettings },
                        icon = Icons.Rounded.Tune,
                        contentDescription = stringResource(Res.string.downloads_settings_action),
                        size = 38.dp,
                        iconSize = 19.dp,
                        selected = showDownloadSettings,
                        hazeState = hazeState,
                    )
                    GlassIconButton(
                        onClick = {
                            if (!DownloadsPlatformDownloader.openDownloadsDirectory()) {
                                NuvioToastController.show(openDownloadsDirectoryFailedText)
                            }
                        },
                        icon = Icons.Rounded.Folder,
                        contentDescription = stringResource(Res.string.downloads_open_directory),
                        size = 38.dp,
                        iconSize = 19.dp,
                        hazeState = hazeState,
                    )
                },
            )
        }

        if (showDownloadSettings) {
            item(key = "download_settings_panel") {
                DownloadSettingsPanel(
                    settings = downloadSettings,
                    hasActiveOrPaused = uiState.items.any { it.status == DownloadStatus.Downloading || it.status == DownloadStatus.Paused },
                    onUpdateSettings = DownloadSettingsRepository::update,
                    onRequestPermissions = { DownloadPermissionPlatform.requestPermissionsIfNeeded() },
                    onPauseAll = { DownloadsRepository.pauseActiveDownloads() },
                    onResumeAll = { DownloadsRepository.resumePausedDownloads() },
                )
            }
        }

        val showId = selectedShowId
        if (showId == null) {
            item(key = "downloads_search_and_filter") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedVisibility(visible = showSearchBar) {
                        LiquidGlassSearchBar(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = stringResource(Res.string.downloads_search_placeholder),
                            hazeState = hazeState,
                        )
                    }
                    LiquidGlassSegmentedControl(
                        options = listOf(
                            stringResource(Res.string.downloads_filter_all),
                            stringResource(Res.string.downloads_filter_downloading),
                            stringResource(Res.string.downloads_filter_completed),
                        ),
                        selectedIndex = selectedFilterIndex.coerceIn(0, 2),
                        onSelect = { selectedFilterIndex = it },
                        modifier = Modifier.fillMaxWidth(),
                        hazeState = hazeState,
                    )
                }
            }
            val normalizedQuery = searchQuery.trim()
            val filteredItems = uiState.items.filter { item ->
                val matchesFilter = when (selectedFilterIndex) {
                    1 -> item.status != DownloadStatus.Completed
                    2 -> item.status == DownloadStatus.Completed
                    else -> true
                }
                val matchesQuery = normalizedQuery.isBlank() ||
                    item.title.contains(normalizedQuery, ignoreCase = true) ||
                    (item.episodeTitle?.contains(normalizedQuery, ignoreCase = true) == true)
                matchesFilter && matchesQuery
            }
            downloadsRootContent(
                items = filteredItems,
                isFiltered = uiState.items.isNotEmpty() && (normalizedQuery.isNotBlank() || selectedFilterIndex != 0),
                speeds = speeds,
                watchStatusOf = watchStatusOf,
                onPlay = onOpenDownload,
                onOpenShow = { item ->
                    onNavigateToShow?.invoke(item.parentMetaId, item.title) ?: run { selectedShowId = item.parentMetaId }
                },
                onOpenActions = onOpenActions,
            )
        } else {
            downloadsShowContent(
                episodes = uiState.items
                    .filter { it.isEpisode && it.parentMetaId == showId }
                    .sortedForSeriesDownloads(),
                speeds = speeds,
                watchStatusOf = watchStatusOf,
                onPlay = onOpenDownload,
                onOpenActions = onOpenActions,
            )
        }
    }

    val actionsItem = actionsItemId?.let { id -> uiState.items.firstOrNull { it.id == id } }
    DownloadActionSheet(
        item = actionsItem,
        watchStatus = actionsItem?.let(watchStatusOf) ?: DownloadWatchStatus(),
        onDismiss = { actionsItemId = null },
        onPlay = { actionsItem?.let(onOpenDownload) },
        onToggleTransfer = { actionsItem?.toggleTransfer() },
        onOpenDetails = { actionsItem?.let(onOpenDetails) },
        onDelete = { deleteItemId = actionsItem?.id },
    )

    val deleteItem = deleteItemId?.let { id -> uiState.items.firstOrNull { it.id == id } }
    if (deleteItem != null) {
        DeleteDownloadDialog(
            item = deleteItem,
            onConfirm = {
                DownloadsRepository.cancelDownload(deleteItem.id)
                deleteItemId = null
            },
            onDismiss = { deleteItemId = null },
        )
    }

    if (showCustomLinkDialog) {
        CustomLinkDownloadDialog(
            onDismiss = { showCustomLinkDialog = false },
            onStartDownload = { url, customTitle ->
                DownloadPermissionPlatform.requestPermissionsIfNeeded()
                val result = DownloadsRepository.enqueueFromLink(url = url, customTitle = customTitle)
                NuvioToastController.show(result.toastMessage())
                if (result == DownloadEnqueueResult.Started || result == DownloadEnqueueResult.Replaced) {
                    showCustomLinkDialog = false
                }
            },
        )
    }
}

@Composable
private fun CustomLinkDownloadDialog(
    onDismiss: () -> Unit,
    onStartDownload: (url: String, title: String?) -> Unit,
) {
    var linkUrl by rememberSaveable { mutableStateOf("") }
    var linkTitle by rememberSaveable { mutableStateOf("") }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Download by Link",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Paste a direct HTTP/HTTPS video or file link to start an in-app download.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NuvioInputField(
                    value = linkUrl,
                    onValueChange = {
                        linkUrl = it
                        errorText = null
                    },
                    placeholder = "https://example.com/video.mp4",
                )
                NuvioInputField(
                    value = linkTitle,
                    onValueChange = { linkTitle = it },
                    placeholder = "Custom file title (optional)",
                )
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    GlassButton(onClick = onDismiss) {
                        Text(text = stringResource(Res.string.action_cancel))
                    }
                    GlassButton(
                        onClick = {
                            val trimmed = linkUrl.trim()
                            when {
                                trimmed.isBlank() -> errorText = "Enter a valid HTTP or HTTPS link"
                                !trimmed.startsWith("http://", ignoreCase = true) &&
                                    !trimmed.startsWith("https://", ignoreCase = true) -> {
                                    errorText = "Only HTTP/HTTPS direct links are supported"
                                }
                                else -> onStartDownload(trimmed, linkTitle.trim().takeIf { it.isNotBlank() })
                            }
                        },
                    ) {
                        Text(text = "Download")
                    }
                }
            }
        }
    }
}

private fun LazyListScope.downloadsRootContent(
    items: List<DownloadItem>,
    isFiltered: Boolean,
    speeds: Map<String, Long>,
    watchStatusOf: (DownloadItem) -> DownloadWatchStatus,
    onPlay: (DownloadItem) -> Unit,
    onOpenShow: (DownloadItem) -> Unit,
    onOpenActions: (DownloadItem) -> Unit,
) {
    if (items.isEmpty()) {
        item(key = "empty") {
            DownloadsEmptyState(
                title = stringResource(
                    if (isFiltered) Res.string.downloads_filtered_empty_title else Res.string.downloads_empty_title,
                ),
                message = stringResource(
                    if (isFiltered) Res.string.downloads_filtered_empty_message else Res.string.downloads_empty_message,
                ),
            )
        }
        return
    }

    val activeItems = items.filter { it.status != DownloadStatus.Completed }
    val entries = items.downloadedEntries()

    item(key = "summary") {
        val titleCount = items.distinctBy { it.parentMetaId }.size
        SummaryText(
            listOf(
                pluralStringResource(Res.plurals.downloads_titles, titleCount, titleCount),
                formatBytes(items.sumOf { it.sizeOnDiskBytes }),
            ),
        )
    }

    if (activeItems.isNotEmpty()) {
        item(key = "active_header") {
            val hasDownloading = activeItems.any { it.status == DownloadStatus.Downloading }
            val hasPaused = activeItems.any { it.status == DownloadStatus.Paused }
            SectionHeader(
                title = stringResource(Res.string.downloads_section_active),
                actionText = when {
                    activeItems.size < 2 -> null
                    hasDownloading -> stringResource(Res.string.downloads_pause_all)
                    hasPaused -> stringResource(Res.string.downloads_resume_all)
                    else -> null
                },
                onAction = {
                    if (hasDownloading) {
                        DownloadsRepository.pauseActiveDownloads()
                    } else {
                        DownloadsRepository.resumePausedDownloads()
                    }
                },
            )
        }
        items(items = activeItems, key = { it.id }) { item ->
            ActiveDownloadRow(
                item = item,
                speedBytesPerSecond = speeds[item.id],
                inShowPage = false,
                onToggle = item::toggleTransfer,
                onOpenActions = { onOpenActions(item) },
            )
        }
    }

    if (entries.isNotEmpty()) {
        item(key = "downloaded_header") {
            SectionHeader(title = stringResource(Res.string.downloads_section_downloaded))
        }
        items(items = entries, key = { it.key }) { entry ->
            when (entry) {
                is DownloadedEntry.Movie -> DownloadedMovieRow(
                    item = entry.item,
                    watchStatus = watchStatusOf(entry.item),
                    onPlay = { onPlay(entry.item) },
                    onOpenActions = { onOpenActions(entry.item) },
                )
                is DownloadedEntry.Show -> DownloadedShowRow(
                    cover = entry.episodes.first(),
                    episodeCount = entry.episodes.size,
                    sizeBytes = entry.episodes.sumOf { it.sizeOnDiskBytes },
                    downloadingCount = entry.downloadingCount,
                    onOpen = { onOpenShow(entry.episodes.first()) },
                )
            }
        }
    }
}

private fun LazyListScope.downloadsShowContent(
    episodes: List<DownloadItem>,
    speeds: Map<String, Long>,
    watchStatusOf: (DownloadItem) -> DownloadWatchStatus,
    onPlay: (DownloadItem) -> Unit,
    onOpenActions: (DownloadItem) -> Unit,
) {
    if (episodes.isEmpty()) {
        item(key = "empty") {
            DownloadsEmptyState(title = stringResource(Res.string.downloads_empty_title))
        }
        return
    }

    item(key = "summary") {
        val watchedCount = episodes.count { watchStatusOf(it).isWatched }
        SummaryText(
            listOfNotNull(
                pluralStringResource(Res.plurals.downloads_episodes, episodes.size, episodes.size),
                formatBytes(episodes.sumOf { it.sizeOnDiskBytes }),
                stringResource(Res.string.downloads_watched_count, watchedCount).takeIf { watchedCount > 0 },
            ),
        )
    }

    episodes
        .groupBy { it.seasonNumber ?: 0 }
        .toList()
        .sortedBy { (season, _) -> season }
        .forEach { (season, seasonEpisodes) ->
            item(key = "season_$season") {
                SectionHeader(
                    title = if (season == 0) {
                        stringResource(Res.string.episodes_specials)
                    } else {
                        stringResource(Res.string.episodes_season, season)
                    },
                    detail = listOf(
                        pluralStringResource(Res.plurals.downloads_episodes, seasonEpisodes.size, seasonEpisodes.size),
                        formatBytes(seasonEpisodes.sumOf { it.sizeOnDiskBytes }),
                    ).joinToString(DownloadTextSeparator),
                )
            }
            items(items = seasonEpisodes, key = { it.id }) { item ->
                if (item.status == DownloadStatus.Completed) {
                    DownloadedEpisodeRow(
                        item = item,
                        watchStatus = watchStatusOf(item),
                        onPlay = { onPlay(item) },
                        onOpenActions = { onOpenActions(item) },
                    )
                } else {
                    ActiveDownloadRow(
                        item = item,
                        speedBytesPerSecond = speeds[item.id],
                        inShowPage = true,
                        onToggle = item::toggleTransfer,
                        onOpenActions = { onOpenActions(item) },
                    )
                }
            }
        }
}

@Composable
private fun SummaryText(parts: List<String>) {
    Text(
        text = parts.joinToString(DownloadTextSeparator),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.nuvio.colors.textSecondary,
    )
}

@Composable
private fun SectionHeader(
    title: String,
    detail: String? = null,
    actionText: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = NuvioTokens.Space.s8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NuvioSectionLabel(text = title)
        when {
            actionText != null -> NuvioActionLabel(text = actionText, onClick = onAction)
            detail != null -> Text(
                text = detail,
                style = MaterialTheme.nuvioTypeScale.bodySm,
                color = MaterialTheme.nuvio.colors.textMuted,
            )
        }
    }
}

@Composable
private fun DownloadsEmptyState(
    title: String,
    message: String? = null,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NuvioTokens.Space.s24, vertical = NuvioTokens.Space.s64),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s8),
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = NuvioTokens.Space.s8)
                .size(NuvioTokens.Space.s64)
                .clip(tokens.shapes.avatar)
                .background(tokens.colors.surfaceCard),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(NuvioTokens.Icon.xl),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DeleteDownloadDialog(
    item: DownloadItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = listOfNotNull(item.title, item.episodeCode()).joinToString(" ")
    val sizeBytes = item.sizeOnDiskBytes
    NuvioStatusModal(
        title = stringResource(Res.string.downloads_delete_title, name),
        message = if (sizeBytes > 0L) {
            stringResource(Res.string.downloads_delete_message, formatBytes(sizeBytes))
        } else {
            stringResource(Res.string.action_delete_confirm_message)
        },
        isVisible = true,
        destructive = true,
        confirmText = stringResource(Res.string.action_delete),
        dismissText = stringResource(Res.string.action_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

private sealed interface DownloadedEntry {
    val key: String
    val addedAtEpochMs: Long

    data class Movie(val item: DownloadItem) : DownloadedEntry {
        override val key: String get() = item.id
        override val addedAtEpochMs: Long get() = item.createdAtEpochMs
    }

    data class Show(
        val episodes: List<DownloadItem>,
        val downloadingCount: Int,
    ) : DownloadedEntry {
        override val key: String get() = "show:${episodes.first().parentMetaId}"
        override val addedAtEpochMs: Long get() = episodes.maxOf { it.createdAtEpochMs }
    }
}

private fun List<DownloadItem>.downloadedEntries(): List<DownloadedEntry> {
    val completed = filter { it.status == DownloadStatus.Completed }
    val downloadingByShow = filter { it.isEpisode && it.status != DownloadStatus.Completed }
        .groupingBy { it.parentMetaId }
        .eachCount()
    val movies = completed
        .filterNot { it.isEpisode }
        .map { DownloadedEntry.Movie(it) }
    val shows = completed
        .filter { it.isEpisode }
        .groupBy { it.parentMetaId }
        .map { (showId, episodes) ->
            DownloadedEntry.Show(
                episodes = episodes.sortedForSeriesDownloads(),
                downloadingCount = downloadingByShow[showId] ?: 0,
            )
        }
    return (movies + shows).sortedByDescending { it.addedAtEpochMs }
}

private fun DownloadItem.toggleTransfer() {
    when (status) {
        DownloadStatus.Downloading -> DownloadsRepository.pauseDownload(id)
        DownloadStatus.Paused -> DownloadsRepository.resumeDownload(id)
        DownloadStatus.Failed -> DownloadsRepository.retryDownload(id)
        DownloadStatus.Completed -> Unit
    }
}

@Composable
private fun DownloadSettingsPanel(
    settings: DownloadSettings,
    hasActiveOrPaused: Boolean,
    onUpdateSettings: ((DownloadSettings) -> DownloadSettings) -> Unit,
    onRequestPermissions: () -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
) {
    val hasPermissions = DownloadPermissionPlatform.hasRequiredPermissions()
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Download Settings & Tools",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = "Save Location (${DownloadPermissionPlatform.currentSaveDirectoryLabel()})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DownloadSaveLocation.entries.forEach { loc ->
                    GlassChip(
                        label = loc.displayName,
                        selected = settings.saveLocation == loc,
                        onClick = { onUpdateSettings { it.copy(saveLocation = loc) } },
                    )
                }
            }

            Text(
                text = "Download Speed (Parallel Connections)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                    GlassChip(
                        label = label,
                        selected = settings.parallelConnections == count,
                        onClick = { onUpdateSettings { it.copy(parallelConnections = count) } },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Wi-Fi Only",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Only download when connected to Wi-Fi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LiquidGlassToggle(
                    checked = settings.wifiOnly,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(wifiOnly = checked) } },
                    contentDescriptionText = "Wi-Fi Only",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Ask Where to Save",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Show save folder selector on stream download sheet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LiquidGlassToggle(
                    checked = settings.askWhereToSave,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(askWhereToSave = checked) } },
                    contentDescriptionText = "Ask Where to Save",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Auto-Delete Watched",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Remove completed downloads after watching",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LiquidGlassToggle(
                    checked = settings.autoDeleteWatched,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(autoDeleteWatched = checked) } },
                    contentDescriptionText = "Auto-Delete Watched",
                )
            }

            Text(
                text = "Smart Offline Episodes (Auto-Queue Next)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0 to "Off", 1 to "Next 1", 2 to "Next 2", 3 to "Next 3").forEach { (count, label) ->
                    GlassChip(
                        label = label,
                        selected = settings.autoDownloadNextEpisodes == count,
                        onClick = { onUpdateSettings { it.copy(autoDownloadNextEpisodes = count) } },
                    )
                }
            }

            if (!hasPermissions) {
                GlassButton(
                    onClick = onRequestPermissions,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Grant Storage & Notification Permissions")
                }
            }

            if (!DownloadsLiveStatusPlatform.canPostPromotedNotifications()) {
                GlassButton(
                    onClick = { DownloadsLiveStatusPlatform.openPromotedNotificationSettings() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Enable Live Alerts / Dynamic Island")
                }
            }

            if (hasActiveOrPaused) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassButton(
                        onClick = onPauseAll,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Pause All", color = MaterialTheme.colorScheme.onSurface)
                    }
                    GlassButton(
                        onClick = onResumeAll,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Resume All", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            var storageSnapshot by remember {
                mutableStateOf(com.nuvio.app.features.settings.StorageDiagnosticsPlatform.inspect())
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Storage & Cache Breakdown",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Image Cache: ${formatDownloadStorageBytes(storageSnapshot.imageCacheBytes)}  •  " +
                        "Video Cache: ${formatDownloadStorageBytes(storageSnapshot.videoCacheBytes)}  •  " +
                        "Free: ${formatDownloadStorageBytes(storageSnapshot.freeDeviceBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassButton(
                        onClick = {
                            com.nuvio.app.features.settings.StorageDiagnosticsPlatform.clearImageCache()
                            storageSnapshot = com.nuvio.app.features.settings.StorageDiagnosticsPlatform.inspect()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Clear Image Cache", color = MaterialTheme.colorScheme.onSurface)
                    }
                    GlassButton(
                        onClick = {
                            com.nuvio.app.features.settings.StorageDiagnosticsPlatform.clearVideoCache()
                            storageSnapshot = com.nuvio.app.features.settings.StorageDiagnosticsPlatform.inspect()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Clear Video Cache", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

private fun formatDownloadStorageBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        val gb = (mb / 1024.0 * 10.0).toLong() / 10.0
        "$gb GB"
    } else {
        "${mb.toLong()} MB"
    }
}
