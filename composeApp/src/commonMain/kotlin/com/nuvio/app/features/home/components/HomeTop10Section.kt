package com.nuvio.app.features.home.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioPosterWatchedOverlay
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.NavPlayOttDimens
import com.nuvio.app.core.ui.ott.OttBadge
import com.nuvio.app.core.ui.ott.OttSectionHeader
import com.nuvio.app.core.ui.ott.OttTop10Numeral
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.watching.application.WatchingState

/**
 * JioHotstar-inspired Top 10 ranked poster shelf with large stylized silver-white numerals
 * overlapping the lower-left corner of crisp rounded 2:3 posters.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeTop10Section(
    title: String,
    items: List<MetaPreview>,
    sectionPadding: Dp,
    watchedKeys: Set<String> = emptySet(),
    fullyWatchedSeriesKeys: Set<String> = emptySet(),
    onViewAllClick: (() -> Unit)? = null,
    onPosterClick: ((MetaPreview) -> Unit)? = null,
    onPosterLongClick: ((MetaPreview) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val rankedItems = items.take(10)
    if (rankedItems.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OttSectionHeader(
            title = title,
            onSeeAllClick = onViewAllClick,
            modifier = Modifier.padding(horizontal = sectionPadding),
        )
        LazyRow(
            contentPadding = PaddingValues(start = sectionPadding, end = sectionPadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(
                items = rankedItems,
                key = { index, item -> "top10_${index}_${item.stableKey()}" },
            ) { index, item ->
                val isWatched = WatchingState.isPosterWatched(
                    watchedKeys = watchedKeys,
                    item = item,
                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                )
                Box(
                    modifier = Modifier
                        .width(136.dp)
                        .height(172.dp),
                ) {
                    val posterUrl = item.poster ?: item.banner
                    val shape = RoundedCornerShape(NavPlayOttDimens.PosterCornerRadius)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .width(114.dp)
                            .aspectRatio(2f / 3f)
                            .clip(shape)
                            .background(NavPlayOttColors.Card)
                            .combinedClickable(
                                enabled = onPosterClick != null || onPosterLongClick != null,
                                onClick = { onPosterClick?.invoke(item) },
                                onLongClick = onPosterLongClick?.let { { it(item) } },
                            ),
                    ) {
                        AsyncImage(
                            model = posterUrl,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                                    ),
                                ),
                        )
                        if (index < 3) {
                            OttBadge(
                                text = "TOP 10",
                                isAccent = true,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                            )
                        }
                        NuvioPosterWatchedOverlay(isWatched = isWatched)
                    }
                    OttTop10Numeral(
                        rank = index + 1,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-2).dp, y = 4.dp),
                    )
                }
            }
        }
    }
}
