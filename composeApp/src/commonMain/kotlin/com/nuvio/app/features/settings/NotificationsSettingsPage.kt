package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationsRepository
import com.nuvio.app.features.notifications.EpisodeReleaseNotificationsUiState
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_notifications_episode_release_alerts
import nuvio.composeapp.generated.resources.settings_notifications_episode_release_alerts_description
import nuvio.composeapp.generated.resources.settings_notifications_permission_disabled
import nuvio.composeapp.generated.resources.settings_notifications_section_alerts
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.notificationsSettingsContent(
    isTablet: Boolean,
    uiState: EpisodeReleaseNotificationsUiState,
) {
    item(key = "notifications_ios_hero") {
        IosSettingsHeroHeader(
            title = "Notifications",
            subtitle = "Control episode release alerts and system notification permissions for NavPlay.",
            icon = Icons.Rounded.Notifications,
            iconColor = Color(0xFFFF375F),
            isTablet = isTablet,
        )
    }

    item {
        SettingsSection(
            title = stringResource(Res.string.settings_notifications_section_alerts),
            isTablet = isTablet,
            footer = "Alerts are delivered using your device's native notification center when new episodes air.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_notifications_episode_release_alerts),
                    description = stringResource(Res.string.settings_notifications_episode_release_alerts_description),
                    checked = uiState.isEnabled,
                    enabled = !uiState.isLoading,
                    isTablet = isTablet,
                    icon = Icons.Rounded.NotificationsActive,
                    iconColor = Color(0xFFFF375F),
                    onCheckedChange = EpisodeReleaseNotificationsRepository::setEnabled,
                )
            }
            NotificationWarnings(uiState = uiState)
        }
    }
}

@Composable
private fun NotificationWarnings(uiState: EpisodeReleaseNotificationsUiState) {
    val permissionWarning = stringResource(Res.string.settings_notifications_permission_disabled)
    val warnings = listOfNotNull(
        uiState.errorMessage,
        permissionWarning.takeUnless { uiState.permissionGranted },
    ).distinct()
    if (warnings.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = NuvioTokens.Radius.card, top = 12.dp, end = NuvioTokens.Radius.card),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        warnings.forEach { warning ->
            Text(
                text = warning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
