package com.nuvio.app.features.settings
import com.nuvio.app.core.ui.glass.liquidTouch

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.NavPlayOttDimens
import com.nuvio.app.core.ui.ott.OttBrandLogoMark
import com.nuvio.app.core.ui.ott.OttCosmicHeaderWash
import com.nuvio.app.core.ui.ott.OttPrimaryButton
import com.nuvio.app.core.ui.ott.OttSectionHeader
import com.nuvio.app.core.ui.ott.OttSettingsRow
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileAvatarContent
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.isDesktopPlatform
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

internal val LocalOpenDownloads = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalOpenMediaDetail = staticCompositionLocalOf<((type: String, id: String, title: String) -> Unit)?> { null }

/**
 * JioHotstar-inspired My Space + Help & Settings hub.
 * Preserves 100% of existing NavPlay Settings destinations, callbacks, and profile logic
 * using the clean deep-black cosmic OTT aesthetic and monochrome outline icon list.
 */
internal fun LazyListScope.settingsRootContent(
    isTablet: Boolean,
    onPageClick: (SettingsPage) -> Unit,
    onSwitchProfileClick: (() -> Unit)? = null,
    onWatchPartyClick: (() -> Unit)? = null,
    onOpenDownloadsClick: (() -> Unit)? = null,
    onOpenLibraryClick: (() -> Unit)? = null,
    onToggleSearchClick: (() -> Unit)? = null,
    category: SettingsCategory? = null,
) {
    if (category == null) {
        item(key = "myspace_cosmic_header") {
            MySpaceTopHeaderSection(
                onAccountClick = { onPageClick(SettingsPage.Account) },
                onSwitchProfileClick = onSwitchProfileClick,
                onOpenDownloadsClick = onOpenDownloadsClick ?: { onPageClick(SettingsPage.DownloadsSettings) },
                onOpenWatchPartyClick = onWatchPartyClick ?: { onPageClick(SettingsPage.WatchPartySettings) },
                onOpenAddonsClick = { onPageClick(SettingsPage.ContentDiscovery) },
                onOpenLibraryClick = onOpenLibraryClick ?: { onPageClick(SettingsPage.Streams) },
                onToggleSearchClick = onToggleSearchClick,
            )
        }

        item(key = "myspace_watchlist_and_cw") {
            MySpaceLibraryAndWatchingPreview()
        }

        item(key = "myspace_help_settings_heading") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 18.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
                Text(
                    text = "Help & Settings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }

    // Clean, non-duplicated Apple/Euthopiar-style grouped settings list
    if (category == null) {
        item(key = "ott_settings_group_unified") {
            OttSettingsGroupBlock {
                OttSettingsRow(
                    title = "Downloads",
                    subtitle = "Quality, speed, save folder & offline queue",
                    icon = Icons.Outlined.Download,
                    onClick = { onPageClick(SettingsPage.DownloadsSettings) },
                )
                OttSettingsRow(
                    title = "Playback",
                    subtitle = stringResource(Res.string.settings_playback_subtitle),
                    icon = Icons.Outlined.PlayArrow,
                    onClick = { onPageClick(SettingsPage.Playback) },
                )
                DirectMediaSettingsRows()
                OttSettingsRow(
                    title = "Audio & Subtitles",
                    subtitle = "Preferred languages, tracks & styling",
                    icon = Icons.Outlined.Subtitles,
                    onClick = { onPageClick(SettingsPage.AudioSubtitles) },
                )
                OttSettingsRow(
                    title = "Appearance",
                    subtitle = "Theme, Profile Card FX, font, Liquid Glass & icon",
                    icon = Icons.Outlined.Palette,
                    onClick = { onPageClick(SettingsPage.Appearance) },
                )
                OttSettingsRow(
                    title = "Layout & Home",
                    subtitle = stringResource(Res.string.compose_settings_root_layout_description),
                    icon = Icons.Outlined.GridView,
                    onClick = { onPageClick(SettingsPage.Layout) },
                )
                OttSettingsRow(
                    title = "Streaming & Sources",
                    subtitle = "Sources, badges, debrid & media servers",
                    icon = Icons.Outlined.Dns,
                    onClick = { onPageClick(SettingsPage.Streams) },
                )
                OttSettingsRow(
                    title = "Plugins & Addons",
                    subtitle = stringResource(Res.string.compose_settings_root_content_discovery_description),
                    icon = Icons.Outlined.Extension,
                    onClick = { onPageClick(SettingsPage.ContentDiscovery) },
                )
                OttSettingsRow(
                    title = "Account & Profiles",
                    subtitle = stringResource(Res.string.compose_settings_root_account_description),
                    icon = Icons.Outlined.Person,
                    onClick = { onPageClick(SettingsPage.Account) },
                )
                if (onSwitchProfileClick != null) {
                    OttSettingsRow(
                        title = stringResource(Res.string.compose_settings_root_switch_profile_title),
                        subtitle = stringResource(Res.string.compose_settings_root_switch_profile_description),
                        icon = Icons.Outlined.People,
                        onClick = onSwitchProfileClick,
                    )
                }
                OttSettingsRow(
                    title = stringResource(Res.string.compose_settings_page_integrations),
                    subtitle = stringResource(Res.string.compose_settings_root_integrations_description),
                    icon = Icons.Outlined.Link,
                    onClick = { onPageClick(SettingsPage.Integrations) },
                )
                OttSettingsRow(
                    title = stringResource(Res.string.compose_settings_page_tracking),
                    subtitle = stringResource(Res.string.compose_settings_root_tracking_description),
                    icon = Icons.Outlined.Sync,
                    onClick = { onPageClick(SettingsPage.TraktAuthentication) },
                )
                OttSettingsRow(
                    title = "Watch Party",
                    subtitle = stringResource(Res.string.party_settings_description),
                    icon = Icons.Outlined.Groups,
                    onClick = { onPageClick(SettingsPage.WatchPartySettings) },
                )
                OttSettingsRow(
                    title = "Notifications",
                    subtitle = stringResource(Res.string.compose_settings_root_notifications_description),
                    icon = Icons.Outlined.Notifications,
                    onClick = { onPageClick(SettingsPage.Notifications) },
                )
                OttSettingsRow(
                    title = "Storage",
                    subtitle = "Offline media, cache cleanup & save folder",
                    icon = Icons.Outlined.Storage,
                    onClick = { onPageClick(SettingsPage.Storage) },
                )
                OttSettingsRow(
                    title = "Privacy",
                    subtitle = "Diagnostics, search history & security",
                    icon = Icons.Outlined.Lock,
                    onClick = { onPageClick(SettingsPage.Privacy) },
                )
                OttSettingsRow(
                    title = "Advanced",
                    subtitle = stringResource(Res.string.compose_settings_root_advanced_description),
                    icon = Icons.Outlined.Build,
                    onClick = { onPageClick(SettingsPage.Advanced) },
                )
                OttSettingsRow(
                    title = "About",
                    subtitle = stringResource(Res.string.compose_settings_root_about_description),
                    icon = Icons.Outlined.Info,
                    showDivider = false,
                    onClick = { onPageClick(SettingsPage.About) },
                )
            }
        }
    } else {
        // Category-filtered view (if navigated with a specific category)
        if (category == SettingsCategory.Look) {
            item(key = "ott_settings_group_appearance") {
                OttSettingsGroupBlock(title = "Appearance & Layout") {
                    OttSettingsRow(
                        title = "Appearance",
                        subtitle = "Theme, Profile Card FX, font, Liquid Glass & icon",
                        icon = Icons.Outlined.Palette,
                        onClick = { onPageClick(SettingsPage.Appearance) },
                    )
                    OttSettingsRow(
                        title = "Layout & Home",
                        subtitle = stringResource(Res.string.compose_settings_root_layout_description),
                        icon = Icons.Outlined.GridView,
                        showDivider = false,
                        onClick = { onPageClick(SettingsPage.Layout) },
                    )
                }
            }
        }
        if (category == SettingsCategory.Watch) {
            item(key = "ott_settings_group_media") {
                OttSettingsGroupBlock(title = "Playback & Media") {
                    OttSettingsRow(
                        title = "Playback",
                        subtitle = stringResource(Res.string.settings_playback_subtitle),
                        icon = Icons.Outlined.PlayArrow,
                        onClick = { onPageClick(SettingsPage.Playback) },
                    )
                    DirectMediaSettingsRows()
                    OttSettingsRow(
                        title = "NavTune Music",
                        subtitle = "Audio quality, equalizer, crossfade & lyrics",
                        icon = Icons.Outlined.MusicNote,
                        badgeText = "Music",
                        onClick = { onPageClick(SettingsPage.NavTune) },
                    )
                    OttSettingsRow(
                        title = "Audio & Subtitles",
                        subtitle = "Preferred languages, tracks & styling",
                        icon = Icons.Outlined.Subtitles,
                        onClick = { onPageClick(SettingsPage.AudioSubtitles) },
                    )
                    OttSettingsRow(
                        title = "Streaming",
                        subtitle = "Sources, badges, debrid & servers",
                        icon = Icons.Outlined.Dns,
                        onClick = { onPageClick(SettingsPage.Streams) },
                    )
                    OttSettingsRow(
                        title = "Downloads",
                        subtitle = "Download quality, speed, storage & queue",
                        icon = Icons.Outlined.Download,
                        showDivider = false,
                        onClick = { onPageClick(SettingsPage.DownloadsSettings) },
                    )
                }
            }
        }
        if (category == SettingsCategory.You || category == SettingsCategory.Services) {
            item(key = "ott_settings_group_social_services") {
                OttSettingsGroupBlock(title = "Account & Extensions") {
                    OttSettingsRow(
                        title = "Watch Party",
                        subtitle = stringResource(Res.string.party_settings_description),
                        icon = Icons.Outlined.Groups,
                        onClick = { onPageClick(SettingsPage.WatchPartySettings) },
                    )
                    OttSettingsRow(
                        title = "Plugins & Addons",
                        subtitle = stringResource(Res.string.compose_settings_root_content_discovery_description),
                        icon = Icons.Outlined.Extension,
                        onClick = { onPageClick(SettingsPage.ContentDiscovery) },
                    )
                    OttSettingsRow(
                        title = "Account Settings",
                        subtitle = stringResource(Res.string.compose_settings_root_account_description),
                        icon = Icons.Outlined.Person,
                        onClick = { onPageClick(SettingsPage.Account) },
                    )
                    OttSettingsRow(
                        title = stringResource(Res.string.compose_settings_page_integrations),
                        subtitle = stringResource(Res.string.compose_settings_root_integrations_description),
                        icon = Icons.Outlined.Link,
                        onClick = { onPageClick(SettingsPage.Integrations) },
                    )
                    OttSettingsRow(
                        title = stringResource(Res.string.compose_settings_page_tracking),
                        subtitle = stringResource(Res.string.compose_settings_root_tracking_description),
                        icon = Icons.Outlined.Sync,
                        showDivider = false,
                        onClick = { onPageClick(SettingsPage.TraktAuthentication) },
                    )
                }
            }
        }
        if (category == SettingsCategory.System) {
            item(key = "ott_settings_group_system") {
                OttSettingsGroupBlock(title = "System & Support") {
                    OttSettingsRow(
                        title = "Notifications",
                        subtitle = stringResource(Res.string.compose_settings_root_notifications_description),
                        icon = Icons.Outlined.Notifications,
                        onClick = { onPageClick(SettingsPage.Notifications) },
                    )
                    OttSettingsRow(
                        title = "Privacy",
                        subtitle = "Diagnostics, search history & security",
                        icon = Icons.Outlined.Lock,
                        onClick = { onPageClick(SettingsPage.Privacy) },
                    )
                    OttSettingsRow(
                        title = "Storage",
                        subtitle = "Offline media, save folder & cleanup",
                        icon = Icons.Outlined.Storage,
                        onClick = { onPageClick(SettingsPage.Storage) },
                    )
                    OttSettingsRow(
                        title = "Advanced",
                        subtitle = stringResource(Res.string.compose_settings_root_advanced_description),
                        icon = Icons.Outlined.Build,
                        onClick = { onPageClick(SettingsPage.Advanced) },
                    )
                    OttSettingsRow(
                        title = "About",
                        subtitle = stringResource(Res.string.compose_settings_root_about_description),
                        icon = Icons.Outlined.Info,
                        showDivider = false,
                        onClick = { onPageClick(SettingsPage.About) },
                    )
                }
            }
        }
    }

    settingsFooterContent(isTablet = isTablet)
    if (!isTablet) {
        item(key = "myspace_bottom_nav_spacer") {
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(104.dp))
        }
    }
}

@Composable
private fun OttSettingsGroupBlock(
    title: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NavPlayOttColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF141417))
                .border(0.75.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(22.dp)),
        ) {
            content()
        }
    }
}

@Composable
private fun MySpaceTopHeaderSection(
    onAccountClick: () -> Unit,
    onSwitchProfileClick: (() -> Unit)?,
    onOpenDownloadsClick: () -> Unit,
    onOpenWatchPartyClick: () -> Unit,
    onOpenAddonsClick: () -> Unit,
    onOpenLibraryClick: () -> Unit,
    onToggleSearchClick: (() -> Unit)? = null,
) {
    val profileState by ProfileRepository.state.collectAsStateWithLifecycle()
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    val authState by AuthRepository.state.collectAsStateWithLifecycle()
    val activeProfile = profileState.activeProfile ?: profileState.profiles.firstOrNull()

        Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top bar: NavPlay emblem + Help & Settings shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    OttBrandLogoMark(size = 30.dp, cornerRadius = 8.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Nav",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = (-0.4).sp,
                        )
                        Text(
                            text = "Play",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = NavPlayOttColors.BrandCyan,
                            letterSpacing = (-0.4).sp,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onToggleSearchClick != null) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .liquidTouch(onClick = onToggleSearchClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search settings",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .liquidTouch(onClick = onAccountClick)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Account",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }

            // Real Account / Sync Status card (never fake subscription data!)
            val accountTitle = when (val s = authState) {
                is AuthState.Authenticated -> if (s.isAnonymous) "Guest Mode" else (activeProfile?.name ?: "NavPlay Account")
                else -> activeProfile?.name ?: "Sign in to Sync"
            }
            val accountSubtitle = when (val s = authState) {
                is AuthState.Authenticated -> if (s.isAnonymous) "Local profile • Sign in to sync across devices" else (s.email ?: "Account connected")
                else -> "${profileState.profiles.size.coerceAtLeast(1)} profile(s) • Local mode"
            }
            val appearance = com.nuvio.app.core.ui.appearance.LocalAppearanceSettings.current
            val isCompactCard = appearance.profileCardRatio == com.nuvio.app.core.ui.appearance.NavPlayProfileCardRatio.COMPACT
            var profileBurstTrigger by remember { mutableIntStateOf(0) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
                                    profileBurstTrigger++
                                }
                            }
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .profileCardRatioModifier(appearance.profileCardRatio)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)), RoundedCornerShape(24.dp))
                        .liquidTouch(onClick = onAccountClick),
                ) {
                    ProfileCardEffectBackdrop(
                        effect = appearance.profileCardEffect,
                        animationsEnabled = appearance.animationsEnabled,
                        focalY = appearance.resolvedProfileCardFocalY(),
                        customImageUri = appearance.customProfileCardImageUri,
                        modifier = Modifier.matchParentSize(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(if (isCompactCard) Alignment.CenterStart else Alignment.BottomStart)
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = accountTitle,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = accountSubtitle,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue.copy(alpha = 0.24f))
                                .border(0.85.dp, com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue.copy(alpha = 0.65f), CircleShape)
                                .liquidTouch(onClick = onAccountClick)
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (authState is AuthState.Authenticated && !(authState as AuthState.Authenticated).isAnonymous) "Manage" else "Sign In",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
                ProfileCardOuterLightningOverlay(
                    effect = appearance.profileCardEffect,
                    animationsEnabled = appearance.animationsEnabled,
                    cornerRadiusDp = 24f,
                    burstTrigger = profileBurstTrigger,
                    modifier = Modifier.matchParentSize(),
                )
            }

            // Profiles horizontal row matching reference t_53s.png!
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Profiles",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    if (onSwitchProfileClick != null) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.07f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .liquidTouch(onClick = onSwitchProfileClick)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = NavPlayOttColors.TextSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Edit",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavPlayOttColors.TextSecondary,
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(profileState.profiles, key = { "myspace_prof_${it.profileIndex}" }) { profile ->
                        val isActive = profile.profileIndex == activeProfile?.profileIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .width(64.dp)
                                .liquidTouch{
                                    if (!isActive) {
                                        if (profile.pinEnabled && onSwitchProfileClick != null) {
                                            onSwitchProfileClick()
                                        } else {
                                            ProfileRepository.selectProfile(profile.profileIndex)
                                        }
                                    }
                                },
                        ) {
                            Box(modifier = Modifier.size(58.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .border(
                                            width = if (isActive) 2.5.dp else 1.dp,
                                            color = if (isActive) Color.White else Color.White.copy(alpha = 0.16f),
                                            shape = CircleShape,
                                        )
                                        .padding(if (isActive) 2.dp else 0.dp)
                                        .clip(CircleShape),
                                ) {
                                    ProfileAvatarContent(
                                        profile = profile,
                                        avatars = avatars,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (profile.pinEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(NavPlayOttColors.Elevated)
                                            .border(1.dp, NavPlayOttColors.Background, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = profile.name,
                                fontSize = 12.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isActive) Color.White else NavPlayOttColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (onSwitchProfileClick != null) {
                        item(key = "myspace_add_profile") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .width(64.dp)
                                    .liquidTouch(onClick = onSwitchProfileClick),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(NavPlayOttColors.Elevated)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add profile",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Text(
                                    text = "Add",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = NavPlayOttColors.TextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Real NavPlay Quick Access Banner Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MySpaceQuickCard(
                    title = "Downloads",
                    subtitle = "Offline media",
                    icon = Icons.Outlined.Download,
                    gradient = listOf(Color(0xFF152A4C), Color(0xFF111521)),
                    onClick = onOpenDownloadsClick,
                    modifier = Modifier.weight(1f),
                )
                MySpaceQuickCard(
                    title = "Watch Party",
                    subtitle = "Watch together",
                    icon = Icons.Outlined.Groups,
                    gradient = listOf(Color(0xFF2B184B), Color(0xFF111521)),
                    onClick = onOpenWatchPartyClick,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MySpaceQuickCard(
                    title = "Addons",
                    subtitle = "Manage sources",
                    icon = Icons.Outlined.Extension,
                    gradient = listOf(Color(0xFF142B3E), Color(0xFF111521)),
                    onClick = onOpenAddonsClick,
                    modifier = Modifier.weight(1f),
                )
                MySpaceQuickCard(
                    title = "Library",
                    subtitle = "Saved & watchlist",
                    icon = Icons.Outlined.VideoLibrary,
                    gradient = listOf(Color(0xFF1E1D3D), Color(0xFF111521)),
                    onClick = onOpenLibraryClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MySpaceQuickCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
            .liquidTouch(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NavPlayOttColors.BrandCyan,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = NavPlayOttColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MySpaceLibraryAndWatchingPreview() {
    val openMediaDetail = LocalOpenMediaDetail.current
    val libraryState by remember {
        LibraryRepository.ensureLoaded()
        LibraryRepository.uiState
    }.collectAsStateWithLifecycle()
    val progressState by remember {
        WatchProgressRepository.ensureLoaded()
        WatchProgressRepository.uiState
    }.collectAsStateWithLifecycle()
    val watchlist = remember(libraryState.items) { libraryState.items.take(10) }
    val recentWatching = remember(progressState.entries) {
        progressState.entries
            .filter { it.progressFraction > 0.01f }
            .distinctBy { it.parentMetaId }
            .take(8)
    }

    if (watchlist.isEmpty() && recentWatching.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (watchlist.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OttSectionHeader(
                    title = "Watchlist",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(watchlist, key = { "ms_wl_${it.id}_${it.type}" }) { item ->
                        AsyncImage(
                            model = item.poster ?: item.banner,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(NavPlayOttDimens.PosterCornerRadius))
                                .background(NavPlayOttColors.Card)
                                .liquidTouch(enabled = openMediaDetail != null) {
                                    openMediaDetail?.invoke(item.type, item.id, item.name)
                                },
                        )
                    }
                }
            }
        }
        if (recentWatching.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OttSectionHeader(
                    title = "Continue Watching",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(recentWatching, key = { "ms_cw_${it.videoId}_${it.parentMetaId}" }) { entry ->
                        Column(
                            modifier = Modifier
                                .width(164.dp)
                                .liquidTouch(enabled = openMediaDetail != null) {
                                    openMediaDetail?.invoke(entry.parentMetaType, entry.parentMetaId, entry.title)
                                },
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(NavPlayOttDimens.LandscapeCornerRadius))
                                    .background(NavPlayOttColors.Card),
                            ) {
                                AsyncImage(
                                    model = entry.episodeThumbnail ?: entry.background ?: entry.poster,
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(Color.Black.copy(alpha = 0.45f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(entry.progressFraction.coerceIn(0f, 1f))
                                            .height(3.dp)
                                            .background(NavPlayOttColors.BrandGlowGradient),
                                    )
                                }
                            }
                            Text(
                                text = entry.title,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectMediaSettingsRows() {
    val launchDirectMedia = LocalDirectMediaLauncher.current
    var showNetworkStreamDialog by remember { mutableStateOf(false) }

    val pickLocalVideo = rememberLocalVideoPicker(
        onPicked = { picked ->
            val launcher = launchDirectMedia
            if (launcher == null) {
                NuvioToastController.show("Player is not ready")
                return@rememberLocalVideoPicker
            }
            launcher(
                DirectMediaPlaybackRequest(
                    sourceUrl = picked.uri,
                    title = deriveTitleFromFilename(picked.displayName),
                    subtitle = picked.displayName,
                    isLocalFile = true,
                    filename = picked.displayName,
                ),
            )
        },
        onError = { message ->
            NuvioToastController.show(message)
        },
    )

    OttSettingsRow(
        title = "Play Local Video",
        subtitle = "Browse & play any video format from your device",
        icon = Icons.Outlined.VideoLibrary,
        onClick = pickLocalVideo,
    )
    OttSettingsRow(
        title = "Play Network Stream",
        subtitle = "Play a direct video link, HLS, DASH, or stream URL",
        icon = Icons.Outlined.Link,
        onClick = { showNetworkStreamDialog = true },
    )

    if (showNetworkStreamDialog) {
        NetworkStreamDialog(
            onPlay = { request ->
                showNetworkStreamDialog = false
                val launcher = launchDirectMedia
                if (launcher == null) {
                    NuvioToastController.show("Player is not ready")
                } else {
                    launcher(request)
                }
            },
            onDismiss = { showNetworkStreamDialog = false },
        )
    }
}
