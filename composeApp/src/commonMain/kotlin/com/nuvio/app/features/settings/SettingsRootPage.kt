package com.nuvio.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassButtonStyle
import com.nuvio.app.core.ui.glass.GlassCard
import com.nuvio.app.isDesktopPlatform
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileAvatarContent
import com.nuvio.app.features.profiles.ProfileRepository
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
    if (category == null) {
        item(key = "settings_netflix_profile_hero") {
            SettingsProfileHeroCard(
                isTablet = isTablet,
                onAccountClick = { onPageClick(SettingsPage.Account) },
                onSwitchProfileClick = onSwitchProfileClick,
            )
        }

        item(key = "settings_quick_glass_tiles") {
            SettingsQuickActionTiles(
                isTablet = isTablet,
                onThemesClick = { onPageClick(SettingsPage.Themes) },
                onAppearanceClick = { onPageClick(SettingsPage.Appearance) },
                onDownloadsClick = LocalOpenDownloads.current,
            )
        }
    }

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
                            if (!isDesktopPlatform) {
                                SettingsGroupDivider(isTablet = isTablet)
                                SettingsNavigationRow(
                                    title = "Customization (Developer)",
                                    description = "Background color & wallpaper, nav bar buttons, UI density, cards & motion",
                                    icon = SettingsPage.CustomizationDeveloper.icon,
                                    isTablet = isTablet,
                                    trailingContent = {
                                        SettingsBadgePill(text = "DEV")
                                    },
                                    onClick = { onPageClick(SettingsPage.CustomizationDeveloper) },
                                )
                            }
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
                                    description = "Manage active downloads, 1x-64x speed, save folder & storage",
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
private fun SettingsProfileHeroCard(
    isTablet: Boolean,
    onAccountClick: () -> Unit,
    onSwitchProfileClick: (() -> Unit)?,
) {
    val tokens = MaterialTheme.nuvio
    val profileState by ProfileRepository.state.collectAsStateWithLifecycle()
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    val activeProfile = profileState.activeProfile ?: profileState.profiles.firstOrNull()

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = tokens.shapes.card,
        useBackdropBlur = true,
        contentPadding = PaddingValues(if (isTablet) 20.dp else 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .border(2.dp, tokens.colors.accent.copy(alpha = 0.85f), CircleShape)
                        .background(tokens.colors.surfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeProfile != null) {
                        ProfileAvatarContent(
                            profile = activeProfile,
                            avatars = avatars,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ManageAccounts,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = activeProfile?.name ?: "NavPlay Profile",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${profileState.profiles.size.coerceAtLeast(1)} profile(s) • Liquid Glass",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onSwitchProfileClick != null) {
                    GlassButton(
                        onClick = onSwitchProfileClick,
                        variant = GlassButtonStyle.FROSTED,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = null,
                            tint = tokens.colors.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Switch Profile",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
                GlassButton(
                    onClick = onAccountClick,
                    variant = GlassButtonStyle.ACCENT_GRADIENT,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ManageAccounts,
                        contentDescription = null,
                        tint = tokens.colors.onAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Account",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.colors.onAccent,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsQuickActionTiles(
    isTablet: Boolean,
    onThemesClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onDownloadsClick: (() -> Unit)?,
) {
    val tokens = MaterialTheme.nuvio
    val activeExperience = com.nuvio.app.core.ui.ott.LocalOttExperience.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassCard(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onThemesClick),
            shape = tokens.shapes.card,
            useBackdropBlur = true,
            contentPadding = PaddingValues(if (isTablet) 16.dp else 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = SettingsPage.Themes.icon,
                    contentDescription = null,
                    tint = tokens.colors.accent,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "Themes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.colors.textPrimary,
                )
                Text(
                    text = activeExperience.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        GlassCard(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onDownloadsClick ?: onAppearanceClick),
            shape = tokens.shapes.card,
            useBackdropBlur = true,
            contentPadding = PaddingValues(if (isTablet) 16.dp else 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = if (onDownloadsClick != null) Icons.Rounded.Download else SettingsPage.Appearance.icon,
                    contentDescription = null,
                    tint = tokens.colors.accent,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = if (onDownloadsClick != null) "Downloads" else "Liquid Glass",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.colors.textPrimary,
                )
                Text(
                    text = if (onDownloadsClick != null) "1x–64x Speed & Files" else "Blur, Tint & Borders",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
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
