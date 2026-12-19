package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.SubtitleLanguageOption
import com.nuvio.app.features.player.languageLabelForCode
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
