package com.nuvio.app.features.navtune

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.LocalNuvioBottomNavigationOverlayPadding
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.downloads.navTuneMusicDownloadsContent

@Composable
internal fun NavTuneLibraryTabScreen(
    topHeader: @Composable () -> Unit,
    onPlaylistClick: (NavTunePlaylist) -> Unit,
) {
    val likedSongs by NavTuneRepository.likedSongs.collectAsStateWithLifecycle()
    val playlists by NavTuneRepository.playlists.collectAsStateWithLifecycle()
    val localSongs by NavTuneRepository.localSongs.collectAsStateWithLifecycle()
    val recentlyPlayed by NavTuneRepository.recentlyPlayed.collectAsStateWithLifecycle()
    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavPlayOttColors.Background),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "lib_header") { topHeader() }
        item(key = "lib_title") {
            Text(
                text = "Music Library",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item(key = "lib_liked") {
            Surface(
                onClick = { if (likedSongs.isNotEmpty()) NavTuneRepository.playSongs(likedSongs, 0) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = NavPlayOttColors.BackgroundSecondary,
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Liked Songs", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("${likedSongs.size} songs", color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp)
                    }
                }
            }
        }
        if (playlists.isNotEmpty()) {
            item(key = "lib_pl_hdr") {
                Text("Playlists", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            }
            items(playlists, key = { "lib_pl_${it.id}" }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavPlayOttColors.BackgroundSecondary)
                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .clickable { onPlaylistClick(pl) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = NavPlayOttColors.BrandCyan)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${pl.songs.size} songs", color = NavPlayOttColors.TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }
        if (localSongs.isNotEmpty()) {
            item(key = "lib_local_hdr") {
                Text("Local Audio (${localSongs.size})", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            }
            items(localSongs.take(40), key = { "lib_loc_${it.id}" }) { song ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    NavTuneSongRow(song = song, onClick = { NavTuneRepository.playSong(song, localSongs) })
                }
            }
        }
        if (recentlyPlayed.isNotEmpty()) {
            item(key = "lib_rec_hdr") {
                Text("Recently Played", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            }
            items(recentlyPlayed.take(25), key = { "lib_rec_${it.id}" }) { song ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    NavTuneSongRow(song = song, onClick = { NavTuneRepository.playSong(song, recentlyPlayed) })
                }
            }
        }
        if (likedSongs.isEmpty() && playlists.isEmpty() && localSongs.isEmpty() && recentlyPlayed.isEmpty()) {
            item(key = "lib_empty") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(36.dp))
                    Text("Your NavTune library is empty", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Like songs, create playlists, or scan local audio.", color = NavPlayOttColors.TextMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
internal fun NavTuneDownloadsTabScreen(
    topHeader: @Composable () -> Unit,
) {
    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NavPlayOttColors.Background),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "dl_header") { topHeader() }
        item(key = "dl_pad_wrap") {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text("Offline Music", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
        navTuneMusicDownloadsContent(searchQuery = "")
    }
}
