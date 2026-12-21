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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.ui.LocalNuvioBottomNavigationOverlayPadding
import com.nuvio.app.core.ui.glass.liquidTouch
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileAvatarContent
import com.nuvio.app.features.profiles.ProfileRepository

@Composable
internal fun NavTuneHostScreen(
    topHeader: @Composable () -> Unit,
    onOpenMusicSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        NavTuneRepository.initialize()
    }

    val ytMusicAccount by NavTuneRepository.ytMusicAccount.collectAsStateWithLifecycle()
    var showMandatoryYtLogin by remember { mutableStateOf(false) }

    LaunchedEffect(ytMusicAccount.isConnected) {
        if (ytMusicAccount.isConnected) {
            showMandatoryYtLogin = false
            NavTuneRepository.loadHome(force = true)
        } else {
            showMandatoryYtLogin = true
        }
    }

    val activeTab by NavTuneModeController.activeTab.collectAsStateWithLifecycle()
    var routeStack by remember { mutableStateOf<List<NavTuneScreenRoute>>(emptyList()) }
    val currentRoute = routeStack.lastOrNull()

    fun push(route: NavTuneScreenRoute) {
        routeStack = routeStack + route
    }

    fun pop() {
        if (routeStack.isNotEmpty()) {
            routeStack = routeStack.dropLast(1)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(NavPlayOttColors.Background)) {
        if (!ytMusicAccount.isConnected) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = LocalNuvioBottomNavigationOverlayPadding.current + 24.dp),
            ) {
                topHeader()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = NavPlayOttColors.BackgroundSecondary,
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFA855F7), Color(0xFF00D4FF)),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Text(
                                text = "Sign in to YouTube Music",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Connect your YouTube Music account to sync personalized recommendations, trending Pan-India & English charts, and your library.",
                                color = NavPlayOttColors.TextMuted,
                                fontSize = 13.5.sp,
                            )
                            Button(
                                onClick = { showMandatoryYtLogin = true },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Sign in with YouTube Music", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
            if (showMandatoryYtLogin) {
                YtMusicConnectSheet(
                    onConnected = {
                        showMandatoryYtLogin = false
                        NavTuneRepository.loadHome(force = true)
                    },
                    onDismiss = { showMandatoryYtLogin = false },
                )
            }
        } else if (currentRoute != null) {
            when (currentRoute) {
                is NavTuneScreenRoute.Home -> {
                    routeStack = emptyList()
                }
                is NavTuneScreenRoute.Search -> NavTuneSearchScreen(
                    onBack = ::pop,
                    onAlbumClick = { album ->
                        push(NavTuneScreenRoute.Album(album.id, album.title, album.artist, album.artworkUrl))
                    },
                    onArtistClick = { artist ->
                        push(NavTuneScreenRoute.Artist(artist.id, artist.name, artist.artworkUrl))
                    },
                    onPlaylistClick = { playlist ->
                        push(NavTuneScreenRoute.Playlist(playlist.id))
                    },
                )
                is NavTuneScreenRoute.Album -> NavTuneAlbumDetailScreen(
                    route = currentRoute,
                    onBack = ::pop,
                    onArtistClick = { artistId, artistName ->
                        push(NavTuneScreenRoute.Artist(artistId, artistName, null))
                    },
                )
                is NavTuneScreenRoute.Artist -> NavTuneArtistDetailScreen(
                    route = currentRoute,
                    onBack = ::pop,
                    onAlbumClick = { album ->
                        push(NavTuneScreenRoute.Album(album.id, album.title, album.artist, album.artworkUrl))
                    },
                )
                is NavTuneScreenRoute.Playlist -> NavTunePlaylistDetailScreen(
                    playlistId = currentRoute.playlistId,
                    onBack = ::pop,
                )
            }
        } else {
            when (activeTab) {
                NavTuneNavTab.HOME -> NavTuneHomeContent(
                    topHeader = topHeader,
                    onSearchClick = { NavTuneModeController.selectTab(NavTuneNavTab.SEARCH) },
                    onSettingsClick = onOpenMusicSettings,
                    onAlbumClick = { album ->
                        push(NavTuneScreenRoute.Album(album.id, album.title, album.artist, album.artworkUrl))
                    },
                    onArtistClick = { artist ->
                        push(NavTuneScreenRoute.Artist(artist.id, artist.name, artist.artworkUrl))
                    },
                    onPlaylistClick = { playlist ->
                        push(NavTuneScreenRoute.Playlist(playlist.id))
                    },
                )
                NavTuneNavTab.SEARCH -> NavTuneSearchScreen(
                    onBack = { NavTuneModeController.selectTab(NavTuneNavTab.HOME) },
                    onAlbumClick = { album ->
                        push(NavTuneScreenRoute.Album(album.id, album.title, album.artist, album.artworkUrl))
                    },
                    onArtistClick = { artist ->
                        push(NavTuneScreenRoute.Artist(artist.id, artist.name, artist.artworkUrl))
                    },
                    onPlaylistClick = { playlist ->
                        push(NavTuneScreenRoute.Playlist(playlist.id))
                    },
                )
                NavTuneNavTab.LIBRARY -> NavTuneLibraryTabScreen(
                    topHeader = topHeader,
                    onPlaylistClick = { playlist ->
                        push(NavTuneScreenRoute.Playlist(playlist.id))
                    },
                )
                NavTuneNavTab.DOWNLOADS -> NavTuneDownloadsTabScreen(
                    topHeader = topHeader,
                )
                NavTuneNavTab.SETTINGS -> NavTuneFullSettingsScreen(
                    onBack = { NavTuneModeController.selectTab(NavTuneNavTab.HOME) },
                )
            }
        }
    }
}

@Composable
private fun NavTuneHomeContent(
    topHeader: @Composable () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAlbumClick: (NavTuneAlbum) -> Unit,
    onArtistClick: (NavTuneArtist) -> Unit,
    onPlaylistClick: (NavTunePlaylist) -> Unit,
) {
    val feed by NavTuneRepository.homeFeed.collectAsStateWithLifecycle()
    val loading by NavTuneRepository.homeLoading.collectAsStateWithLifecycle()
    val error by NavTuneRepository.homeError.collectAsStateWithLifecycle()
    val selectedChip by NavTuneRepository.selectedChipParams.collectAsStateWithLifecycle()
    val recentlyPlayed by NavTuneRepository.recentlyPlayed.collectAsStateWithLifecycle()
    val likedSongs by NavTuneRepository.likedSongs.collectAsStateWithLifecycle()
    val playlists by NavTuneRepository.playlists.collectAsStateWithLifecycle()
    val localSongs by NavTuneRepository.localSongs.collectAsStateWithLifecycle()
    val authState by AuthRepository.state.collectAsStateWithLifecycle()
    val profileState by ProfileRepository.state.collectAsStateWithLifecycle()
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    val activeProfile = profileState.activeProfile ?: profileState.profiles.firstOrNull()
    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp

    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var selectedLanguage by remember { mutableStateOf<String?>(null) }

    val greeting = remember(authState, activeProfile) {
        val name = activeProfile?.name?.takeIf { it.isNotBlank() }
            ?: (authState as? AuthState.Authenticated)?.email?.substringBefore('@')
            ?: "Listener"
        "Welcome back, $name"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "navtune_top_header") {
            topHeader()
        }

        // Greeting + Search + Settings + Profile bar
        item(key = "navtune_greeting_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = greeting,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if ((authState as? AuthState.Authenticated)?.isAnonymous == true) {
                            "NavTune Guest Mode • Music & Lyrics"
                        } else {
                            "NavTune • High-Resolution Music"
                        },
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 12.5.sp,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .liquidTouch(onClick = onSearchClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search music", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .liquidTouch(onClick = onSettingsClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Music settings", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    if (activeProfile != null) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                        ) {
                            ProfileAvatarContent(
                                profile = activeProfile,
                                avatars = avatars,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }

        // Pan-India & English language filter row
        if (selectedChip == null) {
            item(key = "navtune_language_chips") {
                val languages = listOf(
                    null to "All Languages",
                    "Telugu" to "Telugu",
                    "Hindi" to "Hindi",
                    "Tamil" to "Tamil",
                    "Malayalam" to "Malayalam",
                    "Kannada" to "Kannada",
                    "Punjabi" to "Punjabi",
                    "English" to "English",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    languages.forEach { (langKey, label) ->
                        NavTuneChipPill(
                            label = label,
                            selected = selectedLanguage == langKey,
                            onClick = { selectedLanguage = langKey },
                        )
                    }
                }
            }
        }

        // Mood / activity chips from YouTube Music
        if (feed.chips.isNotEmpty()) {
            item(key = "navtune_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NavTuneChipPill(
                        label = "All",
                        selected = selectedChip == null,
                        onClick = { NavTuneRepository.loadHome(force = true, chipParams = null) },
                    )
                    feed.chips.forEach { chip ->
                        NavTuneChipPill(
                            label = chip.title,
                            selected = selectedChip == chip.params,
                            onClick = { NavTuneRepository.loadHome(force = true, chipParams = chip.params) },
                        )
                    }
                }
            }
        }

        // Quick Library Cards: Liked Songs + Create Playlist
        item(key = "navtune_quick_library") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = {
                        if (likedSongs.isNotEmpty()) {
                            NavTuneRepository.playSongs(likedSongs, 0)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = NavPlayOttColors.BackgroundSecondary,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Liked Songs", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("${likedSongs.size} tracks", color = NavPlayOttColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                }

                Surface(
                    onClick = { showCreatePlaylist = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = NavPlayOttColors.BackgroundSecondary,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = NavPlayOttColors.BrandCyan, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("New Playlist", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("${playlists.size} saved", color = NavPlayOttColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Recently Played / Continue Listening
        if (recentlyPlayed.isNotEmpty()) {
            item(key = "navtune_recently_played") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recently Played",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(recentlyPlayed.take(15), key = { "recent_${it.id}" }) { song ->
                            NavTuneSongCard(
                                song = song,
                                onClick = { NavTuneRepository.playSong(song, recentlyPlayed) },
                            )
                        }
                    }
                }
            }
        }

        // Your Playlists
        if (playlists.isNotEmpty()) {
            item(key = "navtune_user_playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your Playlists",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(playlists, key = { "pl_${it.id}" }) { playlist ->
                            NavTunePlaylistCard(
                                playlist = playlist,
                                onClick = { onPlaylistClick(playlist) },
                            )
                        }
                    }
                }
            }
        }

        // Local Music on Device
        if (localSongs.isNotEmpty()) {
            item(key = "navtune_local_music") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "On This Device",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(localSongs.take(20), key = { "local_${it.id}" }) { song ->
                            NavTuneSongCard(
                                song = song,
                                onClick = { NavTuneRepository.playSong(song, localSongs) },
                            )
                        }
                    }
                }
            }
        }

        // Dynamic YouTube Music shelves
        if (loading && feed.shelves.isEmpty()) {
            item(key = "navtune_loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = NavPlayOttColors.BrandCyan)
                }
            }
        } else if (error != null && feed.shelves.isEmpty()) {
            item(key = "navtune_error") {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = NavPlayOttColors.BackgroundSecondary,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(error ?: "Unable to load music feed", color = Color.White, fontSize = 14.sp)
                        Button(
                            onClick = { NavTuneRepository.loadHome(force = true) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            val displayedShelves = if (selectedChip == null && selectedLanguage != null) {
                feed.shelves.filter { it.title.contains(selectedLanguage!!, ignoreCase = true) }
            } else {
                feed.shelves
            }
            items(displayedShelves, key = { "shelf_${it.title}_${it.items.size}" }) { shelf ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = shelf.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    val shelfSongs = shelf.items.filterIsInstance<NavTuneShelfItem.SongItem>().map { it.song }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shelf.items) { item ->
                            when (item) {
                                is NavTuneShelfItem.SongItem -> NavTuneSongCard(
                                    song = item.song,
                                    onClick = {
                                        val q = if (shelfSongs.isNotEmpty()) shelfSongs else listOf(item.song)
                                        NavTuneRepository.playSong(item.song, q)
                                    },
                                )
                                is NavTuneShelfItem.AlbumItem -> NavTuneAlbumCard(
                                    album = item.album,
                                    onClick = { onAlbumClick(item.album) },
                                )
                                is NavTuneShelfItem.ArtistItem -> NavTuneArtistCard(
                                    artist = item.artist,
                                    onClick = { onArtistClick(item.artist) },
                                )
                                is NavTuneShelfItem.PlaylistItem -> NavTunePlaylistCard(
                                    playlist = item.playlist,
                                    onClick = { onPlaylistClick(item.playlist) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("Create Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        NavTuneRepository.createPlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreatePlaylist = false
                    },
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun NavTuneChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(0.75.dp, if (selected) Color.White else Color.White.copy(alpha = 0.14f)),
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
internal fun NavTuneSongCard(
    song: NavTuneSong,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(NavPlayOttColors.BackgroundSecondary)
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (!song.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = song.artworkUrl.navTuneArtworkAt(480),
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(34.dp))
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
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
}

@Composable
internal fun NavTuneAlbumCard(
    album: NavTuneAlbum,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(NavPlayOttColors.BackgroundSecondary)
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (!album.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = album.artworkUrl.navTuneArtworkAt(480),
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(34.dp))
            }
        }
        Text(album.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist, color = NavPlayOttColors.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun NavTuneArtistCard(
    artist: NavTuneArtist,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(118.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(110.dp)
                .clip(CircleShape)
                .background(NavPlayOttColors.BackgroundSecondary)
                .border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (!artist.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artist.artworkUrl.navTuneArtworkAt(480),
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(32.dp))
            }
        }
        Text(artist.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun NavTunePlaylistCard(
    playlist: NavTunePlaylist,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(NavPlayOttColors.BackgroundSecondary)
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (!playlist.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = playlist.artworkUrl.navTuneArtworkAt(480),
                    contentDescription = playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = NavPlayOttColors.BrandCyan, modifier = Modifier.size(34.dp))
            }
        }
        Text(playlist.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = playlist.subtitle ?: "${playlist.songs.size} songs",
            color = NavPlayOttColors.TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
