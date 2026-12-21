package com.nuvio.app.features.navtune

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.ott.NavPlayOttColors

/**
 * Persistent Liquid Glass mini-player visible across NavPlay & NavTune whenever a song is loaded
 * and not dismissed by the user. Dismissing hides the bar without stopping background playback.
 */
@Composable
internal fun NavTuneMiniPlayer(
    modifier: Modifier = Modifier,
) {
    val playerState by NavTuneRepository.playerState.collectAsStateWithLifecycle()
    val dismissed by NavTuneRepository.miniPlayerDismissed.collectAsStateWithLifecycle()
    val fullOpen by NavTuneRepository.fullPlayerOpen.collectAsStateWithLifecycle()

    val song = playerState.currentSong
    val visible = song != null && !dismissed && !fullOpen

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
    ) {
        if (song == null) return@AnimatedVisibility
        val shape = RoundedCornerShape(18.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(shape)
                .background(Color(0xE6141824))
                .border(0.85.dp, Color.White.copy(alpha = 0.16f), shape)
                .clickable { NavTuneRepository.openFullPlayer() }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NavPlayOttColors.BackgroundSecondary),
                contentAlignment = Alignment.Center,
            ) {
                if (!song.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = song.artworkUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NavPlayOttColors.BrandCyan, modifier = Modifier.size(20.dp))
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = song.title,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = { NavTuneRepository.togglePlayPause() },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = Color.White,
                )
            }
            IconButton(
                onClick = { NavTuneRepository.skipNext() },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
            }
            IconButton(
                onClick = { NavTuneRepository.dismissMiniPlayer() },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss mini-player", tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}
