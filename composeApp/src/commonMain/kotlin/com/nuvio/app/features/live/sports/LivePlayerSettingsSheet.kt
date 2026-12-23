package com.nuvio.app.features.live.sports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.ui.glass.liquidTouch
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.player.AudioTrack
import com.nuvio.app.features.player.PlayerMediaInfo
import com.nuvio.app.features.player.PlayerPlaybackSnapshot
import com.nuvio.app.features.player.PlayerResizeMode
import com.nuvio.app.features.player.SubtitleTrack
import com.nuvio.app.features.player.VideoQualityOption

@Composable
internal fun LivePlayerSettingsSheet(
    channel: SportsChannel,
    snapshot: PlayerPlaybackSnapshot,
    mediaInfo: PlayerMediaInfo,
    audioTracks: List<AudioTrack>,
    subtitleTracks: List<SubtitleTrack>,
    videoQualities: List<VideoQualityOption>,
    isAutoQuality: Boolean,
    resizeMode: PlayerResizeMode,
    isLandscapeLocked: Boolean,
    networkCondition: NetworkCondition,
    canEnterPip: Boolean,
    onSelectAudioTrack: (Int) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onSelectVideoQuality: (String?) -> Unit,
    onSelectResizeMode: (PlayerResizeMode) -> Unit,
    onToggleLandscapeLock: () -> Unit,
    onEnterPip: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(360.dp)
            .fillMaxHeight()
            .background(Color(0xEB0B0D14))
            .border(0.75.dp, NavPlayOttColors.BorderStrong, RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live TV Settings",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = channel.name,
                    color = NavPlayOttColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .liquidTouch(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Settings",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            // 1. Audio Tracks (when available)
            if (audioTracks.isNotEmpty()) {
                item(key = "audio_tracks") {
                    SettingsSectionCard(title = "Audio Tracks", icon = Icons.Rounded.AudioFile) {
                        audioTracks.forEach { track ->
                            SettingsOptionRow(
                                label = track.label.ifBlank { "Track ${track.index + 1}" },
                                subtitle = track.language?.uppercase(),
                                selected = track.isSelected,
                                onClick = { onSelectAudioTrack(track.index) },
                            )
                        }
                    }
                }
            }

            // 2. Subtitle Tracks (when available)
            if (subtitleTracks.isNotEmpty()) {
                item(key = "subtitle_tracks") {
                    SettingsSectionCard(title = "Subtitles", icon = Icons.Rounded.Subtitles) {
                        val anySelected = subtitleTracks.any { it.isSelected }
                        SettingsOptionRow(
                            label = "Off",
                            subtitle = null,
                            selected = !anySelected,
                            onClick = { onSelectSubtitleTrack(-1) },
                        )
                        subtitleTracks.forEach { track ->
                            SettingsOptionRow(
                                label = track.label.ifBlank { "Subtitle ${track.index + 1}" },
                                subtitle = track.language?.uppercase(),
                                selected = track.isSelected,
                                onClick = { onSelectSubtitleTrack(track.index) },
                            )
                        }
                    }
                }
            }

            // 3. Video Quality (when multiple variants exist)
            if (videoQualities.isNotEmpty()) {
                item(key = "video_quality") {
                    SettingsSectionCard(title = "Video Quality", icon = Icons.Rounded.HighQuality) {
                        SettingsOptionRow(
                            label = "Auto (Adaptive)",
                            subtitle = if (snapshot.videoHeight > 0) "${snapshot.videoWidth}x${snapshot.videoHeight}" else null,
                            selected = isAutoQuality,
                            onClick = { onSelectVideoQuality(null) },
                        )
                        videoQualities.forEach { option ->
                            SettingsOptionRow(
                                label = option.label,
                                subtitle = null,
                                selected = !isAutoQuality && option.isSelected,
                                onClick = { onSelectVideoQuality(option.id) },
                            )
                        }
                    }
                }
            }

            // 4. Fullscreen & Display Mode
            item(key = "display_mode") {
                SettingsSectionCard(title = "Fullscreen Mode", icon = Icons.Rounded.AspectRatio) {
                    PlayerResizeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            PlayerResizeMode.Fit -> "Fit (Original Aspect)"
                            PlayerResizeMode.Fill -> "Fill Screen"
                            PlayerResizeMode.Zoom -> "Zoom Crop"
                        }
                        SettingsOptionRow(
                            label = label,
                            subtitle = null,
                            selected = resizeMode == mode,
                            onClick = { onSelectResizeMode(mode) },
                        )
                    }
                }
            }

            // 5. Screen Orientation & Picture-in-Picture
            item(key = "orientation_pip") {
                SettingsSectionCard(title = "Orientation & Window", icon = Icons.Rounded.ScreenRotation) {
                    SettingsOptionRow(
                        label = if (isLandscapeLocked) "Landscape Lock: On" else "Landscape Lock: Sensor",
                        subtitle = if (isLandscapeLocked) "Locked to landscape playback" else "Follows device orientation",
                        selected = isLandscapeLocked,
                        onClick = onToggleLandscapeLock,
                    )
                    if (canEnterPip) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NavPlayOttColors.BrandBlue.copy(alpha = 0.16f))
                                .border(0.75.dp, NavPlayOttColors.BrandCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onEnterPip)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = null,
                                tint = NavPlayOttColors.BrandCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Enter Picture-in-Picture",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // 6. Playback Diagnostics & Network Status
            item(key = "diagnostics") {
                SettingsSectionCard(title = "Playback Diagnostics", icon = Icons.Rounded.Info) {
                    DiagnosticRow("Engine", "Media3 ExoPlayer")
                    DiagnosticRow("Stream Type", channel.streamTypeHint?.uppercase() ?: "Adaptive")
                    DiagnosticRow(
                        "Resolution",
                        if (snapshot.videoWidth > 0 && snapshot.videoHeight > 0) {
                            "${snapshot.videoWidth} x ${snapshot.videoHeight}"
                        } else {
                            "Detecting..."
                        },
                    )
                    DiagnosticRow(
                        "Playback State",
                        when {
                            snapshot.isLoading -> "Buffering"
                            snapshot.isPlaying -> "Playing Live"
                            snapshot.isEnded -> "Ended"
                            else -> "Paused"
                        },
                    )
                    DiagnosticRow(
                        "DRM Protection",
                        if (channel.authConfig.hasClearKey) "ClearKey (Authorized)" else "None",
                    )
                    mediaInfo.videoCodec?.takeIf { it.isNotBlank() }?.let { codec ->
                        DiagnosticRow("Video Codec", codec)
                    }
                    mediaInfo.audioCodec?.takeIf { it.isNotBlank() }?.let { codec ->
                        DiagnosticRow("Audio Codec", codec)
                    }
                }
            }

            item(key = "network_status") {
                SettingsSectionCard(title = "Network Status", icon = Icons.Rounded.Wifi) {
                    val statusLabel = when (networkCondition) {
                        NetworkCondition.Online -> "Connected"
                        NetworkCondition.Checking -> "Checking..."
                        NetworkCondition.NoInternet -> "No Internet"
                        NetworkCondition.ServersUnreachable -> "Servers Unreachable"
                        NetworkCondition.Unknown -> "Active"
                    }
                    DiagnosticRow("Connection", statusLabel)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.6.dp, NavPlayOttColors.BorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NavPlayOttColors.BrandCyan,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        content()
    }
}

@Composable
private fun SettingsOptionRow(
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) NavPlayOttColors.BrandBlue.copy(alpha = 0.20f)
                else Color.White.copy(alpha = 0.04f),
            )
            .border(
                width = if (selected) 0.9.dp else 0.5.dp,
                color = if (selected) NavPlayOttColors.BrandCyan.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 11.sp,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = NavPlayOttColors.BrandCyan,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = NavPlayOttColors.TextSecondary,
            fontSize = 12.sp,
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
