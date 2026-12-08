package com.nuvio.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val LocalOpenDownloads = staticCompositionLocalOf<(() -> Unit)?> { null }

internal fun LazyListScope.settingsRootContent(
    isTablet: Boolean,
    onPageClick: (SettingsPage) -> Unit,
    onSwitchProfileClick: (() -> Unit)? = null,
    onWatchPartyClick: (() -> Unit)? = null,
    category: SettingsCategory? = null,
) {
    SettingsCategory.entries.filter { category == null || it == category }.forEach { group ->
        item(key = group.name) {
            SettingsSection(
                title = stringResource(group.labelRes),
                isTablet = isTablet,
            ) {
                SettingsGroup(isTablet = isTablet) {
                    when (group) {
                        SettingsCategory.You -> {
                            SettingsPageRow(
                                page = SettingsPage.Account,
                                description = Res.string.compose_settings_root_account_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            if (onSwitchProfileClick != null) {
                                SettingsGroupDivider(isTablet = isTablet)
                                SettingsNavigationRow(
                                    title = stringResource(Res.string.compose_settings_root_switch_profile_title),
                                    description = stringResource(Res.string.compose_settings_root_switch_profile_description),
                                    icon = Icons.Default.People,
                                    isTablet = isTablet,
                                    onClick = onSwitchProfileClick,
                                )
                            }
                            if (onWatchPartyClick != null) {
                                SettingsGroupDivider(isTablet = isTablet)
                                SettingsNavigationRow(
                                    title = stringResource(Res.string.party_title),
                                    description = stringResource(Res.string.party_settings_description),
                                    icon = Icons.Rounded.Groups,
                                    isTablet = isTablet,
                                    onClick = onWatchPartyClick,
                                )
                            }
                        }
                        SettingsCategory.Look -> {
                            val activeExperience = com.nuvio.app.core.ui.ott.LocalOttExperience.current
                            SettingsNavigationRow(
                                title = "Themes",
                                description = "Choose between NavPlay, Netflix, Prime Video & Disney+ Hotstar",
                                icon = SettingsPage.Themes.icon,
                                isTablet = isTablet,
                                trailingContent = {
                                    SettingsBadgePill(text = activeExperience.displayName)
                                },
                                onClick = { onPageClick(SettingsPage.Themes) },
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsPageRow(
                                page = SettingsPage.Appearance,
                                description = Res.string.settings_appearance_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsPageRow(
                                page = SettingsPage.Layout,
                                description = Res.string.compose_settings_root_layout_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsNavigationRow(
                                title = "Customization (Developer)",
                                description = "Customize navigation bar buttons, UI density, cards, motion & overrides",
                                icon = SettingsPage.CustomizationDeveloper.icon,
                                isTablet = isTablet,
                                trailingContent = {
                                    SettingsBadgePill(text = "DEV")
                                },
                                onClick = { onPageClick(SettingsPage.CustomizationDeveloper) },
                            )
                        }
                        SettingsCategory.Watch -> {
                            SettingsPageRow(
                                page = SettingsPage.ContentDiscovery,
                                description = Res.string.compose_settings_root_content_discovery_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsPageRow(
                                page = SettingsPage.Playback,
                                description = Res.string.settings_playback_subtitle,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            LocalOpenDownloads.current?.let { openDownloads ->
                                SettingsGroupDivider(isTablet = isTablet)
                                SettingsNavigationRow(
                                    title = "Downloads & Storage",
                                    description = "Manage active downloads, pause/resume, save folder & speed",
                                    icon = Icons.Rounded.Download,
                                    isTablet = isTablet,
                                    onClick = openDownloads,
                                )
                            }
                        }
                        SettingsCategory.Services -> {
                            SettingsPageRow(
                                page = SettingsPage.Integrations,
                                description = Res.string.compose_settings_root_integrations_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsPageRow(
                                page = SettingsPage.TraktAuthentication,
                                description = Res.string.compose_settings_root_tracking_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                        }
                        SettingsCategory.System -> {
                            SettingsPageRow(
                                page = SettingsPage.Notifications,
                                description = Res.string.compose_settings_root_notifications_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsPageRow(
                                page = SettingsPage.Advanced,
                                description = Res.string.compose_settings_root_advanced_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsPageRow(
                                page = SettingsPage.About,
                                description = Res.string.compose_settings_root_about_description,
                                isTablet = isTablet,
                                onPageClick = onPageClick,
                            )
                        }
                    }
                }
            }
        }
    }
    settingsFooterContent(isTablet = isTablet)
}

@Composable
private fun SettingsBadgePill(text: String) {
    val tokens = MaterialTheme.nuvio
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tokens.colors.accent.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.colors.accent,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SettingsPageRow(
    page: SettingsPage,
    description: StringResource,
    isTablet: Boolean,
    onPageClick: (SettingsPage) -> Unit,
) {
    SettingsNavigationRow(
        title = stringResource(page.titleRes),
        description = stringResource(description),
        icon = page.icon,
        isTablet = isTablet,
        onClick = { onPageClick(page) },
    )
}
