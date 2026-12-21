package com.nuvio.app.features.navtune

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import com.nuvio.app.core.ui.ott.NavPlayOttColors

@Composable
internal fun NavTuneFullPlayerOverlay() {
    val open by NavTuneRepository.fullPlayerOpen.collectAsStateWithLifecycle()
    val playerState by NavTuneRepository.playerState.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = open && playerState.currentSong != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        val song = playerState.currentSong ?: return@AnimatedVisibility
        NavTuneFullPlayerContent(
            song = song,
            playerState = playerState,
            onClose = { NavTuneRepository.closeFullPlayer() },
        )
    }
}

@Composable
private fun NavTuneFullPlayerContent(
    song: NavTuneSong,
    playerState: NavTunePlayerState,
    onClose: () -> Unit,
) {
    PlatformBackHandler(enabled = true, onBack = onClose)

    val likedSongs by NavTuneRepository.likedSongs.collectAsStateWithLifecycle()
    val playlists by NavTuneRepository.playlists.collectAsStateWithLifecycle()
    val settings by NavTuneRepository.settings.collectAsStateWithLifecycle()
    val downloads by NavTuneRepository.downloads.collectAsStateWithLifecycle()
    val lyrics by NavTuneRepository.lyrics.collectAsStateWithLifecycle()
    val lyricsLoading by NavTuneRepository.lyricsLoading.collectAsStateWithLifecycle()
    val lyricsError by NavTuneRepository.lyricsError.collectAsStateWithLifecycle()

    val isLiked = likedSongs.any { it.id == song.id }
    val downloadItem = downloads.firstOrNull { it.song.id == song.id }
    val isDownloaded = downloadItem?.status == NavTuneDownloadStatus.COMPLETED

    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var videoMode by remember(song.id) { mutableStateOf(false) }
    var videoFillScreen by remember { mutableStateOf(true) }
    var artworkModel by remember(song.id, song.artworkUrl) {
        mutableStateOf(song.artworkUrl.navTuneArtworkAt(1200))
    }

    val dynamicAccent = remember(song.id) {
        val palette = listOf(
            Color(0xFF1D4ED8),
            Color(0xFF7C3AED),
            Color(0xFF0E7490),
            Color(0xFFBE185D),
            Color(0xFF047857),
        )
        palette[(song.id.hashCode().let { if (it < 0) -it else it }) % palette.size]
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        dynamicAccent.copy(alpha = 0.42f),
                        Color(0xFF0A0D16),
                        Color(0xFF05060A),
                    ),
                ),
            ),
    ) {
        // Full-screen Fit / Fill synced Music Video background when Video mode is enabled
        if (videoMode && !song.isLocal) {
            NavTuneVideoSurface(
                videoId = song.id,
                isPlaying = playerState.isPlaying,
                audioPositionMs = playerState.positionMs,
                fillScreen = videoFillScreen,
                modifier = Modifier.fillMaxSize(),
                onVideoUnavailable = { videoMode = false },
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.48f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.76f),
                            ),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar with Song / Video switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                if (!song.isLocal) {
                    val pillShape = CircleShape
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), pillShape)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        listOf(false to "Song", true to "Video").forEach { (isVid, label) ->
                            val selected = videoMode == isVid
                            Text(
                                text = label,
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .clickable {
                                        videoMode = isVid
                                        if (isVid) {
                                            showLyrics = false
                                            showQueue = false
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 5.dp),
                            )
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("NAVTUNE PLAYER", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Speaker, contentDescription = null, tint = NavPlayOttColors.BrandCyan, modifier = Modifier.size(13.dp))
                            Text(playerState.outputDeviceLabel, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (videoMode && !song.isLocal) {
                        IconButton(onClick = { videoFillScreen = !videoFillScreen }) {
                            Icon(
                                Icons.Rounded.AspectRatio,
                                contentDescription = if (videoFillScreen) "Fit video" else "Fill video",
                                tint = Color.White,
                            )
                        }
                    }
                    IconButton(onClick = { showAddToPlaylist = true }) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = Color.White)
                    }
                }
            }

            // Center: HD/4K Artwork OR Synced Lyrics OR Queue (transparent spacer in Video mode)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    showQueue -> NavTuneQueuePane(
                        queue = playerState.queue,
                        currentIndex = playerState.currentIndex,
                        onSelectIndex = { idx -> NavTuneRepository.playSongs(playerState.queue, idx) },
                        onRemoveIndex = { idx -> NavTuneRepository.removeFromQueue(idx) },
                    )
                    showLyrics -> NavTuneLyricsPane(
                        lyrics = lyrics,
                        loading = lyricsLoading,
                        error = lyricsError,
                        positionMs = playerState.positionMs,
                        autoScroll = settings.lyricsAutoScroll,
                        onSeek = { ms -> NavTuneRepository.seekTo(ms) },
                        onRetry = { NavTuneRepository.loadLyricsForSong(song) },
                    )
                    videoMode && !song.isLocal -> Spacer(Modifier.fillMaxSize())
                    else -> Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(0.9.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!artworkModel.isNullOrBlank()) {
                            AsyncImage(
                                model = artworkModel,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                onError = {
                                    if (artworkModel != song.artworkUrl) {
                                        artworkModel = song.artworkUrl
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(72.dp))
                        }
                    }
                }
            }

            // Song title, artist, favorite & download
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(song.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { NavTuneRepository.toggleLikeSong(song) }) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isLiked) Color(0xFFEC4899) else Color.White,
                            )
                        }
                        if (!song.isLocal) {
                            IconButton(
                                onClick = {
                                    if (!isDownloaded) NavTuneRepository.downloadSong(song)
                                },
                            ) {
                                Icon(
                                    imageVector = if (isDownloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                                    contentDescription = "Download",
                                    tint = if (isDownloaded) NavPlayOttColors.BrandCyan else Color.White,
                                )
                            }
                        }
                    }
                }

                // Seekbar + time labels
                val dur = playerState.durationMs.coerceAtLeast(1L)
                var draggingPos by remember(song.id) { mutableStateOf<Float?>(null) }
                val sliderPos = draggingPos ?: playerState.positionMs.toFloat().coerceIn(0f, dur.toFloat())
                Column {
                    Slider(
                        value = sliderPos,
                        onValueChange = { draggingPos = it },
                        onValueChangeFinished = {
                            draggingPos?.let { NavTuneRepository.seekTo(it.toLong()) }
                            draggingPos = null
                        },
                        valueRange = 0f..dur.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatTimeMs(sliderPos.toLong()), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        val remaining = (dur - sliderPos.toLong()).coerceAtLeast(0L)
                        Text("-${formatTimeMs(remaining)}", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                }

                // Main transport controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { NavTuneRepository.toggleShuffle() }) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playerState.shuffleEnabled) NavPlayOttColors.BrandCyan else Color.White.copy(alpha = 0.65f),
                        )
                    }
                    IconButton(onClick = { NavTuneRepository.skipPrevious() }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { NavTuneRepository.togglePlayPause() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playerState.isBuffering) {
                            CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                        } else {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or Pause",
                                tint = Color.Black,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    IconButton(onClick = { NavTuneRepository.skipNext() }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    IconButton(onClick = { NavTuneRepository.cycleRepeatMode() }) {
                        Icon(
                            imageVector = if (playerState.repeatMode == NavTuneRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat",
                            tint = if (playerState.repeatMode != NavTuneRepeatMode.OFF) NavPlayOttColors.BrandCyan else Color.White.copy(alpha = 0.65f),
                        )
                    }
                }

                // Bottom utility bar: Lyrics, Queue, Speed, Equalizer, Sleep Timer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        showLyrics = !showLyrics
                        if (showLyrics) showQueue = false
                    }) {
                        Icon(Icons.Rounded.Lyrics, contentDescription = "Lyrics", tint = if (showLyrics) NavPlayOttColors.BrandCyan else Color.White)
                    }
                    IconButton(onClick = {
                        showQueue = !showQueue
                        if (showQueue) showLyrics = false
                    }) {
                        Icon(Icons.Rounded.QueueMusic, contentDescription = "Queue", tint = if (showQueue) NavPlayOttColors.BrandCyan else Color.White)
                    }
                    IconButton(onClick = { showSpeedDialog = true }) {
                        Icon(Icons.Rounded.Speed, contentDescription = "Playback speed", tint = if (settings.playbackSpeed != 1f) NavPlayOttColors.BrandCyan else Color.White)
                    }
                    IconButton(onClick = { showEqualizer = true }) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = "Equalizer", tint = if (settings.equalizerEnabled) NavPlayOttColors.BrandCyan else Color.White)
                    }
                    IconButton(onClick = { showSleepTimer = true }) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = "Sleep timer", tint = if (playerState.sleepTimerRemainingMs != null) NavPlayOttColors.BrandCyan else Color.White)
                    }
                }

                playerState.errorMessage?.let { err ->
                    Text(err, color = Color(0xFFEF4444), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (showEqualizer) {
        NavTuneEqualizerDialog(settings = settings, onDismiss = { showEqualizer = false })
    }
    if (showSleepTimer) {
        NavTuneSleepTimerDialog(
            remainingMs = playerState.sleepTimerRemainingMs,
            onDismiss = { showSleepTimer = false },
        )
    }
    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Playback Speed & Quality") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Speed: ${((settings.playbackSpeed * 100).toInt() / 100f)}x", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                            Surface(
                                onClick = { NavTuneRepository.updateSettings { it.copy(playbackSpeed = spd) } },
                                shape = CircleShape,
                                color = if (settings.playbackSpeed == spd) Color.White else Color.White.copy(alpha = 0.08f),
                            ) {
                                Text(
                                    "${spd}x",
                                    color = if (settings.playbackSpeed == spd) Color.Black else Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                    }
                    Text("Streaming Quality", fontWeight = FontWeight.SemiBold)
                    NavTuneAudioQuality.entries.forEach { q ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                NavTuneRepository.updateSettings { it.copy(streamingQuality = q) }
                            }.padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(q.label)
                            if (settings.streamingQuality == q) Icon(Icons.Rounded.Check, contentDescription = null)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("Done") } },
        )
    }
    if (showAddToPlaylist) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylist = false },
            title = { Text("Add to Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (playlists.isEmpty()) {
                        Text("No playlists yet. Create one now.")
                    } else {
                        playlists.forEach { pl ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    NavTuneRepository.addSongToPlaylist(pl.id, song)
                                    showAddToPlaylist = false
                                }.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(pl.title, fontWeight = FontWeight.SemiBold)
                                Text("${pl.songs.size} songs", fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    NavTuneRepository.createPlaylist("Quick Mix", listOf(song))
                    showAddToPlaylist = false
                }) { Text("New Playlist") }
            },
            dismissButton = { TextButton(onClick = { showAddToPlaylist = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NavTuneLyricsPane(
    lyrics: NavTuneLyrics?,
    loading: Boolean,
    error: String?,
    positionMs: Long,
    autoScroll: Boolean,
    onSeek: (Long) -> Unit,
    onRetry: () -> Unit,
) {
    val listState = rememberLazyListState()

    if (loading) {
        CircularProgressIndicator(color = NavPlayOttColors.BrandCyan)
        return
    }
    if (lyrics == null || lyrics.lines.isEmpty()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(error ?: "No lyrics available for this track", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
            TextButton(onClick = onRetry) { Text("Retry Lyrics", color = NavPlayOttColors.BrandCyan) }
        }
        return
    }

    val activeIndex = remember(lyrics, positionMs) {
        if (!lyrics.isSynced) -1
        else lyrics.lines.indexOfLast { it.timeMs <= positionMs }
    }

    LaunchedEffect(activeIndex, autoScroll) {
        if (autoScroll && activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Text("Lyrics • ${lyrics.provider}", color = Color.White.copy(alpha = 0.55f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            itemsIndexed(lyrics.lines) { index, line ->
                val isCurrent = index == activeIndex
                Text(
                    text = line.text,
                    color = if (isCurrent || !lyrics.isSynced) Color.White else Color.White.copy(alpha = 0.42f),
                    fontSize = if (isCurrent) 20.sp else 16.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = lyrics.isSynced) { onSeek(line.timeMs) },
                )
            }
        }
    }
}

@Composable
private fun NavTuneQueuePane(
    queue: List<NavTuneSong>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(14.dp),
    ) {
        Text("Up Next (${queue.size})", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(queue, key = { i, s -> "q_${i}_${s.id}" }) { index, song ->
                val isCurrent = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isCurrent) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                        .clickable { onSelectIndex(index) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            song.title,
                            color = if (isCurrent) NavPlayOttColors.BrandCyan else Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(song.artist, color = NavPlayOttColors.TextMuted, fontSize = 12.sp, maxLines = 1)
                    }
                    if (!isCurrent) {
                        IconButton(onClick = { onRemoveIndex(index) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = NavPlayOttColors.TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavTuneEqualizerDialog(
    settings: NavTuneSettings,
    onDismiss: () -> Unit,
) {
    val bands = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Equalizer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enable Equalizer", fontWeight = FontWeight.SemiBold)
                    LiquidGlassToggle(
                        checked = settings.equalizerEnabled,
                        onCheckedChange = { enabled ->
                            NavTuneRepository.updateSettings { it.copy(equalizerEnabled = enabled) }
                        },
                    )
                }
                bands.forEachIndexed { idx, label ->
                    val db = settings.equalizerBandsDb.getOrElse(idx) { 0 }
                    Column {
                        Text("$label: ${if (db > 0) "+$db" else "$db"} dB", fontSize = 12.sp)
                        Slider(
                            value = db.toFloat(),
                            onValueChange = { v ->
                                val updated = settings.equalizerBandsDb.toMutableList()
                                while (updated.size < 5) updated.add(0)
                                updated[idx] = v.toInt()
                                NavTuneRepository.updateSettings { it.copy(equalizerBandsDb = updated) }
                            },
                            valueRange = -12f..12f,
                            enabled = settings.equalizerEnabled,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun NavTuneSleepTimerDialog(
    remainingMs: Long?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep Timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (remainingMs != null) {
                    Text("Remaining: ${formatTimeMs(remainingMs)}", fontWeight = FontWeight.SemiBold)
                }
                listOf(10, 15, 30, 45, 60).forEach { mins ->
                    TextButton(
                        onClick = {
                            NavTuneRepository.setSleepTimerMinutes(mins)
                            onDismiss()
                        },
                    ) { Text("$mins minutes") }
                }
                if (remainingMs != null) {
                    TextButton(
                        onClick = {
                            NavTuneRepository.setSleepTimerMinutes(null)
                            onDismiss()
                        },
                    ) { Text("Turn Off Timer", color = Color(0xFFEF4444)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
