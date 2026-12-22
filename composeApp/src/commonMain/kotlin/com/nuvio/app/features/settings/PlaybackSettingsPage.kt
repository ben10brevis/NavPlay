package com.nuvio.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.player.StyledSubtitleText
import com.nuvio.app.features.player.SubtitleLanguageOption
import com.nuvio.app.features.player.languageLabelForCode
import com.nuvio.app.features.streams.StreamAutoPlayQuality
import com.nuvio.app.isDesktopPlatform
import com.nuvio.app.isIos
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.playbackSettingsContent(
    isTablet: Boolean,
    page: SettingsPage,
    onPageChange: (SettingsPage) -> Unit,
) {
    if (page == SettingsPage.Playback) {
        item(key = "playback_ios_hero") {
            IosSettingsHeroHeader(
                title = "Playback",
                subtitle = "Configure player engine, stream selection, Up Next, intro skipping, audio, subtitles, video, and buffering.",
                icon = Icons.Rounded.PlayArrow,
                iconColor = Color(0xFFFF9F0A),
                isTablet = isTablet,
            )
        }
    }

    item(key = "playback_page_${page.name}") {
        val settings by remember {
            PlayerSettingsRepository.ensureLoaded()
            PlayerSettingsRepository.uiState
        }.collectAsStateWithLifecycle()
        when (page) {
            SettingsPage.Playback -> {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    PlaybackStreamingQualitySection(settings = settings)
                    val sections = visiblePlaybackSections(
                        ios = isIos,
                        engine = settings.androidPlaybackEngine,
                        p2pVisible = P2pSettingsRepository.isVisible,
                        desktop = isDesktopPlatform,
                    )
                    SettingsSection(
                        title = "Player & Playback",
                        isTablet = isTablet,
                        footer = "Changes apply immediately to your next playback session across all profiles.",
                    ) {
                        SettingsGroup(isTablet = isTablet) {
                            sections.forEachIndexed { index, section ->
                                if (index > 0) SettingsGroupDivider(isTablet = isTablet)
                                val badgeColor = when (section.page) {
                                    SettingsPage.PlaybackPlayer -> Color(0xFFFF9F0A)
                                    SettingsPage.PlaybackStreamSelection -> Color(0xFF14B8A6)
                                    SettingsPage.PlaybackUpNext -> Color(0xFF3B82F6)
                                    SettingsPage.PlaybackSkipSegments -> Color(0xFF8B5CF6)
                                    SettingsPage.PlaybackInterface -> Color(0xFF6366F1)
                                    SettingsPage.PlaybackAudio -> Color(0xFF30D158)
                                    SettingsPage.PlaybackSubtitles -> Color(0xFFF59E0B)
                                    SettingsPage.PlaybackVideo -> Color(0xFF0EA5E9)
                                    SettingsPage.PlaybackBuffer -> Color(0xFF64748B)
                                    SettingsPage.PlaybackP2p -> Color(0xFFEC4899)
                                    else -> Color(0xFFFF9F0A)
                                }
                                val liveValue = when (section.page) {
                                    SettingsPage.PlaybackPlayer -> when {
                                        settings.externalPlayerEnabled -> "External"
                                        settings.androidPlaybackEngine == AndroidPlaybackEngine.Libmpv -> "libmpv"
                                        else -> "ExoPlayer"
                                    }
                                    SettingsPage.PlaybackAudio -> when (settings.preferredAudioLanguage) {
                                        AudioLanguageOption.DEFAULT -> "Default"
                                        AudioLanguageOption.DEVICE -> "Device"
                                        AudioLanguageOption.ORIGINAL -> "Original"
                                        else -> languageLabelForCode(settings.preferredAudioLanguage)
                                    }
                                    SettingsPage.PlaybackSubtitles -> when (settings.preferredSubtitleLanguage) {
                                        SubtitleLanguageOption.NONE -> "Off"
                                        SubtitleLanguageOption.DEVICE -> "Device"
                                        SubtitleLanguageOption.FORCED -> "Forced"
                                        else -> languageLabelForCode(settings.preferredSubtitleLanguage)
                                    }
                                    else -> null
                                }
                                SettingsNavigationRow(
                                    title = stringResource(section.page.titleRes),
                                    description = stringResource(section.descriptionRes),
                                    value = liveValue,
                                    icon = section.page.icon,
                                    iconColor = badgeColor,
                                    isTablet = isTablet,
                                    onClick = { onPageChange(section.page) },
                                )
                            }
                        }
                    }
                }
            }
            SettingsPage.PlaybackPlayer -> PlaybackPlayerSettings(isTablet, settings)
            SettingsPage.PlaybackStreamSelection -> PlaybackStreamSettings(isTablet, settings)
            SettingsPage.PlaybackUpNext -> PlaybackUpNextSettings(isTablet, settings)
            SettingsPage.PlaybackSkipSegments -> PlaybackSkipSettings(isTablet, settings)
            SettingsPage.PlaybackInterface -> PlaybackInterfaceSettings(isTablet, settings)
            SettingsPage.PlaybackAudio -> PlaybackAudioSettings(isTablet, settings)
            SettingsPage.PlaybackSubtitles -> PlaybackSubtitleSettings(isTablet, settings)
            SettingsPage.PlaybackVideo -> PlaybackVideoSettings(isTablet, settings)
            SettingsPage.PlaybackBuffer -> if (!isIos) PlaybackBufferSettings(isTablet, settings)
            SettingsPage.PlaybackP2p -> if (P2pSettingsRepository.isVisible) PlaybackP2pSettings(isTablet)
            else -> Unit
        }
    }
}

@Composable
private fun PlaybackStreamingQualitySection(
    settings: PlayerSettingsUiState,
) {
    var showQualityMenu by remember { mutableStateOf(false) }
    val bufferPresetsMb = remember { listOf(25, 50, 75, 100) }
    val currentBufferMb = settings.targetBufferSizeMb.coerceAtLeast(25)
    val bufferProgress = (currentBufferMb / 100f).coerceIn(0.15f, 1f)
    val hwAccelEnabled = settings.decoderPriority > 0 || settings.androidLibmpvHardwareDecodingEnabled
    val audioPassthroughEnabled = !settings.downmixEnabled

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Live preview card matching Image 4
        val previewShape = RoundedCornerShape(18.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(previewShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF151921), Color(0xFF0E1117)),
                    ),
                )
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), previewShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1A2230), Color(0xFF131922)),
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                StyledSubtitleText(
                    text = "\"I'm going to make him an offer\nhe can't refuse.\"",
                    style = settings.subtitleStyle,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Buffer",
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(bufferProgress)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                    Text(
                        text = "$currentBufferMb MB",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Seek ±10s",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        Text(
            text = "Streaming & Quality",
            color = NavPlayOttColors.TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        // Default stream quality
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Default stream quality",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Preferred video resolution when playback begins",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
            Box {
                Surface(
                    onClick = { showQualityMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (settings.streamAutoPlayPreferredQuality == StreamAutoPlayQuality.AUTO) {
                                "Auto"
                            } else {
                                settings.streamAutoPlayPreferredQuality.label
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = showQualityMenu,
                    onDismissRequest = { showQualityMenu = false },
                ) {
                    StreamAutoPlayQuality.entries.forEach { quality ->
                        DropdownMenuItem(
                            text = { Text(quality.label) },
                            onClick = {
                                showQualityMenu = false
                                PlayerSettingsRepository.setStreamAutoPlayPreferredQuality(quality)
                            },
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        // Video buffer size + 25M / 50M / 75M / 100M pills
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Video buffer size",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Pre-loads forward video stream into memory",
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 13.sp,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Text(
                        text = "$currentBufferMb MB",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                bufferPresetsMb.forEach { mb ->
                    val isSelected = currentBufferMb == mb
                    Surface(
                        onClick = {
                            if (!settings.bufferEngineEnabled) {
                                PlayerSettingsRepository.setBufferEngineEnabled(true)
                            }
                            PlayerSettingsRepository.setTargetBufferSizeMb(mb)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) Color.White else NavPlayOttColors.BackgroundSecondary,
                        border = BorderStroke(
                            0.75.dp,
                            if (isSelected) Color.White else Color.White.copy(alpha = 0.14f),
                        ),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${mb}M",
                                color = if (isSelected) Color.Black else Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        // Hardware video acceleration
        PlaybackStreamingToggleRow(
            title = "Hardware video acceleration",
            subtitle = "Enables GPU surface decoding for 4K & HEVC",
            badgeText = "Restart required",
            checked = hwAccelEnabled,
            onCheckedChange = { enabled ->
                PlayerSettingsRepository.setDecoderPriority(if (enabled) 1 else 0)
                PlayerSettingsRepository.setAndroidLibmpvHardwareDecodingEnabled(enabled)
            },
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        // Smart stream failover
        PlaybackStreamingToggleRow(
            title = "Smart stream failover",
            subtitle = "Switch to backup streams on stalls or dead links",
            checked = settings.streamAutoPlayFallbackOnFailure,
            onCheckedChange = PlayerSettingsRepository::setStreamAutoPlayFallbackOnFailure,
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        // Audio passthrough
        PlaybackStreamingToggleRow(
            title = "Audio passthrough",
            subtitle = "Send Dolby and DTS audio directly to receiver",
            checked = audioPassthroughEnabled,
            onCheckedChange = { passthrough ->
                PlayerSettingsRepository.setDownmixEnabled(!passthrough)
            },
        )
    }
}

@Composable
private fun PlaybackStreamingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    badgeText: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Text(
                            text = badgeText,
                            color = NavPlayOttColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                color = NavPlayOttColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 17.sp,
            )
        }
        LiquidGlassToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
