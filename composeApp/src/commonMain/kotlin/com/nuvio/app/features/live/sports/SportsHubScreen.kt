package com.nuvio.app.features.live.sports

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.nuvio.app.core.ui.glass.LiquidGlassChip
import com.nuvio.app.core.ui.glass.LiquidGlassSurface
import com.nuvio.app.core.ui.glass.LocalNavPlayHazeState
import com.nuvio.app.core.ui.glass.liquidTouch
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.NavPlayOttDimens
import com.nuvio.app.core.ui.ott.OttEmptyState
import com.nuvio.app.core.ui.ott.OttPrimaryButton
import com.nuvio.app.core.ui.ott.OttSearchField
import com.nuvio.app.core.ui.ott.OttSectionHeader
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
        bottom = 104.dp,
    ).withVerticalBar()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var selectedLanguage by rememberSaveable { mutableStateOf<SportsLanguageFilter?>(null) }
    var selectedNetwork by rememberSaveable { mutableStateOf<SportsNetworkGroup?>(null) }
    var selectedMatchFormat by rememberSaveable { mutableStateOf<CricketMatchFormat?>(null) }
    var selectedMatchForNetwork by remember { mutableStateOf<LiveCricketMatch?>(null) }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }
    var announcementDismissed by rememberSaveable(uiState.announcement) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val filteredChannels = remember(
        uiState.channels,
        searchQuery,
        selectedLanguage,
        selectedNetwork,
        favouritesOnly,
        uiState.favouriteChannelIds,
    ) {
        val query = searchQuery.trim().lowercase()
        uiState.channels
            .filter { channel ->
                val matchesQuery = query.isBlank() || channel.name.lowercase().contains(query)
                val matchesLanguage = selectedLanguage == null ||
                    channel.language.equals(selectedLanguage?.displayName, ignoreCase = true)
                val matchesNetwork = selectedNetwork == null || channel.networkGroup == selectedNetwork
                val matchesFav = !favouritesOnly || channel.id in uiState.favouriteChannelIds
                matchesQuery && matchesLanguage && matchesNetwork && matchesFav
            }
            .prioritizeTelugu()
    }

    val heroChannels = remember(uiState.channels, uiState.lastPlayedChannelId, uiState.favouriteChannelIds) {
        if (uiState.channels.isEmpty()) {
            emptyList()
        } else {
            val byId = uiState.channels.associateBy { it.id }
            val prioritized = buildList {
                uiState.lastPlayedChannelId?.let { byId[it]?.let(::add) }
                uiState.channels.filter { it.isTelugu() && it.id in uiState.favouriteChannelIds }.forEach(::add)
                uiState.channels.filter { it.isTelugu() && it.qualityBadge == SportsQualityBadge.HD }.forEach(::add)
                uiState.channels.filter { it.isTelugu() }.forEach(::add)
                uiState.channels.filter { it.id in uiState.favouriteChannelIds }.forEach(::add)
                uiState.channels.filter { it.qualityBadge == SportsQualityBadge.HD }.forEach(::add)
                uiState.channels.forEach(::add)
            }.distinctBy { it.id }
            prioritized.take(6)
        }
    }

    val recentlyWatchedChannels = remember(uiState.channels, uiState.recentlyWatchedIds) {
        val byId = uiState.channels.associateBy { it.id }
        uiState.recentlyWatchedIds.mapNotNull { byId[it] }
    }

    val sonyChannels = remember(filteredChannels) {
        filteredChannels.filter { it.networkGroup == SportsNetworkGroup.SONY_SPORTS }
    }

    val starChannels = remember(filteredChannels) {
        filteredChannels.filter { it.networkGroup == SportsNetworkGroup.STAR_SPORTS }
    }

    val languageGroups = remember(filteredChannels) {
        SportsLanguageFilter.entries.mapNotNull { lang ->
            val list = filteredChannels.filter {
                it.language.equals(lang.displayName, ignoreCase = true)
            }
            if (list.isEmpty()) null else lang to list
        }
    }

    val hazeState = LocalNavPlayHazeState.current
    val horizontalPad = NavPlayOttDimens.ScreenHorizontal

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NavPlayOttColors.Background),
    ) {
        val gridColumns = if (maxWidth >= 720.dp) 3 else 2

        // Subtle cosmic ambient backdrop for Liquid Glass refraction
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
                .background(NavPlayOttColors.CosmicHeaderWash),
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { SportsHubRepository.refresh(isPullToRefresh = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = baseContentPadding,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // 1. Home-style Full-Bleed Hero Spotlight Carousel
                if (heroChannels.isNotEmpty() && searchQuery.isBlank() && selectedLanguage == null && selectedNetwork == null && !favouritesOnly) {
                    item(key = "live_hero_carousel") {
                        LiveHeroSpotlightSection(
                            channels = heroChannels,
                            favouriteIds = uiState.favouriteChannelIds,
                            statusBarTop = statusBarTop,
                            channelCount = uiState.channels.size,
                            lastUpdatedText = uiState.lastUpdatedText,
                            isCached = uiState.isShowingCachedData,
                            onWatchNow = onChannelSelected,
                            onToggleFavourite = SportsHubRepository::toggleFavourite,
                            onToggleSearch = { searchVisible = !searchVisible },
                            onRefresh = { SportsHubRepository.refresh(isPullToRefresh = true) },
                        )
                    }
                } else {
                    // Compact Top Header when filtered or loading
                    item(key = "live_compact_header") {
                        LiveTopBar(
                            channelCount = uiState.channels.size,
                            lastUpdatedText = uiState.lastUpdatedText,
                            isCached = uiState.isShowingCachedData,
                            modifier = Modifier.padding(
                                start = horizontalPad,
                                end = horizontalPad,
                                top = statusBarTop + 12.dp,
                            ),
                            onToggleSearch = { searchVisible = !searchVisible },
                            onRefresh = { SportsHubRepository.refresh(isPullToRefresh = true) },
                        )
                    }
                }

                // Expandable Search Field
                item(key = "live_search_bar") {
                    AnimatedVisibility(
                        visible = searchVisible || searchQuery.isNotBlank(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        OttSearchField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search Sony Sports, Star Sports, language...",
                            modifier = Modifier.padding(horizontal = horizontalPad),
                        )
                    }
                }

                // 2. Liquid Glass Filter Chips (All, Favourites, Networks, Languages)
                item(key = "live_filter_chips") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 2.dp),
                    ) {
                        item(key = "chip_all") {
                            LiquidGlassChip(
                                label = "All (${uiState.channels.size})",
                                selected = selectedLanguage == null && selectedNetwork == null && !favouritesOnly,
                                onClick = {
                                    selectedLanguage = null
                                    selectedNetwork = null
                                    favouritesOnly = false
                                },
                            )
                        }
                        item(key = "chip_fav") {
                            LiquidGlassChip(
                                label = "Favourites (${uiState.favouriteChannelIds.size})",
                                selected = favouritesOnly,
                                onClick = { favouritesOnly = !favouritesOnly },
                            )
                        }
                        item(key = "chip_sony") {
                            LiquidGlassChip(
                                label = "Sony Sports",
                                selected = selectedNetwork == SportsNetworkGroup.SONY_SPORTS,
                                onClick = {
                                    selectedNetwork = if (selectedNetwork == SportsNetworkGroup.SONY_SPORTS) null
                                    else SportsNetworkGroup.SONY_SPORTS
                                },
                            )
                        }
                        item(key = "chip_star") {
                            LiquidGlassChip(
                                label = "Star Sports",
                                selected = selectedNetwork == SportsNetworkGroup.STAR_SPORTS,
                                onClick = {
                                    selectedNetwork = if (selectedNetwork == SportsNetworkGroup.STAR_SPORTS) null
                                    else SportsNetworkGroup.STAR_SPORTS
                                },
                            )
                        }
                        items(SportsLanguageFilter.entries, key = { it.name }) { lang ->
                            LiquidGlassChip(
                                label = lang.displayName,
                                selected = selectedLanguage == lang,
                                onClick = {
                                    selectedLanguage = if (selectedLanguage == lang) null else lang
                                },
                            )
                        }
                    }
                }

                // Announcement Banner
                val announcement = uiState.announcement
                if (!announcement.isNullOrBlank() && !announcementDismissed) {
                    item(key = "sports_announcement") {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPad),
                            shape = RoundedCornerShape(16.dp),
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
                                        .liquidTouch { announcementDismissed = true },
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
                                .padding(horizontal = horizontalPad)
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

                // Loading Skeletons or Empty State
                if (uiState.isLoading && uiState.channels.isEmpty()) {
                    item(key = "sports_loading_skeletons") {
                        SportsLoadingSkeletons(modifier = Modifier.padding(horizontal = horizontalPad))
                    }
                } else if (filteredChannels.isEmpty()) {
                    item(key = "sports_empty_state") {
                        Box(modifier = Modifier.padding(horizontal = horizontalPad)) {
                            OttEmptyState(
                                icon = Icons.Rounded.SportsSoccer,
                                title = "No Channels Found",
                                message = if (searchQuery.isNotBlank() || selectedLanguage != null || selectedNetwork != null || favouritesOnly) {
                                    "Try clearing your search or filters."
                                } else {
                                    "Pull down to refresh the live sports feed."
                                },
                                actionLabel = "Refresh",
                                onAction = { SportsHubRepository.refresh(isPullToRefresh = true) },
                            )
                        }
                    }
                } else {
                    // 3. Recently Watched Poster Row
                    if (recentlyWatchedChannels.isNotEmpty() && searchQuery.isBlank() && selectedLanguage == null && selectedNetwork == null && !favouritesOnly) {
                        item(key = "section_recent") {
                            SportsChannelPosterRow(
                                title = "Recently Watched",
                                channels = recentlyWatchedChannels,
                                favouriteIds = uiState.favouriteChannelIds,
                                horizontalPad = horizontalPad,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 4. Live Now — India International (T20I, ODI, Test) & IPL Matches
                    if (selectedNetwork == null && selectedLanguage == null && !favouritesOnly && searchQuery.isBlank()) {
                        item(key = "section_live_now") {
                            LiveNowMatchesSection(
                                matches = LiveCricketMatchCatalog.matches,
                                selectedFormat = selectedMatchFormat,
                                horizontalPad = horizontalPad,
                                onSelectFormat = { format ->
                                    selectedMatchFormat = if (selectedMatchFormat == format) null else format
                                },
                                onMatchClick = { match ->
                                    selectedMatchForNetwork = match
                                },
                            )
                        }
                    }

                    // 5. Sony Sports Network Row
                    if (sonyChannels.isNotEmpty() && selectedNetwork != SportsNetworkGroup.STAR_SPORTS) {
                        item(key = "section_sony_sports") {
                            SportsChannelPosterRow(
                                title = "Sony Sports Network",
                                channels = sonyChannels,
                                favouriteIds = uiState.favouriteChannelIds,
                                horizontalPad = horizontalPad,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 6. Star Sports Network Row
                    if (starChannels.isNotEmpty() && selectedNetwork != SportsNetworkGroup.SONY_SPORTS) {
                        item(key = "section_star_sports") {
                            SportsChannelPosterRow(
                                title = "Star Sports Network",
                                channels = starChannels,
                                favouriteIds = uiState.favouriteChannelIds,
                                horizontalPad = horizontalPad,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 7. Channels by Language Rows
                    if (languageGroups.isNotEmpty() && selectedLanguage == null && searchQuery.isBlank()) {
                        items(languageGroups, key = { "lang_group_${it.first.name}" }) { (lang, list) ->
                            SportsChannelPosterRow(
                                title = "${lang.displayName} Commentary",
                                channels = list,
                                favouriteIds = uiState.favouriteChannelIds,
                                horizontalPad = horizontalPad,
                                onChannelClick = onChannelSelected,
                                onToggleFavourite = SportsHubRepository::toggleFavourite,
                            )
                        }
                    }

                    // 8. All Channels Poster Grid
                    item(key = "section_all_header") {
                        OttSectionHeader(
                            title = "All Channels (${filteredChannels.size})",
                            modifier = Modifier.padding(horizontal = horizontalPad),
                        )
                    }

                    val chunkedRows = filteredChannels.chunked(gridColumns)
                    items(chunkedRows.size, key = { idx -> "grid_row_$idx" }) { rowIdx ->
                        val rowChannels = chunkedRows[rowIdx]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPad),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowChannels.forEach { channel ->
                                SportsChannelPosterCard(
                                    channel = channel,
                                    isFavourite = channel.id in uiState.favouriteChannelIds,
                                    onClick = { onChannelSelected(channel) },
                                    onToggleFavourite = { SportsHubRepository.toggleFavourite(channel.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(gridColumns - rowChannels.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        selectedMatchForNetwork?.let { match ->
            val networkChannels = remember(uiState.channels, match) {
                val allInNetwork = uiState.channels
                    .filter { it.networkGroup == match.networkGroup }
                    .prioritizeTelugu()
                val primary = allInNetwork.firstOrNull {
                    it.id.equals(match.primaryChannelId, ignoreCase = true)
                }
                val telugu = allInNetwork.filter { it.isTelugu() && it.id != primary?.id }
                val rest = allInNetwork.filter { !it.isTelugu() && it.id != primary?.id }
                buildList {
                    addAll(telugu)
                    primary?.let(::add)
                    addAll(rest)
                }
            }
            LiveMatchNetworkSheet(
                match = match,
                networkChannels = networkChannels,
                favouriteIds = uiState.favouriteChannelIds,
                onDismiss = { selectedMatchForNetwork = null },
                onSelectChannel = { channel ->
                    selectedMatchForNetwork = null
                    onChannelSelected(channel)
                },
                onToggleFavourite = SportsHubRepository::toggleFavourite,
                onOpenNetworkSection = {
                    selectedMatchForNetwork = null
                    selectedNetwork = match.networkGroup
                    selectedLanguage = null
                    favouritesOnly = false
                    coroutineScope.launch {
                        listState.animateScrollToItem(0)
                    }
                },
            )
        }
    }
}

private fun SportsChannel.isTelugu(): Boolean =
    language.equals(SportsLanguageFilter.TELUGU.displayName, ignoreCase = true) ||
        name.contains("telugu", ignoreCase = true)

private fun List<SportsChannel>.prioritizeTelugu(): List<SportsChannel> {
    if (isEmpty()) return this
    val (telugu, others) = partition { it.isTelugu() }
    return telugu + others
}

@Composable
private fun LiveTopBar(
    channelCount: Int,
    lastUpdatedText: String?,
    isCached: Boolean,
    onToggleSearch: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Live TV",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                )
                LivePulsePill()
            }
            val statusLine = buildString {
                append("$channelCount channels")
                lastUpdatedText?.let { append(" • $it") }
                if (isCached) append(" (Cached)")
            }
            Text(
                text = statusLine,
                color = NavPlayOttColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiquidGlassSurface(
                modifier = Modifier
                    .size(40.dp)
                    .liquidTouch(onClick = onToggleSearch),
                shape = CircleShape,
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search Channels",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            LiquidGlassSurface(
                modifier = Modifier
                    .size(40.dp)
                    .liquidTouch(onClick = onRefresh),
                shape = CircleShape,
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Sports Feed",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveHeroSpotlightSection(
    channels: List<SportsChannel>,
    favouriteIds: Set<String>,
    statusBarTop: androidx.compose.ui.unit.Dp,
    channelCount: Int,
    lastUpdatedText: String?,
    isCached: Boolean,
    onWatchNow: (SportsChannel) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onRefresh: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { channels.size })

    LaunchedEffect(channels.size) {
        if (channels.size <= 1) return@LaunchedEffect
        while (true) {
            delay(5_500L)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % channels.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(390.dp + statusBarTop),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val channel = channels[page]
            val isFav = channel.id in favouriteIds
            Box(modifier = Modifier.fillMaxSize()) {
                // Full-bleed channel poster backdrop
                ChannelPosterArtwork(
                    channel = channel,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp,
                )

                // Cinematic Home-style bottom & top gradient scrims
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0x9908090D),
                                    0.35f to Color(0x2208090D),
                                    0.70f to Color(0xCC08090D),
                                    1.0f to NavPlayOttColors.Background,
                                ),
                            ),
                        ),
                )

                // Foreground metadata & Watch Now CTA
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = NavPlayOttDimens.ScreenHorizontal, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LivePulsePill()
                        Text(
                            text = channel.networkGroup.displayName.uppercase(),
                            color = NavPlayOttColors.BrandCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp,
                        )
                        channel.qualityBadge?.let { QualityBadgePill(it) }
                        channel.language?.let { lang ->
                            Text(
                                text = "• $lang",
                                color = NavPlayOttColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OttPrimaryButton(
                            text = "Watch Now",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { onWatchNow(channel) },
                            modifier = Modifier.weight(1f),
                        )

                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(48.dp)
                                .liquidTouch { onToggleFavourite(channel.id) },
                            shape = CircleShape,
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Toggle Favourite",
                                    tint = if (isFav) NavPlayOttColors.LiveRed else Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top floating header overlay (matching Home)
        LiveTopBar(
            channelCount = channelCount,
            lastUpdatedText = lastUpdatedText,
            isCached = isCached,
            onToggleSearch = onToggleSearch,
            onRefresh = onRefresh,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    start = NavPlayOttDimens.ScreenHorizontal,
                    end = NavPlayOttDimens.ScreenHorizontal,
                    top = statusBarTop + 12.dp,
                ),
        )

        // Pager indicator dots
        if (channels.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(channels.size) { idx ->
                    val selected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (selected) 18.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) NavPlayOttColors.BrandCyan else Color.White.copy(alpha = 0.35f),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SportsChannelPosterRow(
    title: String,
    channels: List<SportsChannel>,
    favouriteIds: Set<String>,
    horizontalPad: androidx.compose.ui.unit.Dp,
    onChannelClick: (SportsChannel) -> Unit,
    onToggleFavourite: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OttSectionHeader(
            title = title,
            modifier = Modifier.padding(horizontal = horizontalPad),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 2.dp),
        ) {
            items(channels, key = { "${title}_${it.id}" }) { channel ->
                SportsChannelPosterCard(
                    channel = channel,
                    isFavourite = channel.id in favouriteIds,
                    onClick = { onChannelClick(channel) },
                    onToggleFavourite = { onToggleFavourite(channel.id) },
                    modifier = Modifier.width(158.dp),
                )
            }
        }
    }
}

@Composable
private fun SportsChannelPosterCard(
    channel: SportsChannel,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSurface(
        modifier = modifier
            .height(212.dp)
            .liquidTouch(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Full poster artwork + channel logo
            ChannelPosterArtwork(
                channel = channel,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 16.dp,
            )

            // Subtle bottom frosted scrim for channel name readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC06080E), Color(0xF006080E)),
                        ),
                    ),
            )

            // Top badges: LIVE pill + HD/SD + Favourite heart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LivePulsePill()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    channel.qualityBadge?.let { QualityBadgePill(it) }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .liquidTouch(onClick = onToggleFavourite),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favourite",
                            tint = if (isFavourite) NavPlayOttColors.LiveRed else Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            // Bottom channel title + language
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp,
                )
                channel.language?.let { lang ->
                    Text(
                        text = lang,
                        color = NavPlayOttColors.BrandCyan,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun QualityBadgePill(quality: SportsQualityBadge) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = quality.name,
            color = NavPlayOttColors.BrandCyan,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun SportsLoadingSkeletons(modifier: Modifier = Modifier) {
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

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(158.dp)
                        .height(212.dp)
                        .alpha(pulseAlpha)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(212.dp)
                        .alpha(pulseAlpha)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                )
            }
        }
    }
}

@Composable
private fun LiveNowMatchesSection(
    matches: List<LiveCricketMatch>,
    selectedFormat: CricketMatchFormat?,
    horizontalPad: androidx.compose.ui.unit.Dp,
    onSelectFormat: (CricketMatchFormat) -> Unit,
    onMatchClick: (LiveCricketMatch) -> Unit,
) {
    val visibleMatches = remember(matches, selectedFormat) {
        if (selectedFormat == null) matches else matches.filter { it.format == selectedFormat }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OttSectionHeader(
            title = "Live Now • India & IPL",
            modifier = Modifier.padding(horizontal = horizontalPad),
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad),
        ) {
            items(CricketMatchFormat.entries, key = { "fmt_${it.name}" }) { format ->
                LiquidGlassChip(
                    label = format.label,
                    selected = selectedFormat == format,
                    onClick = { onSelectFormat(format) },
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 2.dp),
        ) {
            items(visibleMatches, key = { it.id }) { match ->
                LiveCricketMatchCard(
                    match = match,
                    onClick = { onMatchClick(match) },
                )
            }
        }
    }
}

@Composable
private fun LiveCricketMatchCard(
    match: LiveCricketMatch,
    onClick: () -> Unit,
) {
    val networkColor = if (match.networkGroup == SportsNetworkGroup.STAR_SPORTS) {
        NavPlayOttColors.BrandCyan
    } else {
        Color(0xFF60A5FA)
    }

    LiquidGlassSurface(
        modifier = Modifier
            .width(304.dp)
            .height(172.dp)
            .liquidTouch(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(match.gradientColors)),
        ) {
            // Subtle bottom frosted scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x2206080E), Color(0xCC06080E)),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top: LIVE pill + Format badge + Network badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LivePulsePill()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = match.format.label,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .border(0.6.dp, networkColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = match.networkGroup.displayName.uppercase(),
                            color = networkColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }

                // Middle: Teams matchup + series
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MatchTeamBadge(code = match.teamACode, isIndia = match.teamACode == "IND")
                        Text(
                            text = "VS",
                            color = NavPlayOttColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        MatchTeamBadge(code = match.teamBCode, isIndia = false)
                        Text(
                            text = "${match.teamA} vs ${match.teamB}",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = "${match.seriesName} • ${match.statusLabel}",
                        color = NavPlayOttColors.TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Bottom: Streaming channel CTA
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Streaming on ${match.broadcastChannelName}",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Open Network Channels",
                        tint = networkColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchTeamBadge(
    code: String,
    isIndia: Boolean,
) {
    val bg = if (isIndia) {
        Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(0.6.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = code,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.5.sp,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveMatchNetworkSheet(
    match: LiveCricketMatch,
    networkChannels: List<SportsChannel>,
    favouriteIds: Set<String>,
    onDismiss: () -> Unit,
    onSelectChannel: (SportsChannel) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onOpenNetworkSection: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0E121D),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LivePulsePill()
                        Text(
                            text = "${match.format.label} • ${match.networkGroup.displayName}",
                            color = NavPlayOttColors.BrandCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Text(
                        text = "${match.teamA} vs ${match.teamB}",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Select a ${match.networkGroup.displayName} channel to watch live",
                        color = NavPlayOttColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            if (networkChannels.isEmpty()) {
                Text(
                    text = "No channels currently loaded for ${match.networkGroup.displayName}.",
                    color = NavPlayOttColors.TextSecondary,
                    fontSize = 13.sp,
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(networkChannels, key = { "sheet_${it.id}" }) { channel ->
                        SportsChannelPosterCard(
                            channel = channel,
                            isFavourite = channel.id in favouriteIds,
                            onClick = { onSelectChannel(channel) },
                            onToggleFavourite = { onToggleFavourite(channel.id) },
                            modifier = Modifier.width(156.dp),
                        )
                    }
                }
            }

            OttPrimaryButton(
                text = "Open ${match.networkGroup.displayName} Section",
                icon = Icons.Rounded.PlayArrow,
                onClick = onOpenNetworkSection,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
