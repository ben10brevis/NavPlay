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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.nuvio.app.core.ui.LocalNuvioBottomNavigationOverlayPadding
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.ott.NavPlayOttColors

@Composable
internal fun NavTuneAlbumDetailScreen(
    route: NavTuneScreenRoute.Album,
    onBack: () -> Unit,
    onArtistClick: (String, String) -> Unit,
) {
    PlatformBackHandler(enabled = true, onBack = onBack)

    var detail by remember(route.albumId) { mutableStateOf<NavTuneAlbumDetail?>(null) }
    var loading by remember(route.albumId) { mutableStateOf(true) }
    var error by remember(route.albumId) { mutableStateOf<String?>(null) }
    val likedAlbumIds by NavTuneRepository.likedAlbumIds.collectAsStateWithLifecycle()
    val isLiked = route.albumId in likedAlbumIds

    LaunchedEffect(route.albumId) {
        loading = true
        error = null
        NavTunePlatform.fetchAlbumDetail(route.albumId)
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Unable to load album" }
        loading = false
    }

    val title = detail?.album?.title ?: route.initialTitle ?: "Album"
    val artist = detail?.album?.artist ?: route.initialArtist ?: ""
    val artwork = detail?.album?.artworkUrl ?: route.initialArtwork
    val songs = detail?.songs.orEmpty()
    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavPlayOttColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { NavTuneRepository.toggleLikeAlbum(route.albumId) }) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Save album",
                        tint = if (isLiked) Color(0xFFEC4899) else Color.White,
                    )
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AsyncImage(
                    model = artwork.navTuneArtworkAt(900),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(NavPlayOttColors.BackgroundSecondary),
                )
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (artist.isNotBlank()) {
                    Text(
                        text = artist,
                        color = NavPlayOttColors.BrandCyan,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable(enabled = detail?.album?.artistId != null) {
                            detail?.album?.artistId?.let { onArtistClick(it, artist) }
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { if (songs.isNotEmpty()) NavTuneRepository.playSongs(songs, 0) },
                        enabled = songs.isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        onClick = { if (songs.isNotEmpty()) NavTuneRepository.playSongs(songs.shuffled(), 0) },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Shuffle", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        if (loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NavPlayOttColors.BrandCyan)
                }
            }
        } else if (error != null) {
            item { Text(error!!, color = Color(0xFFEF4444), fontSize = 13.5.sp) }
        } else {
            items(songs, key = { "alb_${it.id}" }) { song ->
                NavTuneSongRow(
                    song = song,
                    onClick = { NavTuneRepository.playSong(song, songs) },
                    onDownloadClick = { NavTuneRepository.downloadSong(song) },
                )
            }
        }
    }
}

@Composable
internal fun NavTuneArtistDetailScreen(
    route: NavTuneScreenRoute.Artist,
    onBack: () -> Unit,
    onAlbumClick: (NavTuneAlbum) -> Unit,
) {
    PlatformBackHandler(enabled = true, onBack = onBack)

    var detail by remember(route.artistId) { mutableStateOf<NavTuneArtistDetail?>(null) }
    var loading by remember(route.artistId) { mutableStateOf(true) }
    var error by remember(route.artistId) { mutableStateOf<String?>(null) }

    LaunchedEffect(route.artistId) {
        loading = true
        error = null
        NavTunePlatform.fetchArtistDetail(route.artistId)
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Unable to load artist" }
        loading = false
    }

    val name = detail?.artist?.name ?: route.initialName ?: "Artist"
    val artwork = detail?.artist?.artworkUrl ?: route.initialArtwork
    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavPlayOttColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AsyncImage(
                    model = artwork.navTuneArtworkAt(900),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(150.dp).clip(CircleShape).background(NavPlayOttColors.BackgroundSecondary),
                )
                Text(name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                detail?.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    Text(desc, color = NavPlayOttColors.TextMuted, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NavPlayOttColors.BrandCyan)
                }
            }
        } else if (error != null) {
            item { Text(error!!, color = Color(0xFFEF4444), fontSize = 13.5.sp) }
        } else {
            val topSongs = detail?.topSongs.orEmpty()
            if (topSongs.isNotEmpty()) {
                item { Text("Popular Songs", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                items(topSongs, key = { "art_s_${it.id}" }) { song ->
                    NavTuneSongRow(
                        song = song,
                        onClick = { NavTuneRepository.playSong(song, topSongs) },
                        onDownloadClick = { NavTuneRepository.downloadSong(song) },
                    )
                }
            }
            val albums = detail?.albums.orEmpty()
            if (albums.isNotEmpty()) {
                item { Text("Albums & Releases", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(albums, key = { "art_a_${it.id}" }) { album ->
                            NavTuneAlbumCard(album = album, onClick = { onAlbumClick(album) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavTunePlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
) {
    PlatformBackHandler(enabled = true, onBack = onBack)

    val localPlaylists by NavTuneRepository.playlists.collectAsStateWithLifecycle()
    val localPlaylist = localPlaylists.firstOrNull { it.id == playlistId }

    var remotePlaylist by remember(playlistId) { mutableStateOf<NavTunePlaylist?>(null) }
    var loading by remember(playlistId) { mutableStateOf(localPlaylist == null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }

    LaunchedEffect(playlistId, localPlaylist == null) {
        if (localPlaylist == null) {
            loading = true
            NavTunePlatform.fetchPlaylistSongs(playlistId).onSuccess { remotePlaylist = it }
            loading = false
        }
    }

    val playlist = localPlaylist ?: remotePlaylist
    val songs = playlist?.songs.orEmpty()
    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavPlayOttColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                if (localPlaylist != null) {
                    IconButton(onClick = {
                        renameText = localPlaylist.title
                        showRenameDialog = true
                    }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = Color.White)
                    }
                    IconButton(onClick = {
                        NavTuneRepository.deletePlaylist(localPlaylist.id)
                        onBack()
                    }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444))
                    }
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(playlist?.title ?: "Playlist", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("${songs.size} songs", color = NavPlayOttColors.TextMuted, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { if (songs.isNotEmpty()) NavTuneRepository.playSongs(songs, 0) },
                        enabled = songs.isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        onClick = { if (songs.isNotEmpty()) NavTuneRepository.playSongs(songs.shuffled(), 0) },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Shuffle", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        if (loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NavPlayOttColors.BrandCyan)
                }
            }
        } else {
            itemsIndexed(songs, key = { idx, s -> "pl_${idx}_${s.id}" }) { _, song ->
                NavTuneSongRow(
                    song = song,
                    onClick = { NavTuneRepository.playSong(song, songs) },
                    trailingContent = if (localPlaylist != null) {
                        {
                            IconButton(onClick = { NavTuneRepository.removeSongFromPlaylist(localPlaylist.id, song.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null,
                )
            }
        }
    }

    if (showRenameDialog && localPlaylist != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Playlist") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    NavTuneRepository.renamePlaylist(localPlaylist.id, renameText)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }
}
