package com.nuvio.app.features.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioIconActionButton
import com.nuvio.app.core.ui.NuvioInfoBadge
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.glass.GlassChip
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.streams.StreamItem
import kotlinx.coroutines.launch

@Composable
fun LiveScreen(
    modifier: Modifier = Modifier,
    onPlayStream: (LiveChannelItem, StreamItem) -> Unit,
) {
    LaunchedEffect(Unit) {
        LiveRepository.initialize()
    }

    val uiState by LiveRepository.uiState.collectAsStateWithLifecycle()
    val tokens = MaterialTheme.nuvio
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<LiveCategory?>(null) }
    var selectedLanguage by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCountry by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAddon by rememberSaveable { mutableStateOf<String?>(null) }

    var resolvingItemKey by remember { mutableStateOf<String?>(null) }
    var sourcePickerItem by remember { mutableStateOf<LiveChannelItem?>(null) }

    val filteredItems = remember(
        uiState.items,
        searchQuery,
        selectedCategory,
        selectedLanguage,
        selectedCountry,
        selectedAddon,
    ) {
        val query = searchQuery.trim().lowercase()
        uiState.items.filter { item ->
            val matchesCategory = selectedCategory == null || item.category == selectedCategory
            val matchesLanguage = selectedLanguage == null ||
                item.language.equals(selectedLanguage, ignoreCase = true)
            val matchesCountry = selectedCountry == null ||
                item.country.equals(selectedCountry, ignoreCase = true)
            val matchesAddon = selectedAddon == null ||
                item.sources.any { it.addonName.equals(selectedAddon, ignoreCase = true) }
            val matchesQuery = query.isBlank() ||
                item.title.lowercase().contains(query) ||
                item.description?.lowercase()?.contains(query) == true ||
                item.genres.any { it.lowercase().contains(query) } ||
                item.sources.any { it.addonName.lowercase().contains(query) }

            matchesCategory && matchesLanguage && matchesCountry && matchesAddon && matchesQuery
        }
    }

    fun launchItemPlayback(item: LiveChannelItem, preferredSource: LiveSourceRef? = null) {
        if (resolvingItemKey != null) return
        resolvingItemKey = item.normalizedKey
        coroutineScope.launch {
            val streams = LiveRepository.resolveStreamsForItem(item, preferredSource)
            resolvingItemKey = null
            val playable = streams.firstOrNull { !it.url.isNullOrBlank() || !it.externalUrl.isNullOrBlank() }
            if (playable != null) {
                onPlayStream(item, playable)
            } else {
                NuvioToastController.show("No playable stream found for ${item.title}")
            }
        }
    }

    sourcePickerItem?.let { item ->
        AlertDialog(
            onDismissRequest = { sourcePickerItem = null },
            title = {
                Text(
                    text = item.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Select an addon source to play:",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                    )
                    item.sources.forEach { source ->
                        NuvioSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    sourcePickerItem = null
                                    launchItemPlayback(item, preferredSource = source)
                                },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = source.addonName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.colors.textPrimary,
                                    )
                                    Text(
                                        text = buildString {
                                            append(source.sourceKind.label)
                                            source.language?.let { append(" • $it") }
                                            source.country?.let { append(" • $it") }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.colors.textMuted,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = tokens.colors.accent,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sourcePickerItem = null }) {
                    Text("Close")
                }
            },
        )
    }

    NuvioScreen(modifier = modifier.fillMaxSize()) {
        item(key = "live_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.colors.textPrimary,
                    )
                    Text(
                        text = if (uiState.isLoading) {
                            "Aggregating live channels & sports from installed addons..."
                        } else {
                            "${filteredItems.size} live items • ${uiState.activeAddonCount} active addon(s)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                    )
                }
                NuvioIconActionButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh Live",
                    onClick = { LiveRepository.refresh(forceRefresh = true) },
                )
            }
        }

        item(key = "live_search") {
            NuvioInputField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search channels, matches, sports, or addons...",
            )
        }

        item(key = "live_categories") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                item(key = "cat_all") {
                    GlassChip(
                        label = "All (${uiState.items.size})",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                }
                items(LiveCategory.entries, key = { it.name }) { category ->
                    val count = uiState.items.count { it.category == category }
                    GlassChip(
                        label = "${category.label} ($count)",
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                    )
                }
            }
        }

        if (uiState.availableLanguages.isNotEmpty() || uiState.availableCountries.isNotEmpty() || uiState.availableAddons.size > 1) {
            item(key = "live_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(uiState.availableAddons, key = { "addon_$it" }) { addonName ->
                        GlassChip(
                            label = addonName,
                            selected = selectedAddon == addonName,
                            onClick = {
                                selectedAddon = if (selectedAddon == addonName) null else addonName
                            },
                        )
                    }
                    items(uiState.availableLanguages, key = { "lang_$it" }) { lang ->
                        GlassChip(
                            label = lang.uppercase(),
                            selected = selectedLanguage == lang,
                            onClick = {
                                selectedLanguage = if (selectedLanguage == lang) null else lang
                            },
                        )
                    }
                    items(uiState.availableCountries, key = { "country_$it" }) { country ->
                        GlassChip(
                            label = country,
                            selected = selectedCountry == country,
                            onClick = {
                                selectedCountry = if (selectedCountry == country) null else country
                            },
                        )
                    }
                }
            }
        }

        if (uiState.isLoading && uiState.items.isEmpty()) {
            item(key = "live_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = tokens.colors.accent)
                }
            }
        } else if (filteredItems.isEmpty()) {
            item(key = "live_empty") {
                NuvioSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = tokens.colors.textMuted,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = if (uiState.items.isEmpty()) {
                                "No Live Content Found"
                            } else {
                                "No Matching Channels or Events"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (uiState.items.isEmpty()) {
                                "Install and enable Stremio IPTV/sports addons, JS live plugins, or CloudStream live extensions to aggregate channels and live events automatically."
                            } else {
                                "Try clearing your search query or category/language filters."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textMuted,
                        )
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.normalizedKey }) { item ->
                val isResolving = resolvingItemKey == item.normalizedKey
                LiveChannelCard(
                    item = item,
                    isResolving = isResolving,
                    onClick = {
                        if (item.sources.size > 1) {
                            sourcePickerItem = item
                        } else {
                            launchItemPlayback(item)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun LiveChannelCard(
    item: LiveChannelItem,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    NuvioSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isResolving, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.colors.surfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                val art = item.primaryArtworkUrl
                if (art != null) {
                    AsyncImage(
                        model = art,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = if (item.category == LiveCategory.LIVE_SPORTS || item.category == LiveCategory.SPORTS_CHANNELS) {
                            Icons.Rounded.SportsSoccer
                        } else {
                            Icons.Rounded.LiveTv
                        },
                        contentDescription = null,
                        tint = tokens.colors.accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (item.isUpcoming) Color(0xFFF59E0B) else Color(0xFFEF4444)),
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                if (!item.description.isNullOrBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NuvioInfoBadge(text = item.category.label)
                    item.language?.let { NuvioInfoBadge(text = it.uppercase()) }
                    item.country?.let { NuvioInfoBadge(text = it) }
                    if (item.sources.size > 1) {
                        NuvioInfoBadge(text = "${item.sources.size} sources")
                    }
                }

                Text(
                    text = item.sourceNamesSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isResolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = tokens.colors.accent,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = tokens.colors.textSecondary,
                )
            }
        }
    }
}
