package com.nuvio.app.features.home.components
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.appearance.NavPlayContentRegion
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.addons.ManagedAddon

/**
 * JioHotstar-inspired Browse Sheet exposing real NavPlay filters, regions/languages,
 * and connected addons/sources in clean 3-column dark tile grids.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeBrowseSheet(
    visible: Boolean,
    activeFilter: HomeQuickFilter,
    activeRegion: NavPlayContentRegion,
    connectedAddons: List<ManagedAddon>,
    availableGenres: List<String>,
    onDismiss: () -> Unit,
    onSelectFilter: (HomeQuickFilter) -> Unit,
    onSelectRegion: (NavPlayContentRegion) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenGenreSearch: (String) -> Unit,
) {
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    NuvioModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NavPlayOttColors.BackgroundSecondary,
        showDragHandle = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Browse NavPlay",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(NavPlayOttColors.Elevated)
                        .liquidTouch(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Section 1: Browse Categories
                item(key = "browse_categories") {
                    BrowseGridSection(title = "Browse") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BrowseTile(
                                title = "All",
                                icon = Icons.Rounded.AutoAwesome,
                                selected = activeFilter == HomeQuickFilter.ALL,
                                accentGradient = listOf(Color(0xFF1A2546), Color(0xFF111524)),
                                onClick = {
                                    onSelectFilter(HomeQuickFilter.ALL)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BrowseTile(
                                title = "Movies",
                                icon = Icons.Rounded.Movie,
                                selected = activeFilter == HomeQuickFilter.MOVIES,
                                accentGradient = listOf(Color(0xFF1D2C56), Color(0xFF111626)),
                                onClick = {
                                    onSelectFilter(HomeQuickFilter.MOVIES)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BrowseTile(
                                title = "Series",
                                icon = Icons.Rounded.Tv,
                                selected = activeFilter == HomeQuickFilter.SERIES,
                                accentGradient = listOf(Color(0xFF281F4D), Color(0xFF121524)),
                                onClick = {
                                    onSelectFilter(HomeQuickFilter.SERIES)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BrowseTile(
                                title = "Cricket",
                                icon = Icons.Rounded.SportsCricket,
                                selected = false,
                                accentGradient = listOf(Color(0xFF3A1828), Color(0xFF141520)),
                                onClick = {
                                    onDismiss()
                                    onOpenLive()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BrowseTile(
                                title = "Search",
                                icon = Icons.Rounded.Search,
                                selected = false,
                                accentGradient = listOf(Color(0xFF152E3B), Color(0xFF111620)),
                                onClick = {
                                    onDismiss()
                                    onOpenSearch()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Section 2: Popular Languages / Regions (real NavPlayContentRegion!)
                item(key = "browse_languages") {
                    val regions = listOf(
                        NavPlayContentRegion.PAN_INDIAN to "Pan-Indian",
                        NavPlayContentRegion.TELUGU to "Telugu",
                        NavPlayContentRegion.HINDI to "Hindi",
                        NavPlayContentRegion.TAMIL to "Tamil",
                        NavPlayContentRegion.MALAYALAM to "Malayalam",
                        NavPlayContentRegion.KANNADA to "Kannada",
                        NavPlayContentRegion.HOLLYWOOD_EN to "English",
                        NavPlayContentRegion.ANIME to "Anime",
                        NavPlayContentRegion.DEFAULT to "Default",
                    )
                    BrowseGridSection(title = "Popular Languages") {
                        regions.chunked(3).forEachIndexed { rowIndex, chunk ->
                            if (rowIndex > 0) Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                chunk.forEach { (region, label) ->
                                    BrowseTextTile(
                                        title = label,
                                        selected = activeRegion == region,
                                        onClick = {
                                            onSelectRegion(region)
                                            onDismiss()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(3 - chunk.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                // Section 3: Connected Addons / Sources (real installed addons!)
                if (connectedAddons.isNotEmpty()) {
                    item(key = "browse_addons") {
                        BrowseGridSection(title = "Your Sources & Addons") {
                            connectedAddons.take(9).chunked(3).forEachIndexed { rowIndex, chunk ->
                                if (rowIndex > 0) Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    chunk.forEach { addon ->
                                        BrowseTile(
                                            title = addon.displayTitle,
                                            icon = Icons.Rounded.Extension,
                                            selected = false,
                                            accentGradient = listOf(Color(0xFF191D2A), Color(0xFF12151E)),
                                            onClick = {
                                                onDismiss()
                                                onOpenGenreSearch(addon.displayTitle)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - chunk.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // Section 4: Genres discovered from live catalogs
                if (availableGenres.isNotEmpty()) {
                    item(key = "browse_genres") {
                        BrowseGridSection(title = "Popular Genres") {
                            availableGenres.take(9).chunked(3).forEachIndexed { rowIndex, chunk ->
                                if (rowIndex > 0) Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    chunk.forEach { genre ->
                                        BrowseTextTile(
                                            title = genre,
                                            selected = false,
                                            onClick = {
                                                onDismiss()
                                                onOpenGenreSearch(genre)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - chunk.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseGridSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        content()
    }
}

@Composable
private fun BrowseTile(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    accentGradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(72.dp)
            .clip(shape)
            .background(Brush.verticalGradient(accentGradient))
            .border(
                BorderStroke(
                    width = if (selected) 1.2.dp else 0.75.dp,
                    color = if (selected) NavPlayOttColors.BrandCyan else NavPlayOttColors.BorderSubtle,
                ),
                shape,
            )
            .liquidTouch(onClick = onClick)
            .padding(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) NavPlayOttColors.BrandCyan else Color.White.copy(alpha = 0.78f),
            modifier = Modifier
                .size(18.dp)
                .align(Alignment.TopStart),
        )
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun BrowseTextTile(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.horizontalGradient(
                        listOf(
                            NavPlayOttColors.BrandBlue.copy(alpha = 0.34f),
                            NavPlayOttColors.BrandViolet.copy(alpha = 0.28f),
                        ),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(NavPlayOttColors.Card, Color(0xFF12151E)),
                    )
                },
            )
            .border(
                BorderStroke(
                    width = if (selected) 1.2.dp else 0.75.dp,
                    color = if (selected) NavPlayOttColors.BrandCyan else NavPlayOttColors.BorderSubtle,
                ),
                shape,
            )
            .liquidTouch(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
