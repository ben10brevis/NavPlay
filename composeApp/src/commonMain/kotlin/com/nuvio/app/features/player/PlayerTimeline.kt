package com.nuvio.app.features.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.i18n.localizedEpisodeTitle
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.features.streams.StreamBadge
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

internal val PlayerTimelineContentInset = 2.dp

private val MediaTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.60f),
    offset = Offset(0f, 1.5f),
    blurRadius = 6f,
)

@Composable
internal fun PlayerMediaInformation(
    title: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    episodeTitle: String?,
    releaseInfo: String?,
    metrics: PlayerLayoutMetrics,
    badges: List<StreamBadge> = emptyList(),
    categoryLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val typeScale = MaterialTheme.nuvioTypeScale
    val secondaryLine = when {
        seasonNumber != null && episodeNumber != null -> {
            val episodeCode = stringResource(Res.string.compose_player_episode_code_full, seasonNumber, episodeNumber)
            val displayEpisodeTitle = localizedEpisodeTitle(episodeTitle, episodeNumber)
            if (displayEpisodeTitle.isNullOrBlank()) episodeCode else "$episodeCode • $displayEpisodeTitle"
        }
        !categoryLabel.isNullOrBlank() -> categoryLabel
        !releaseInfo.isNullOrBlank() -> releaseInfo
        else -> null
    }

    Column(modifier = modifier.padding(horizontal = PlayerTimelineContentInset)) {
        if (!secondaryLine.isNullOrBlank()) {
            Text(
                text = secondaryLine,
                style = typeScale.bodyMd.copy(
                    fontSize = metrics.episodeInfoSize,
                    fontWeight = FontWeight.Medium,
                    shadow = MediaTextShadow,
                ),
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = title,
            style = typeScale.titleLg.copy(
                fontSize = (metrics.titleSize.value + 2f).sp,
                lineHeight = (metrics.titleSize.value + 2f).sp * 1.14f,
                fontWeight = FontWeight.Bold,
                shadow = MediaTextShadow,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (badges.isNotEmpty()) {
            PlayerBadges(badges = badges, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
internal fun PlayerTimelineDetails(
    title: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    episodeTitle: String?,
    releaseInfo: String?,
    metrics: PlayerLayoutMetrics,
    badges: List<StreamBadge> = emptyList(),
) {
    PlayerMediaInformation(
        title = title,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        episodeTitle = episodeTitle,
        releaseInfo = releaseInfo,
        metrics = metrics,
        badges = badges,
    )
}

@Composable
internal fun PlayerTimeline(
    snapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    onScrubChange: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Each chapter after the first gets a mark where it starts. */
    chapters: List<PlayerChapter> = emptyList(),
) {
    val durationMs = snapshot.durationMs.coerceAtLeast(0L)
    val rangeEnd = durationMs.coerceAtLeast(1L).toFloat()
    val bufferedFraction = (snapshot.bufferedPositionMs.toFloat() / rangeEnd).coerceIn(0f, 1f)
    val description = stringResource(Res.string.player_seek_position)
    var scrubPosition by remember { mutableStateOf<Long?>(null) }
    val activePositionMs = (scrubPosition ?: displayedPositionMs).coerceIn(0L, durationMs.coerceAtLeast(1L))
    val currentFraction = if (durationMs > 0L) (activePositionMs.toFloat() / rangeEnd).coerceIn(0f, 1f) else 0f
    val chapterFractions = remember(chapters, durationMs) {
        if (durationMs <= 0L) emptyList()
        else chapters.map { (it.startMs / rangeEnd).coerceIn(0f, 1f) }
    }

    LiquidGlassSlider(
        value = currentFraction,
        bufferedFraction = bufferedFraction,
        enabled = enabled && durationMs > 0L,
        trackHeight = 5.dp,
        activeTrackHeight = 8.dp,
        touchHeight = 32.dp,
        showHandleAlways = true,
        chapterFractions = chapterFractions,
        semanticDescription = description,
        onValueChange = { fraction ->
            val position = (fraction * durationMs).toLong().coerceIn(0L, durationMs)
            scrubPosition = position
            onScrubChange(position)
        },
        onValueChangeFinished = { fraction ->
            val finalPos = (fraction * durationMs).toLong().coerceIn(0L, durationMs)
            scrubPosition = null
            onScrubFinished(finalPos)
        },
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * The name of the chapter at [positionMs], or "Chapter N" when the file gives it none. Hidden when
 * "Show Chapter Title" is off.
 */
@Composable
internal fun PlayerChapterTitle(
    chapters: List<PlayerChapter>,
    positionMs: Long,
    modifier: Modifier = Modifier,
) {
    val settings by PlayerSettingsRepository.uiState.collectAsState()
    if (!settings.chapterTitleEnabled) return
    val index = PlayerChapters.indexAt(chapters, positionMs)
    if (index < 0) return
    Text(
        text = chapters[index].title ?: stringResource(Res.string.compose_player_chapter_number, index + 1),
        style = MaterialTheme.nuvioTypeScale.bodyMd.copy(shadow = MediaTextShadow),
        color = Color.White.copy(alpha = 0.9f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = PlayerTimelineContentInset),
    )
}
