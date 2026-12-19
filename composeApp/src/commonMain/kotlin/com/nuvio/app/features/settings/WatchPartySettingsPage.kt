package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.party.PartyRepository
import com.nuvio.app.features.party.PartyVideo
import com.nuvio.app.features.party.PartyVoice

/**
 * Full iOS 27 internal Settings page for Watch Party, wired directly to
 * [PartyRepository], [PartyVoice], and [PartyVideo].
 */
internal fun LazyListScope.watchPartySettingsContent(
    isTablet: Boolean,
    onOpenWatchParty: (() -> Unit)? = null,
) {
    item(key = "watch_party_settings_hero") {
        IosSettingsHeroHeader(
            title = "Watch Party",
            subtitle = "Manage synchronized rooms, host control rules, stream sharing, voice audio, and camera overlay behavior.",
            icon = Icons.Rounded.Groups,
            iconColor = Color(0xFF8B5CF6),
            isTablet = isTablet,
        )
    }

    item(key = "watch_party_status_section") {
        val partyState by PartyRepository.state.collectAsStateWithLifecycle()
        val available by PartyRepository.available.collectAsStateWithLifecycle()
        val activeParty = partyState.party

        SettingsSection(
            title = "Room Status",
            isTablet = isTablet,
            footer = if (activeParty == null) {
                "Host controls and stream sharing become interactive while you are inside an active Watch Party."
            } else {
                "Connected to room ${activeParty.code} with ${activeParty.members.size} participant(s)."
            },
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = "Service Status",
                    description = null,
                    value = if (available) "Available" else "Unavailable",
                    icon = Icons.Rounded.Link,
                    iconColor = if (available) Color(0xFF30D158) else Color(0xFF64748B),
                    showChevron = false,
                    isTablet = isTablet,
                    onClick = {},
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = "Active Room",
                    description = if (activeParty != null) {
                        if (activeParty.connected) "Live synchronized playback" else "Reconnecting..."
                    } else {
                        "No active session"
                    },
                    value = activeParty?.code ?: "None",
                    icon = Icons.Rounded.Groups,
                    iconColor = Color(0xFF8B5CF6),
                    showChevron = onOpenWatchParty != null,
                    isTablet = isTablet,
                    onClick = { onOpenWatchParty?.invoke() },
                )
                if (activeParty != null) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = "Host-Only Playback Controls",
                        description = if (activeParty.isHost) {
                            "Prevent guests from pausing, seeking, or changing speed"
                        } else {
                            "Controlled by the room host"
                        },
                        checked = activeParty.hostOnly,
                        enabled = activeParty.isHost,
                        isTablet = isTablet,
                        icon = Icons.Rounded.AdminPanelSettings,
                        iconColor = Color(0xFFF59E0B),
                        onCheckedChange = PartyRepository::setHostOnly,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = "Share Current Stream",
                        description = if (activeParty.isHost) {
                            "Allow guests to receive your active shareable stream link"
                        } else {
                            "Controlled by the room host"
                        },
                        checked = activeParty.sharing,
                        enabled = activeParty.isHost,
                        isTablet = isTablet,
                        icon = Icons.Rounded.Cast,
                        iconColor = Color(0xFF0EA5E9),
                        onCheckedChange = PartyRepository::setSharing,
                    )
                }
            }
        }
    }

    item(key = "watch_party_voice_video_section") {
        val voiceState by PartyVoice.state.collectAsStateWithLifecycle()
        val videoState by PartyVideo.state.collectAsStateWithLifecycle()

        SettingsSection(
            title = "Voice & Video",
            isTablet = isTablet,
            footer = "Voice and camera streams only activate inside a joined Watch Party room.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = "Speaker Audio",
                    description = if (voiceState.supported) "Hear other participants during Watch Party" else "Voice is not supported on this device",
                    checked = voiceState.speakerEnabled,
                    enabled = voiceState.supported,
                    isTablet = isTablet,
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    iconColor = Color(0xFF30D158),
                    onCheckedChange = { desired ->
                        if (desired != voiceState.speakerEnabled) PartyVoice.toggleSpeaker()
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = "Microphone",
                    description = null,
                    value = when {
                        !voiceState.supported -> "Unsupported"
                        voiceState.permissionDenied -> "Permission Needed"
                        voiceState.micEnabled -> "On"
                        else -> "Muted"
                    },
                    icon = Icons.Rounded.Mic,
                    iconColor = Color(0xFFEF4444),
                    showChevron = false,
                    isTablet = isTablet,
                    onClick = {},
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Self Camera Preview",
                    description = "Display your own camera thumbnail on the playback overlay",
                    checked = videoState.showSelfOnScreen,
                    enabled = videoState.supported,
                    isTablet = isTablet,
                    icon = Icons.Rounded.Videocam,
                    iconColor = Color(0xFF3B82F6),
                    onCheckedChange = PartyVideo::setShowSelfOnScreen,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Cinema Auto-Fade",
                    description = "Automatically fade camera bubbles when player controls hide",
                    checked = videoState.cinemaAutoFade,
                    enabled = videoState.supported,
                    isTablet = isTablet,
                    icon = Icons.Rounded.MovieFilter,
                    iconColor = Color(0xFFEC4899),
                    onCheckedChange = PartyVideo::setCinemaAutoFade,
                )
            }
        }
    }

    if (onOpenWatchParty != null) {
        item(key = "watch_party_open_action") {
            SettingsSection(title = "Room", isTablet = isTablet) {
                SettingsGroup(isTablet = isTablet) {
                    SettingsNavigationRow(
                        title = "Open Watch Party",
                        description = "Create a new room or join with a 3-digit invite code",
                        icon = Icons.Rounded.Groups,
                        iconColor = Color(0xFF8B5CF6),
                        isTablet = isTablet,
                        onClick = onOpenWatchParty,
                    )
                }
            }
        }
    }
}
