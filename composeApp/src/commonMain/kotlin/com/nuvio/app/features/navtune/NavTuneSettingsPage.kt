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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.ui.LocalNuvioBottomNavigationOverlayPadding
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.settings.IosSettingsHeroHeader

@Composable
internal fun NavTuneFullSettingsScreen(
    onBack: () -> Unit,
) {
    PlatformBackHandler(enabled = true, onBack = onBack)
    val bottomPadding = LocalNuvioBottomNavigationOverlayPadding.current + 96.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavPlayOttColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text("NavTune Settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            navTuneSettingsContent(isTablet = false)
        }
    }
}

internal fun LazyListScope.navTuneSettingsContent(
    isTablet: Boolean,
) {
    item(key = "navtune_settings_hero") {
        IosSettingsHeroHeader(
            title = "NavTune Music",
            subtitle = "Audio quality, equalizer, crossfade, lyrics preferences, optional YouTube Music connection, and offline music storage.",
            icon = Icons.Rounded.MusicNote,
            iconColor = Color(0xFF38BDF8),
            isTablet = isTablet,
        )
    }

    item(key = "navtune_settings_body") {
        NavTuneSettingsBody()
    }
}

@Composable
private fun NavTuneSettingsBody() {
    val settings by NavTuneRepository.settings.collectAsStateWithLifecycle()
    val ytMusicAccount by NavTuneRepository.ytMusicAccount.collectAsStateWithLifecycle()
    val authState by AuthRepository.state.collectAsStateWithLifecycle()
    val downloads by NavTuneRepository.downloads.collectAsStateWithLifecycle()

    var showYtMusicSheet by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var showStreamQualityMenu by remember { mutableStateOf(false) }
    var showDownloadQualityMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Playback & Audio Quality
        NavTuneSettingsCard(title = "Playback & Audio") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Streaming Quality", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Preferred bitrate when streaming music", color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp)
                }
                Box {
                    NavTuneValuePill(settings.streamingQuality.label) { showStreamQualityMenu = true }
                    DropdownMenu(expanded = showStreamQualityMenu, onDismissRequest = { showStreamQualityMenu = false }) {
                        NavTuneAudioQuality.entries.forEach { q ->
                            DropdownMenuItem(
                                text = { Text(q.label) },
                                onClick = {
                                    showStreamQualityMenu = false
                                    NavTuneRepository.updateSettings { it.copy(streamingQuality = q) }
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Download Quality", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Bitrate used for offline music downloads", color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp)
                }
                Box {
                    NavTuneValuePill(settings.downloadQuality.label) { showDownloadQualityMenu = true }
                    DropdownMenu(expanded = showDownloadQualityMenu, onDismissRequest = { showDownloadQualityMenu = false }) {
                        NavTuneAudioQuality.entries.forEach { q ->
                            DropdownMenuItem(
                                text = { Text(q.label) },
                                onClick = {
                                    showDownloadQualityMenu = false
                                    NavTuneRepository.updateSettings { it.copy(downloadQuality = q) }
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NavTuneSwitchRow(
                title = "Gapless Playback",
                subtitle = "Play album tracks back-to-back without pauses",
                checked = settings.gaplessPlayback,
                onCheckedChange = { v -> NavTuneRepository.updateSettings { it.copy(gaplessPlayback = v) } },
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NavTuneSwitchRow(
                title = "Skip Silence",
                subtitle = "Automatically trim quiet gaps in tracks",
                checked = settings.skipSilence,
                onCheckedChange = { v -> NavTuneRepository.updateSettings { it.copy(skipSilence = v) } },
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NavTuneSwitchRow(
                title = "Volume Normalization",
                subtitle = "Keep perceived loudness consistent across tracks",
                checked = settings.volumeNormalization,
                onCheckedChange = { v -> NavTuneRepository.updateSettings { it.copy(volumeNormalization = v) } },
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Crossfade", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("${settings.crossfadeSeconds}s", color = NavPlayOttColors.TextMuted, fontSize = 13.sp)
                }
                Slider(
                    value = settings.crossfadeSeconds.toFloat(),
                    onValueChange = { v -> NavTuneRepository.updateSettings { it.copy(crossfadeSeconds = v.toInt()) } },
                    valueRange = 0f..12f,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showEqualizerDialog = true }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("5-Band Equalizer", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (settings.equalizerEnabled) "Active" else "Off", color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp)
                }
                NavTuneValuePill("Configure") { showEqualizerDialog = true }
            }
        }

        // Lyrics
        NavTuneSettingsCard(title = "Lyrics") {
            NavTuneSwitchRow(
                title = "Auto-scroll Synced Lyrics",
                subtitle = "Automatically follow the active lyric line during playback",
                checked = settings.lyricsAutoScroll,
                onCheckedChange = { v -> NavTuneRepository.updateSettings { it.copy(lyricsAutoScroll = v) } },
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NavTuneSwitchRow(
                title = "Lyrics Animations",
                subtitle = "Smooth transitions between active lyric lines",
                checked = settings.lyricsAnimationEnabled,
                onCheckedChange = { v -> NavTuneRepository.updateSettings { it.copy(lyricsAnimationEnabled = v) } },
            )
        }

        // Accounts (Unified NavPlay + Optional YT Music)
        NavTuneSettingsCard(title = "Music Accounts") {
            val scope = rememberCoroutineScope()
            val uriHandler = LocalUriHandler.current
            var googleError by remember { mutableStateOf<String?>(null) }
            val isGuestOrSignedOut = authState !is AuthState.Authenticated ||
                (authState as? AuthState.Authenticated)?.isAnonymous == true
            val navPlayStatus = when (val st = authState) {
                is AuthState.Authenticated -> if (st.isAnonymous) "Guest Mode (Local Profile)" else (st.email ?: "Signed in with Google")
                else -> "Not signed in"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NavPlay Identity", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(navPlayStatus, color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp)
                }
                if (isGuestOrSignedOut) {
                    Button(
                        onClick = {
                            googleError = null
                            scope.launch {
                                AuthRepository.getGoogleSignInUrl()
                                    .onSuccess { url ->
                                        runCatching { uriHandler.openUri(url) }
                                            .onFailure { err -> googleError = err.message ?: "Unable to open browser." }
                                    }
                                    .onFailure { err ->
                                        googleError = err.message ?: "Google Sign-In unavailable."
                                    }
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    ) {
                        Text("Google Sign-In", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (googleError != null) {
                Text(googleError!!, color = Color(0xFFEF4444), fontSize = 12.sp)
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("YouTube Music (Optional)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (ytMusicAccount.isConnected) {
                            "Connected (${ytMusicAccount.accountName ?: "YouTube Music"})"
                        } else {
                            "Optional music-service connection for personalized YT Music shelves"
                        },
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 12.5.sp,
                    )
                }
                if (ytMusicAccount.isConnected) {
                    Button(
                        onClick = { NavTuneRepository.disconnectYtMusic() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.2f), contentColor = Color(0xFFEF4444)),
                    ) {
                        Text("Disconnect", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = { showYtMusicSheet = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    ) {
                        Text("Connect", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Storage & Local Library
        NavTuneSettingsCard(title = "Storage & Local Music") {
            val completedCount = downloads.count { it.status == NavTuneDownloadStatus.COMPLETED }
            Text("Downloaded Songs: $completedCount", color = Color.White, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { NavTuneRepository.refreshLocalAudio() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                ) {
                    Text("Scan Local Audio", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { NavTunePlatform.clearCache() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f), contentColor = Color.White),
                ) {
                    Text("Clear Stream Cache", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Your Data (BitChord-style history & reset controls)
        NavTuneSettingsCard(title = "Your Data") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { NavTuneRepository.clearSearchHistory() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f), contentColor = Color.White),
                ) {
                    Text("Clear Search History", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { NavTuneRepository.updateSettings { NavTuneSettings() } },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f), contentColor = Color.White),
                ) {
                    Text("Reset Music Settings", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showYtMusicSheet) {
        YtMusicConnectSheet(
            onConnected = {
                showYtMusicSheet = false
                NavTuneRepository.loadHome(force = true)
            },
            onDismiss = { showYtMusicSheet = false },
        )
    }
    if (showEqualizerDialog) {
        NavTuneEqualizerDialog(settings = settings, onDismiss = { showEqualizerDialog = false })
    }
}

@Composable
private fun NavTuneSettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NavPlayOttColors.BackgroundSecondary)
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, color = NavPlayOttColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        content()
    }
}

@Composable
private fun NavTuneSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NavPlayOttColors.TextMuted, fontSize = 12.5.sp)
        }
        LiquidGlassToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun NavTuneValuePill(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
