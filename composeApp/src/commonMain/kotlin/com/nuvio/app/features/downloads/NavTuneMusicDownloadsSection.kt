package com.nuvio.app.features.downloads

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.nuvio.app.features.navtune.NavTuneDownloadStatus
import com.nuvio.app.features.navtune.NavTuneRepository

internal fun LazyListScope.navTuneMusicDownloadsContent(
    searchQuery: String,
) {
    item(key = "navtune_music_downloads_root") {
        val downloads by NavTuneRepository.downloads.collectAsStateWithLifecycle()
        val filtered = if (searchQuery.isBlank()) {
            downloads
        } else {
            downloads.filter {
                it.song.title.contains(searchQuery, ignoreCase = true) ||
                    it.song.artist.contains(searchQuery, ignoreCase = true)
            }
        }
        val completedSongs = filtered.filter { it.status == NavTuneDownloadStatus.COMPLETED }.map { it.song }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "NavTune Music Downloads (${filtered.size})",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            if (filtered.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = NavPlayOttColors.BackgroundSecondary,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NavPlayOttColors.BrandCyan, modifier = Modifier.size(30.dp))
                        Text("No music downloads yet", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Download songs from NavTune to listen offline.", color = NavPlayOttColors.TextMuted, fontSize = 13.sp)
                    }
                }
            } else {
                filtered.forEach { item ->
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(NavPlayOttColors.BackgroundSecondary)
                            .border(0.75.dp, Color.White.copy(alpha = 0.08f), shape)
                            .clickable(enabled = item.status == NavTuneDownloadStatus.COMPLETED) {
                                NavTuneRepository.playSong(item.song, completedSongs.ifEmpty { listOf(item.song) })
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.06f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!item.song.artworkUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.song.artworkUrl,
                                    contentDescription = item.song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NavPlayOttColors.BrandCyan)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.song.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.song.artist, color = NavPlayOttColors.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (item.status == NavTuneDownloadStatus.DOWNLOADING || item.status == NavTuneDownloadStatus.QUEUED) {
                                LinearProgressIndicator(
                                    progress = { item.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = NavPlayOttColors.BrandCyan,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                )
                            } else if (item.status == NavTuneDownloadStatus.FAILED) {
                                Text(item.errorMessage ?: "Download failed", color = Color(0xFFEF4444), fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                        when (item.status) {
                            NavTuneDownloadStatus.DOWNLOADING, NavTuneDownloadStatus.QUEUED -> {
                                IconButton(onClick = { NavTuneRepository.pauseDownload(item.song.id) }) {
                                    Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White)
                                }
                            }
                            NavTuneDownloadStatus.PAUSED -> {
                                IconButton(onClick = { NavTuneRepository.resumeDownload(item.song.id) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = Color.White)
                                }
                            }
                            NavTuneDownloadStatus.FAILED -> {
                                IconButton(onClick = { NavTuneRepository.resumeDownload(item.song.id) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = NavPlayOttColors.BrandCyan)
                                }
                            }
                            NavTuneDownloadStatus.COMPLETED -> Unit
                        }
                        IconButton(onClick = { NavTuneRepository.deleteDownload(item.song.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
