package com.nuvio.app.features.live.sports

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.withVerticalBar
import com.nuvio.app.core.ui.glass.LiquidGlassSurface
import com.nuvio.app.core.ui.glass.liquidTouch
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.NavPlayOttDimens
import com.nuvio.app.core.ui.ott.OttEmptyState
import com.nuvio.app.core.ui.ott.OttFilterChip
import com.nuvio.app.core.ui.ott.OttSearchField
import com.nuvio.app.core.ui.ott.OttSectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SportsHubScreen(
    onChannelSelected: (SportsChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        SportsHubRepository.initialize()
    }

    val uiState by SportsHubRepository.uiState.collectAsStateWithLifecycle()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val baseContentPadding = PaddingValues(
        start = NavPlayOttDimens.ScreenHorizontal,
        end = NavPlayOttDimens.ScreenHorizontal,
        top = statusBarTop + 14.dp,
        bottom = 104.dp,
    ).withVerticalBar()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedLanguage by rememberSaveable { mutableStateOf<SportsLanguageFilter?>(null) }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }
    var announcementDismissed by rememberSaveable(uiState.announcement) { mutableStateOf(false) }

    val filteredChannels = remember(
        uiState.channels,
        searchQuery,
        selectedLanguage,
        favouritesOnly,
        uiState.favouriteChannelIds,
    ) {
        val query = searchQuery.trim().lowercase()
        uiState.channels.filter { channel ->
            val matchesQuery = query.isBlank() || channel.name.lowercase().contains(query)
            val matchesLanguage = selectedLanguage == null ||
                channel.language.equals(selectedLanguage?.displayName, ignoreCase = true)
            val matchesFav = !favouritesOnly || channel.id in uiState.favouriteChannelIds
            matchesQuery && matchesLanguage && matchesFav
        }
    }

    val continueChannel = remember(uiState.channels, uiState.lastPlayedChannelId) {
        val lastId = uiState.lastPlayedChannelId ?: return@remember null
        uiState.channels.firstOrNull { it.id == lastId }
    }

    val recentlyWatchedChannels = remember(uiState.channels, uiState.recentlyWatchedIds) {
        val byId = uiState.channels.associateBy { it.id }
        uiState.recentlyWatchedIds.mapNotNull { byId[it] }
    }

    val favouriteChannels = remember(uiState.channels, uiState.favouriteChannelIds) {
        uiState.channels.filter { it.id in uiState.favouriteChannelIds }
    }

    val sonyChannels = remember(filteredChannels) {
        filteredChannels.filter { it.networkGroup == SportsNetworkGroup.SONY_SPORTS }
    }

    val starChannels = remember(filteredChannels) {
        filteredChannels.filter { it.networkGroup == SportsNetworkGroup.STAR_SPORTS }
    }

    val featuredChannels = remember(filteredChannels, favouriteChannels) {
        if (favouriteChannels.isNotEmpty()) favouriteChannels
        else filteredChannels.take(8)
    }

    val liveNowChannels = remember(filteredChannels) {
        filteredChannels.take(10)
    }

    val languageGroups = remember(filteredChannels) {
        SportsLanguageFilter.entries.mapNotNull { lang ->
            val list = filteredChannels.filter {
                it.language.equals(lang.displayName, ignoreCase = true)
            }
            if (list.isEmpty()) null else lang to list
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NavPlayOttColors.Background),
    ) {
        // Subtle cosmic ambient backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(NavPlayOttColors.CosmicHeaderWash),
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { SportsHubRepository.refresh(isPullToRefresh = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = baseContentPadding,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Header
                item(key = "sports_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Live Sports Hub",
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.5).sp,
                                )
                                LivePulsePill()
                            }
                            val statusLine = buildString {
                                append("${uiState.channels.size} channels")
                                uiState.lastUpdatedText?.let { updated ->
                                    append(" • Updated $updated")
                                }
                                if (uiState.isShowingCachedData) {
                                    append(" (Cached)")
                                }
                            }
                            Text(
                                text = statusLine,
                                color = NavPlayOttColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, NavPlayOttColors.BorderSubtle, CircleShape)
                                .liquidTouch { SportsHubRepository.refresh(isPullToRefresh = true) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Sports Feed",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Announcement Banner
                val announcement = uiState.announcement
                if (!announcement.isNullOrBlank() && !announcementDismissed) {
                    item(key = "sports_announcement") {
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            tintAlpha = 0.14f,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = null,
                                    tint = NavPlayOttColors.BrandCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = announcement,
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss announcement",
                                    tint = NavPlayOttColors.TextMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { announcementDismissed = true },
                                )
                            }
                        }
                    }
                }

                // Network Error / Cached Banner
                uiState.errorMessage?.let { errorMsg ->
                    item(key = "sports_error_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(NavPlayOttColors.Warning.copy(alpha = 0.12f))
                                .border(0.75.dp, NavPlayOttColors.Warning.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = NavPlayOttColors.Warning,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (uiState.channels.isNotEmpty()) {
                                    "Showing cached catalogue • $errorMsg"
                                } else {
                                    errorMsg
                                },
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Search & Language Filter Chips
                item(key = "sports_search_and_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OttSearchField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search sports channels...",
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            item(key = "lang_all") {
                                OttFilterChip(
                                    label = "All",
                                    selected = selectedLanguage == null && !favouritesOnly,
                                    onClick = {
                                        selectedLanguage = null
                                        favouritesOnly = false
                                    },
                                )
                            }
                            item(key = "lang_fav") {
                                OttFilterChip(
                                    label = "Favourites (${uiState.favouriteChannelIds.size})",
                                    selected = favouritesOnly,
                                    onClick = { favouritesOnly = !favouritesOnly },
                                )
                            }
                            items(SportsLanguageFilter.entries, key = { it.name }) { lang ->
                                OttFilterChip(
                                    label = lang.displayName,
                                    selected = selectedLanguage == lang,
                                    onClick = {
                                        selectedLanguage = if (selectedLanguage == lang) null else lang
                                    },
                                )
                            }
                        }
                    }
                }

                // Loading Skeletons
                if (uiState.isLoading && uiState.channels.isEmpty()) {
                    item(key = "sports_loading_skeletons") {
                        SportsLoadingSkeletons()
                    }
                } else if (filteredChannels.isEmpty()) {
                    item(key = "sports_empty_state") {
                        OttEmptyState(
                            icon = Icons.Rounded.SportsSoccer,
                            title = "No Channels Found",
                            message = if (searchQuery.isNotBlank() || selectedLanguage != null || favouritesOnly) {
                                "Try clearing your search or language filter."
                            } else {
                                "Pull down to refresh the remote sports feed."
                            },
                            actionLabel = "Refresh",
                            onAction = { SportsHubRepository.refresh(isPullToRefresh = true) },
                        )
                    }
                } else {
                    // Continue Playing Last Channel
                    if (continueChannel != null && searchQuery.isBlank() && selectedLanguage == null && !favouritesOnly) {
                        item(key = "continue_playing") {
                            ContinuePlayingHeroCard(
                                channel = continueChannel,
                                isFavourite = continueChannel.id in uiState.favouriteChannelIds,
                                onPlay = { onChannelSelected(continueChannel) },
                                onToggleFavourite = { SportsHubRepository.toggleFavourite(continueChannel.id) },
                            )
                        }
                    }

                    // Recently Watched
                    if (recentlyWatchedChannels.isNotEmpty() && searchQuery.isBlank() && selectedLanguage == null && !favouritesOnly) {
                        item(key = "section_recent") {
                            SportsChannelHorizontalSection(
                                title = "Recently Watched",
                                channels = recentlyWatchedChannels,
                                favouriteIds = uiState.favouriteChannelIds,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 1. Live Now
                    item(key = "section_live_now") {
                        SportsChannelHorizontalSection(
                            title = "Live Now",
                            channels = liveNowChannels,
                            favouriteIds = uiState.favouriteChannelIds,
                            onChannelClick = onChannelSelected,
                            onToggleFavourite = SportsHubRepository::toggleFavourite,
                        )
                    }

                    // 2. Featured Sports Channels
                    if (featuredChannels.isNotEmpty()) {
                        item(key = "section_featured") {
                            SportsChannelHorizontalSection(
                                title = "Featured Sports Channels",
                                channels = featuredChannels,
                                favouriteIds = uiState.favouriteChannelIds,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 3. Sony Sports
                    if (sonyChannels.isNotEmpty()) {
                        item(key = "section_sony_sports") {
                            SportsChannelHorizontalSection(
                                title = "Sony Sports",
                                channels = sonyChannels,
                                favouriteIds = uiState.favouriteChannelIds,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 4. Star Sports
                    if (starChannels.isNotEmpty()) {
                        item(key = "section_star_sports") {
                            SportsChannelHorizontalSection(
                                title = "Star Sports",
                                channels = starChannels,
                                favouriteIds = uiState.favouriteChannelIds,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 5. Channels by Language
                    if (languageGroups.isNotEmpty() && selectedLanguage == null) {
                        item(key = "section_by_language_header") {
                            OttSectionHeader(title = "Channels by Language")
                        }
                        items(languageGroups, key = { "lang_group_${it.first.name}" }) { (lang, list) ->
                            SportsChannelHorizontalSection(
                                title = lang.displayName,
                                channels = list,
                                favouriteIds = uiState.favouriteChannelIds,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 6. All Channels
                    item(key = "section_all_header") {
                        OttSectionHeader(
                            title = "All Channels (${filteredChannels.size})",
                        )
                    }

                    items(filteredChannels, key = { "all_${it.id}" }) { channel ->
                        SportsChannelListRow(
                            channel = channel,
                            isFavourite = channel.id in uiState.favouriteChannelIds,
                            onClick = { onChannelSelected(channel) },
                            onToggleFavourite = { SportsHubRepository.toggleFavourite(channel.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinuePlayingHeroCard(
    channel: SportsChannel,
    isFavourite: Boolean,
    onPlay: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .liquidTouch(onClick = onPlay),
        cornerRadius = 20.dp,
        tintAlpha = 0.18f,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            NavPlayOttColors.BrandBlue.copy(alpha = 0.22f),
                            NavPlayOttColors.BrandViolet.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ChannelBadgeAvatar(channel = channel, size = 56)

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "CONTINUE PLAYING",
                            color = NavPlayOttColors.BrandCyan,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                        )
                        LivePulsePill()
                    }
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(channel.language, channel.qualityBadge?.name).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = NavPlayOttColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }

                Icon(
                    imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favourite",
                    tint = if (isFavourite) NavPlayOttColors.LiveRed else NavPlayOttColors.TextSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onToggleFavourite),
                )

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(NavPlayOttColors.BrandBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume channel",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SportsChannelHorizontalSection(
    title: String,
    channels: List<SportsChannel>,
    favouriteIds: Set<String>,
    onChannelClick: (SportsChannel) -> Unit,
    onToggleFavourite: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OttSectionHeader(title = title)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            items(channels, key = { "${title}_${it.id}" }) { channel ->
                SportsChannelGlassCard(
                    channel = channel,
                    isFavourite = channel.id in favouriteIds,
                    onClick = { onChannelClick(channel) },
                    onToggleFavourite = { onToggleFavourite(channel.id) },
                )
            }
        }
    }
}

@Composable
private fun SportsChannelGlassCard(
    channel: SportsChannel,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier
            .width(184.dp)
            .liquidTouch(onClick = onClick),
        cornerRadius = 18.dp,
        tintAlpha = 0.14f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                ChannelBadgeAvatar(channel = channel, size = 44)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    channel.qualityBadge?.let { quality ->
                        QualityBadgePill(quality)
                    }
                    Icon(
                        imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (isFavourite) NavPlayOttColors.LiveRed else NavPlayOttColors.TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onToggleFavourite),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LivePulsePill()
                    channel.language?.let { lang ->
                        Text(
                            text = lang,
                            color = NavPlayOttColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SportsChannelListRow(
    channel: SportsChannel,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .liquidTouch(onClick = onClick),
        cornerRadius = 16.dp,
        tintAlpha = 0.12f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChannelBadgeAvatar(channel = channel, size = 44)

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LivePulsePill()
                    channel.language?.let { lang ->
                        Text(
                            text = lang,
                            color = NavPlayOttColors.TextSecondary,
                            fontSize = 11.5.sp,
                        )
                    }
                    channel.qualityBadge?.let { quality ->
                        QualityBadgePill(quality)
                    }
                }
            }

            Icon(
                imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Toggle Favourite",
                tint = if (isFavourite) NavPlayOttColors.LiveRed else NavPlayOttColors.TextMuted,
                modifier = Modifier
                    .size(22.dp)
                    .clickable(onClick = onToggleFavourite),
            )

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(NavPlayOttColors.BrandBlue.copy(alpha = 0.22f))
                    .border(0.7.dp, NavPlayOttColors.BrandCyan.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Watch",
                    tint = NavPlayOttColors.BrandCyan,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun QualityBadgePill(quality: SportsQualityBadge) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(0.5.dp, NavPlayOttColors.BorderStrong, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = quality.name,
            color = NavPlayOttColors.BrandCyan,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SportsLoadingSkeletons() {
    val transition = rememberInfiniteTransition(label = "sportsSkeleton")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .alpha(pulseAlpha)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.10f)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(164.dp)
                        .height(112.dp)
                        .alpha(pulseAlpha)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                )
            }
        }
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .alpha(pulseAlpha)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            )
        }
    }
}
