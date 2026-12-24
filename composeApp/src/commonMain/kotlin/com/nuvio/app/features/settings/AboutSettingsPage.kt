package com.nuvio.app.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.build.AppVersionConfig
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.updater.AppUpdate
import com.nuvio.app.features.updater.AppUpdaterPlatform
import com.nuvio.app.features.updater.AppUpdaterRepository
import com.nuvio.app.features.updater.UpdateChannel
import com.nuvio.app.features.updater.UpdatePreferences
import com.nuvio.app.features.updater.VersionUtils
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.about_licenses_attributions_subtitle
import nuvio.composeapp.generated.resources.about_supporters_contributors_subtitle
import nuvio.composeapp.generated.resources.compose_about_made_with
import nuvio.composeapp.generated.resources.compose_about_version_format
import nuvio.composeapp.generated.resources.compose_settings_page_licenses_attributions
import nuvio.composeapp.generated.resources.compose_settings_page_privacy_policy
import nuvio.composeapp.generated.resources.compose_settings_page_supporters_contributors
import nuvio.composeapp.generated.resources.compose_settings_root_about_section
import nuvio.composeapp.generated.resources.compose_settings_root_check_updates_description
import nuvio.composeapp.generated.resources.compose_settings_root_check_updates_title
import nuvio.composeapp.generated.resources.compose_settings_root_privacy_policy_description
import nuvio.composeapp.generated.resources.updates_debug_test_description
import nuvio.composeapp.generated.resources.updates_debug_test_title
import org.jetbrains.compose.resources.stringResource

private const val PRIVACY_POLICY_URL = "https://nuvio.tv/privacy-policy"

internal fun LazyListScope.aboutSettingsContent(
    isTablet: Boolean,
    onSupportersContributorsClick: () -> Unit,
    onLicensesAttributionsClick: () -> Unit,
    onCheckForUpdatesClick: (() -> Unit)?,
    onTestUpdateBannerClick: (() -> Unit)?,
    showSupportersContributorsPage: Boolean,
) {
    item(key = "about_ios_hero") {
        IosSettingsHeroHeader(
            title = "NavPlay",
            subtitle = "Version ${AppVersionConfig.VERSION_NAME} • Premium OTT Streaming Experience",
            icon = Icons.Rounded.Info,
            iconColor = com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandBlue,
            isTablet = isTablet,
        )
    }

    item(key = "about_application_updates") {
        AboutApplicationUpdatesSection(
            onCheckForUpdatesClick = onCheckForUpdatesClick,
        )
    }

    item {
        val uriHandler = LocalUriHandler.current
        SettingsSection(
            title = stringResource(Res.string.compose_settings_root_about_section),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = "NavPlay App Guide (1/5 – 5/5)",
                    description = "View where to find addons, downloads, regions, and features",
                    icon = Icons.Rounded.Policy,
                    isTablet = isTablet,
                    onClick = { com.nuvio.app.features.onboarding.NavPlayOnboardingController.showGuide() },
                )
                SettingsGroupDivider(isTablet = isTablet)
                if (showSupportersContributorsPage) {
                    SettingsNavigationRow(
                        title = stringResource(Res.string.compose_settings_page_supporters_contributors),
                        description = stringResource(Res.string.about_supporters_contributors_subtitle),
                        icon = SettingsPage.SupportersContributors.icon,
                        isTablet = isTablet,
                        onClick = onSupportersContributorsClick,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                }
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_privacy_policy),
                    description = stringResource(Res.string.compose_settings_root_privacy_policy_description),
                    icon = Icons.Rounded.Policy,
                    isTablet = isTablet,
                    onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_licenses_attributions),
                    description = stringResource(Res.string.about_licenses_attributions_subtitle),
                    icon = SettingsPage.LicensesAttributions.icon,
                    isTablet = isTablet,
                    onClick = onLicensesAttributionsClick,
                )
                if (onCheckForUpdatesClick != null) {
                    SettingsGroupDivider(isTablet = isTablet)
                    UpdateChannelSettingsRow(isTablet = isTablet)
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = stringResource(Res.string.compose_settings_root_check_updates_title),
                        description = stringResource(Res.string.compose_settings_root_check_updates_description),
                        icon = SettingsSearchTarget.CheckForUpdates.icon,
                        isTablet = isTablet,
                        onClick = onCheckForUpdatesClick,
                    )
                }
                if (onTestUpdateBannerClick != null) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = stringResource(Res.string.updates_debug_test_title),
                        description = stringResource(Res.string.updates_debug_test_description),
                        icon = Icons.Default.BugReport,
                        isTablet = isTablet,
                        onClick = onTestUpdateBannerClick,
                    )
                }
            }
        }
    }
    settingsFooterContent(isTablet)
}

@Suppress("UNUSED_PARAMETER")
internal fun LazyListScope.settingsFooterContent(isTablet: Boolean) {
    // NavPlay footer: rendered with NavPlay identity in redesigned About/Settings pages.
    item {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = if (isTablet) 20.dp else 16.dp),
        ) {
            AppBrandWordmark(
                modifier = Modifier
                    .height(if (isTablet) 30.dp else 26.dp)
                    .align(Alignment.CenterHorizontally),
                contentDescription = "NavPlay",
            )
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier.height(if (isTablet) 10.dp else 8.dp),
            )
            Text(
                text = stringResource(
                    Res.string.compose_about_version_format,
                    AppVersionConfig.VERSION_NAME,
                    AppVersionConfig.VERSION_CODE,
                ),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AboutApplicationUpdatesSection(
    onCheckForUpdatesClick: (() -> Unit)?,
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val updateChannel by UpdatePreferences.shared.channel.collectAsStateWithLifecycle()
    val receivePreRelease = updateChannel == UpdateChannel.BETA
    val autoUpdateChecks by UpdatePreferences.shared.autoCheckEnabled.collectAsStateWithLifecycle()
    var isChecking by remember { mutableStateOf(false) }
    var fetchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var latestUpdate by remember { mutableStateOf<AppUpdate?>(null) }
    var isUpdateAvailable by remember { mutableStateOf(false) }
    var checkedLabel by rememberSaveable { mutableStateOf("Fetching latest release...") }
    var showChangelog by rememberSaveable { mutableStateOf(false) }

    fun fetchLatestRelease(triggerBanner: Boolean, cancelInFlight: Boolean = false) {
        if (isChecking && !cancelInFlight) return
        fetchJob?.cancel()
        isChecking = true
        checkedLabel = "Fetching latest release..."
        fetchJob = scope.launch {
            try {
                AppUpdaterRepository.getLatestChannelUpdate(updateChannel, AppUpdaterPlatform.isLiteBuild)
                    .onSuccess { update ->
                        latestUpdate = update
                        isUpdateAvailable = VersionUtils.isRemoteNewer(update.tag, AppVersionConfig.VERSION_NAME)
                        checkedLabel = "Checked just now"
                    }
                    .onFailure { err ->
                        if (err is kotlinx.coroutines.CancellationException) throw err
                        latestUpdate = null
                        isUpdateAvailable = false
                        checkedLabel = err.message?.takeIf { it.isNotBlank() }?.take(60) ?: "Check failed"
                    }
            } finally {
                isChecking = false
            }
        }
        if (triggerBanner) {
            onCheckForUpdatesClick?.invoke()
        }
    }

    androidx.compose.runtime.LaunchedEffect(updateChannel) {
        fetchLatestRelease(triggerBanner = false, cancelInFlight = true)
    }

    fun runUpdateCheck() = fetchLatestRelease(triggerBanner = true)

    val versionLabel = if (AppVersionConfig.VERSION_NAME.startsWith("v", ignoreCase = true)) {
        AppVersionConfig.VERSION_NAME
    } else {
        "v${AppVersionConfig.VERSION_NAME}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Application Updates",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdateAlt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = when {
                        isChecking && latestUpdate == null -> "Checking for updates..."
                        isUpdateAvailable && latestUpdate != null -> "Update available: ${latestUpdate?.tag.orEmpty()}"
                        else -> "NavPlay is up to date"
                    },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Installed $versionLabel — $checkedLabel",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UpdatePillBadge(text = versionLabel)
            UpdatePillBadge(text = if (receivePreRelease) "Pre-release Channel" else "Stable Channel")
            UpdatePillBadge(text = "GitHub Releases")
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Button(
                onClick = ::runUpdateCheck,
                enabled = !isChecking,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                ),
            ) {
                Text(
                    text = if (isChecking) "Checking..." else "Check for Updates",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Update Preferences",
                color = NavPlayOttColors.TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            UpdateToggleRow(
                title = "Automatic Update Checks",
                subtitle = "Check GitHub Releases automatically when launching NavPlay",
                checked = autoUpdateChecks,
                onCheckedChange = UpdatePreferences.shared::setAutoCheckEnabled,
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            UpdateToggleRow(
                title = "Receive Pre-Release Updates",
                subtitle = "Include beta and release-candidate builds from GitHub",
                checked = receivePreRelease,
                onCheckedChange = { enabled ->
                    UpdatePreferences.shared.setChannel(
                        if (enabled) UpdateChannel.BETA else UpdateChannel.STABLE,
                    )
                },
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Latest Release Information",
                color = NavPlayOttColors.TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 2.dp),
            )
            val releaseTag = latestUpdate?.tag ?: versionLabel
            val releaseTitle = latestUpdate?.title ?: "NavPlay Mobile $versionLabel"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Latest GitHub Release",
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = releaseTitle,
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                UpdatePillBadge(text = releaseTag)
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showChangelog = !showChangelog }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Release Notes & Changelog",
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "# $releaseTitle",
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = NavPlayOttColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }

            AnimatedVisibility(visible = showChangelog) {
                Text(
                    text = latestUpdate?.notes?.takeIf { it.isNotBlank() }
                        ?: "Tap Check for Updates to fetch the latest release notes from GitHub Releases.",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp),
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        val url = latestUpdate?.assetUrl ?: latestUpdate?.releaseUrl
                        if (!url.isNullOrBlank()) {
                            runCatching { uriHandler.openUri(url) }
                        } else {
                            runUpdateCheck()
                        }
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Direct APK Asset",
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = latestUpdate?.assetName ?: "NavPlay-$versionLabel-universal.apk",
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = NavPlayOttColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun UpdatePillBadge(text: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun UpdateToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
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
