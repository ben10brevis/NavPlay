package com.nuvio.app.features.live
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtonStyle
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.NavPlayOttDimens
import com.nuvio.app.core.ui.ott.OttBadge
import com.nuvio.app.core.ui.ott.OttBrandWatermark
import com.nuvio.app.core.ui.ott.OttEmptyState
import com.nuvio.app.core.ui.ott.OttFilterChip
import com.nuvio.app.core.ui.ott.OttPrimaryButton
import com.nuvio.app.core.ui.ott.OttSearchField
import com.nuvio.app.core.ui.ott.OttSectionHeader
import com.nuvio.app.features.streams.StreamItem
import kotlinx.coroutines.launch

/**
 * JioHotstar-inspired Live TV, Sports Hub, and IPTV screen backed 100% by connected
 * Stremio live addons, JavaScript live plugins, and CloudStream live extensions.
 */
@Composable
fun LiveScreen(
    modifier: Modifier = Modifier,
    onPlayStream: (LiveChannelItem, StreamItem) -> Unit,
    onOpenSportsChannel: (com.nuvio.app.features.live.sports.SportsChannel) -> Unit = {},
) {
    com.nuvio.app.features.live.sports.SportsHubScreen(
        onChannelSelected = onOpenSportsChannel,
        modifier = modifier,
    )
}

@Suppress("UNUSED")
@Composable
private fun LegacyAddonLiveScreen(
    modifier: Modifier = Modifier,
    onPlayStream: (LiveChannelItem, StreamItem) -> Unit,
) {
    LaunchedEffect(Unit) {
        LiveRepository.initialize()
    }

    val uiState by LiveRepository.uiState.collectAsStateWithLifecycle()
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
        DialogSurface(
            onDismissRequest = { sourcePickerItem = null },
            title = item.title,
            message = "Select an addon source to play:",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item.sources.forEach { source ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NavPlayOttColors.Elevated)
                            .border(0.7.dp, NavPlayOttColors.BorderSubtle, RoundedCornerShape(12.dp))
                            .liquidTouch{
                                sourcePickerItem = null
                                launchItemPlayback(item, preferredSource = source)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source.addonName,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                            Text(
                                text = buildString {
                                    append(source.sourceKind.label)
                                    source.language?.let { append(" • $it") }
                                    source.country?.let { append(" • $it") }
                                },
                                fontSize = 12.sp,
                                color = NavPlayOttColors.TextMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = NavPlayOttColors.BrandCyan,
                        )
                    }
                }
            }
            DialogButtons {
                DialogButton(
                    text = "Close",
                    style = DialogButtonStyle.Secondary,
                    onClick = { sourcePickerItem = null },
                )
            }
        }
    }

    NuvioScreen(modifier = modifier.fillMaxSize()) {
        item(key = "live_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live & Sports",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = (-0.4).sp,
                    )
                    Text(
                        text = if (uiState.isLoading) {
                            "Syncing live channels & sports from addons..."
                        } else {
                            "${filteredItems.size} live items • ${uiState.activeAddonCount} active addon(s)"
                        },
                        fontSize = 12.5.sp,
                        color = NavPlayOttColors.TextSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    Color.White.copy(alpha = 0.08f),
                                ),
                            ),
                        )
                        .border(0.85.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .liquidTouch{ LiveRepository.refresh(forceRefresh = true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Live",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        item(key = "live_search") {
            OttSearchField(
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
                    OttFilterChip(
                        label = "All (${uiState.items.size})",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                }
                items(LiveCategory.entries, key = { it.name }) { category ->
                    val count = uiState.items.count { it.category == category }
                    OttFilterChip(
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
                        OttFilterChip(
                            label = addonName,
                            selected = selectedAddon == addonName,
                            onClick = {
                                selectedAddon = if (selectedAddon == addonName) null else addonName
                            },
                        )
                    }
                    items(uiState.availableLanguages, key = { "lang_$it" }) { lang ->
                        OttFilterChip(
                            label = lang.uppercase(),
                            selected = selectedLanguage == lang,
                            onClick = {
                                selectedLanguage = if (selectedLanguage == lang) null else lang
                            },
                        )
                    }
                    items(uiState.availableCountries, key = { "country_$it" }) { country ->
                        OttFilterChip(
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
                        .padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NuvioLoadingIndicator(color = NavPlayOttColors.BrandCyan, size = 38.dp)
                }
            }
        } else if (filteredItems.isEmpty()) {
            item(key = "live_empty") {
                OttEmptyState(
                    icon = Icons.Rounded.LiveTv,
                    title = if (uiState.items.isEmpty()) "No Live Content Found" else "No Matching Channels or Events",
                    message = if (uiState.items.isEmpty()) {
                        "Install and enable Stremio IPTV/sports addons, JS live plugins, or CloudStream live extensions to populate Live & Sports automatically."
                    } else {
                        "Try clearing your search query or category/language filters."
                    },
                    actionLabel = "Refresh",
                    onAction = { LiveRepository.refresh(forceRefresh = true) },
                )
            }
        } else {
            // Featured Live Hero Card (top real item!) matching Sports screen of the reference recording
            val featured = filteredItems.first()
            val featuredResolving = resolvingItemKey == featured.normalizedKey
            item(key = "live_featured_hero") {
                LiveFeaturedHeroCard(
                    item = featured,
                    isResolving = featuredResolving,
                    onClick = {
                        if (featured.sources.size > 1) {
                            sourcePickerItem = featured
                        } else {
                            launchItemPlayback(featured)
                        }
                    },
                )
            }

            if (filteredItems.size > 1) {
                item(key = "live_list_heading") {
                    OttSectionHeader(
                        title = selectedCategory?.label ?: "Live Now & Channels",
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(filteredItems.drop(1), key = { it.normalizedKey }) { item ->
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
}

@Composable
private fun LiveFeaturedHeroCard(
    item: LiveChannelItem,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(NavPlayOttDimens.HeroCornerRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(228.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF132245), Color(0xFF21143E), Color(0xFF0E1320)),
                ),
            )
            .border(BorderStroke(0.85.dp, Color.White.copy(alpha = 0.14f)), shape)
            .liquidTouch(enabled = !isResolving, onClick = onClick),
    ) {
        val art = item.primaryArtworkUrl
        if (art != null) {
            AsyncImage(
                model = art,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.20f),
                            0.45f to Color.Black.copy(alpha = 0.45f),
                            1.0f to Color(0xF008090D),
                        ),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OttBadge(
                text = if (item.isUpcoming) "UPCOMING" else "LIVE",
                isLive = !item.isUpcoming,
                isAccent = item.isUpcoming,
            )
            item.language?.let { OttBadge(text = it.uppercase()) }
        }
        OttBrandWatermark(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            alpha = 0.56f,
            iconSize = 13.dp,
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.title,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                item.category.label,
                item.country,
                item.sourceNamesSummary.takeIf { it.isNotBlank() },
            ).joinToString(" • ")
            Text(
                text = meta,
                fontSize = 12.sp,
                color = NavPlayOttColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            OttPrimaryButton(
                text = if (isResolving) "Connecting..." else if (item.isUpcoming) "Open Channel" else "Watch Live",
                icon = Icons.Rounded.PlayArrow,
                enabled = !isResolving,
                onClick = onClick,
                height = 42.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LiveChannelCard(
    item: LiveChannelItem,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NavPlayOttColors.Card)
            .border(0.65.dp, NavPlayOttColors.BorderSubtle, shape)
            .liquidTouch(enabled = !isResolving, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 88.dp, height = 56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(NavPlayOttColors.Elevated),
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
                    tint = NavPlayOttColors.BrandCyan,
                    modifier = Modifier.size(24.dp),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (item.isUpcoming) NavPlayOttColors.Warning else NavPlayOttColors.LiveRed),
                    )
                    Text(
                        text = if (item.isUpcoming) "SOON" else "LIVE",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.description.isNullOrBlank()) {
                Text(
                    text = item.description,
                    fontSize = 12.sp,
                    color = NavPlayOttColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val meta = listOfNotNull(
                item.category.label,
                item.language?.uppercase(),
                item.country,
                if (item.sources.size > 1) "${item.sources.size} sources" else null,
            ).joinToString(" • ")
            Text(
                text = meta,
                fontSize = 11.sp,
                color = NavPlayOttColors.BrandCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (isResolving) {
            NuvioLoadingIndicator(size = 20.dp, color = NavPlayOttColors.BrandCyan)
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(NavPlayOttColors.Elevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
