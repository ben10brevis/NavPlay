package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.player.PlayerSettingsRepository

/**
 * Unified iOS 27 Settings page for Audio & Subtitles, combining all real
 * audio track preferences, subtitle language selection, sync controls,
 * and live subtitle appearance customization from [PlayerSettingsRepository].
 */
internal fun LazyListScope.audioSubtitlesSettingsContent(
    isTablet: Boolean,
) {
    item(key = "audio_subtitles_hero") {
        IosSettingsHeroHeader(
            title = "Audio & Subtitles",
            subtitle = "Choose preferred audio and subtitle languages, night mode, downmix channels, sync offsets, and live caption appearance.",
            icon = Icons.Rounded.Subtitles,
            iconColor = Color(0xFFF59E0B),
            isTablet = isTablet,
        )
    }

    item(key = "audio_subtitles_body") {
        val settings by remember {
            PlayerSettingsRepository.ensureLoaded()
            PlayerSettingsRepository.uiState
        }.collectAsStateWithLifecycle()

        Column(verticalArrangement = Arrangement.spacedBy(if (isTablet) 18.dp else 14.dp)) {
            PlaybackAudioSettings(
                isTablet = isTablet,
                settings = settings,
            )
            PlaybackSubtitleSettings(
                isTablet = isTablet,
                settings = settings,
            )
        }
    }
}
