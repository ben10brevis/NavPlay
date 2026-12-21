package com.nuvio.app.features.navtune

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.LocalNuvioBottomNavigationOverlayPadding
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import kotlinx.coroutines.launch

@Composable
internal fun NavTuneSearchScreen(
    onBack: () -> Unit,
    onAlbumClick: (NavTuneAlbum) -> Unit,
    onArtistClick: (NavTuneArtist) -> Unit,
    onPlaylistClick: (NavTunePlaylist) -> Unit,
) {
    PlatformBackHandler(enabled = true, onBack = onBack)

    val scope = rememberCoroutineScope()
    val history by NavTuneRepository.searchHistory.collectAsStateWithLifecycle()
    val localSongs by NavTuneRepository.localSongs.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(NavTuneSearchFilter.ALL) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<NavTuneSearchResults?>(null) }

    fun runSearch(q: String = query, f: NavTuneSearchFilter = filter) {
        val clean = q.trim()
        if (clean.isEmpty()) {
            results = null
            error = null
            return
        }
        if (f == NavTuneSearchFilter.LOCAL) {
            val matched = localSongs.filter {
                it.title.contains(clean, ignoreCase = true) || it.artist.contains(clean, ignoreCase = true)
            }
            results = NavTuneSearchResults(localSongs = matched)
            error = null
            return
        }
        loading = true
        error = null
        scope.launch {
            NavTuneRepository.search(clean, f)
                .onSuccess { res ->
                    val localMatched = if (f == NavTuneSearchFilter.ALL) {
                        localSongs.filter {
                            it.title.contains(clean, ignoreCase = true) || it.artist.contains(clean, ignoreCase = true)
                        }
                    } else emptyList()
                    results = res.copy(localSongs = localMatched)
                    error = null
                }
                .onFailure { err ->
                    error = err.message ?: "Search failed"
                }
            loading = false
        }
    }

    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavPlayOttColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(NavPlayOttColors.BackgroundSecondary)
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search songs, albums, artists...", color = NavPlayOttColors.TextMuted, fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(NavPlayOttColors.BrandCyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = NavPlayOttColors.TextMuted,
                        modifier = Modifier.size(18.dp).clickable {
                            query = ""
                            results = null
                            error = null
                        },
                    )
                }
            }
        }

        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NavTuneSearchFilter.entries.forEach { item ->
                val selected = filter == item
                Surface(
                    onClick = {
                        filter = item
                        if (query.isNotBlank()) runSearch(query, item)
                    },
                    shape = CircleShape,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(0.75.dp, if (selected) Color.White else Color.White.copy(alpha = 0.14f)),
                ) {
                    Text(
                        text = item.label,
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp).let {
                PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding)
            },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NavPlayOttColors.BrandCyan)
                    }
                }
            } else if (error != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(error ?: "Search failed", color = Color.White, fontSize = 14.sp)
                        Button(
                            onClick = { runSearch() },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        ) {
                            Text("Retry", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else if (results == null) {
                if (history.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Recent Searches", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Clear",
                                color = NavPlayOttColors.BrandCyan,
                                fontSize = 13.sp,
                                modifier = Modifier.clickable { NavTuneRepository.clearSearchHistory() },
                            )
                        }
                    }
                    items(history, key = { "hist_$it" }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    query = item
                                    runSearch(item, filter)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(18.dp))
                            Text(item, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove",
                                tint = NavPlayOttColors.TextMuted,
                                modifier = Modifier.size(16.dp).clickable { NavTuneRepository.removeSearchHistoryItem(item) },
                            )
                        }
                    }
                }
            } else {
                val r = results!!
                val empty = r.songs.isEmpty() && r.albums.isEmpty() && r.artists.isEmpty() && r.playlists.isEmpty() && r.localSongs.isEmpty()
                if (empty) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                            Text("No results found for \"$query\"", color = NavPlayOttColors.TextMuted, fontSize = 14.sp)
                        }
                    }
                }
                if (r.songs.isNotEmpty()) {
                    item { Text("Songs", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    items(r.songs, key = { "ss_${it.id}" }) { song ->
                        NavTuneSongRow(
                            song = song,
                            onClick = { NavTuneRepository.playSong(song, r.songs) },
                            onDownloadClick = { NavTuneRepository.downloadSong(song) },
                        )
                    }
                }
                if (r.localSongs.isNotEmpty()) {
                    item { Text("Local Library", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    items(r.localSongs, key = { "ls_${it.id}" }) { song ->
                        NavTuneSongRow(
                            song = song,
                            onClick = { NavTuneRepository.playSong(song, r.localSongs) },
                        )
                    }
                }
                if (r.albums.isNotEmpty()) {
                    item { Text("Albums", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    items(r.albums, key = { "sa_${it.id}" }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAlbumClick(album) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AsyncImage(
                                model = album.artworkUrl,
                                contentDescription = album.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)).background(NavPlayOttColors.BackgroundSecondary),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(album.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(album.artist, color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (r.artists.isNotEmpty()) {
                    item { Text("Artists", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    items(r.artists, key = { "sar_${it.id}" }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onArtistClick(artist) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AsyncImage(
                                model = artist.artworkUrl,
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(50.dp).clip(CircleShape).background(NavPlayOttColors.BackgroundSecondary),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist.name, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                artist.subtitle?.let { Text(it, color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp, maxLines = 1) }
                            }
                        }
                    }
                }
                if (r.playlists.isNotEmpty()) {
                    item { Text("Playlists", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    items(r.playlists, key = { "spl_${it.id}" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPlaylistClick(pl) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AsyncImage(
                                model = pl.artworkUrl,
                                contentDescription = pl.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)).background(NavPlayOttColors.BackgroundSecondary),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                pl.subtitle?.let { Text(it, color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavTuneSongRow(
    song: NavTuneSong,
    onClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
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
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(22.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(song.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailingContent != null) {
            trailingContent()
        } else if (onDownloadClick != null && !song.isLocal) {
            IconButton(onClick = onDownloadClick) {
                Icon(Icons.Rounded.Download, contentDescription = "Download", tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(20.dp))
            }
        }
    }
}
