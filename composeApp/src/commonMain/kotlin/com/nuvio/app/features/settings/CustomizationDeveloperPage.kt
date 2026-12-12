package com.nuvio.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.appearance.AppearanceSettingsRepository
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayAccentPreset
import com.nuvio.app.core.ui.appearance.parseHexColorOrNull
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.appearance.NavPlayContentRegion
import com.nuvio.app.core.ui.appearance.NavPlayDragMotionQuality
import com.nuvio.app.core.ui.appearance.NavPlayFontChoice
import com.nuvio.app.core.ui.appearance.NavPlayFontWeight
import com.nuvio.app.core.ui.appearance.NavPlayHomeLayout
import com.nuvio.app.core.ui.appearance.NavPlayLandingTab
import com.nuvio.app.core.ui.appearance.NavPlayNavBarAppearance
import com.nuvio.app.core.ui.appearance.NavPlayPosterRatio
import com.nuvio.app.core.ui.appearance.NavPlayPosterSize
import com.nuvio.app.core.ui.appearance.NavPlayRowDensity
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassButtonStyle
import com.nuvio.app.core.ui.glass.GlassChip
import com.nuvio.app.core.ui.glass.GlassSlider
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.ott.NavPlayOttExperience
import kotlin.math.roundToInt

private enum class DeveloperCustomizationTab(val label: String) {
    NAV_BAR("Nav Bar"),
    GEOMETRY("UI & Cards"),
    HOME_POSTERS("Home & Posters"),
    PERFORMANCE("Motion & Perf"),
    OVERRIDES("Theme Overrides"),
    ALL("All"),
}

private object DeveloperCustomizationFilterState {
    var selected by mutableStateOf(DeveloperCustomizationTab.NAV_BAR)
    fun isVisible(tab: DeveloperCustomizationTab): Boolean =
        selected == DeveloperCustomizationTab.ALL || selected == tab
}

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.customizationDeveloperSettingsContent(
    isTablet: Boolean,
) {
    item(key = "dev_custom_banner") {
        val tokens = MaterialTheme.nuvio
        val settings = LocalAppearanceSettings.current
        SettingsGroup(isTablet = isTablet) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.colors.accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = tokens.colors.accent,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customization (Developer)",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tune navigation bar buttons, tab visibility, UI density, card geometry, motion & theme overrides live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                    )
                }
            }
            SettingsGroupDivider(isTablet = isTablet)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeveloperCustomizationTab.entries.forEach { tab ->
                    GlassChip(
                        label = tab.label,
                        selected = DeveloperCustomizationFilterState.selected == tab,
                        onClick = { DeveloperCustomizationFilterState.selected = tab },
                    )
                }
            }
            if (settings.uiDensityScale != 1.0f || settings.allowAccentOverrideInOtt) {
                SettingsGroupDivider(isTablet = isTablet)
                Text(
                    text = "Active overrides: Density ${(settings.uiDensityScale * 100).roundToInt()}% • OTT Accent Override ${if (settings.allowAccentOverrideInOtt) "ON" else "OFF"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.colors.accent,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    // 1. Navigation Bar & Tabs
    item(key = "dev_custom_navbar") {
        if (!DeveloperCustomizationFilterState.isVisible(DeveloperCustomizationTab.NAV_BAR)) return@item
        val settings = LocalAppearanceSettings.current
        val navBarStyle by ThemeSettingsRepository.navBarStyle.collectAsStateWithLifecycle()
        val glowEnabled by ThemeSettingsRepository.navBarGlowEnabled.collectAsStateWithLifecycle()

        SettingsSection(
            title = "Navigation Bar & Buttons",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                DevChipRow(
                    title = "Navigation Bar Style",
                    description = "Switch between Floating Glass, Compact Pill, or Classic Docked bar.",
                    isTablet = isTablet,
                ) {
                    NavPlayNavBarAppearance.entries.forEach { style ->
                        GlassChip(
                            label = when (style) {
                                NavPlayNavBarAppearance.FLOATING_GLASS -> "Floating Glass"
                                NavPlayNavBarAppearance.COMPACT_PILL -> "Compact Pill"
                                NavPlayNavBarAppearance.CLASSIC_DOCK -> "Classic Dock"
                            },
                            selected = settings.navBarAppearance == style,
                            onClick = {
                                val mapped = when (style) {
                                    NavPlayNavBarAppearance.CLASSIC_DOCK -> NavBarStyle.CLASSIC
                                    NavPlayNavBarAppearance.COMPACT_PILL -> NavBarStyle.COMPACT
                                    NavPlayNavBarAppearance.FLOATING_GLASS -> NavBarStyle.ADAPTIVE
                                }
                                ThemeSettingsRepository.setNavBarStyle(mapped)
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Scroll Behavior",
                    description = "Control how the floating bar reacts while scrolling.",
                    isTablet = isTablet,
                ) {
                    listOf(
                        NavBarStyle.ADAPTIVE to "Adaptive",
                        NavBarStyle.EXPANDED to "Always Expanded",
                        NavBarStyle.COMPACT to "Always Compact",
                    ).forEach { (style, label) ->
                        GlassChip(
                            label = label,
                            selected = navBarStyle == style && settings.navBarAppearance != NavPlayNavBarAppearance.CLASSIC_DOCK,
                            onClick = { ThemeSettingsRepository.setNavBarStyle(style) },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Navigation Labels",
                    description = "Display text labels under navigation bar icons.",
                    checked = settings.showNavBarLabels,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showNavBarLabels = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Navigation Bar Glow",
                    description = "Enable ambient accent glow behind the active tab indicator.",
                    checked = glowEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { ThemeSettingsRepository.setNavBarGlowEnabled(it) },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Bar Height",
                    valueLabel = "${settings.navBarHeightDp} dp",
                    value = settings.navBarHeightDp.toFloat(),
                    valueRange = 48f..76f,
                    isTablet = isTablet,
                    onValueChange = { h ->
                        AppearanceSettingsRepository.update { it.copy(navBarHeightDp = h.roundToInt()) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Bar Width",
                    valueLabel = "${(settings.navBarWidthFraction * 100f).roundToInt()}%",
                    value = settings.navBarWidthFraction,
                    valueRange = 0.72f..1.0f,
                    isTablet = isTablet,
                    onValueChange = { w ->
                        AppearanceSettingsRepository.update { it.copy(navBarWidthFraction = w) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Bar Position",
                    description = "Place the floating navigation bar at the bottom or top.",
                    isTablet = isTablet,
                ) {
                    com.nuvio.app.core.ui.appearance.NavPlayNavBarPosition.entries.forEach { pos ->
                        GlassChip(
                            label = pos.label,
                            selected = settings.navBarPosition == pos,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(navBarPosition = pos) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Bar Shape",
                    description = "Quick shape presets or fine-tune corner radius below.",
                    isTablet = isTablet,
                ) {
                    listOf(
                        32 to "Pill",
                        18 to "Rounded",
                        12 to "Squircle",
                        4 to "Sharp",
                    ).forEach { (radius, label) ->
                        GlassChip(
                            label = label,
                            selected = settings.navBarCornerRadiusDp == radius,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(navBarCornerRadiusDp = radius) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Bar Corner Radius",
                    valueLabel = "${settings.navBarCornerRadiusDp} dp",
                    value = settings.navBarCornerRadiusDp.toFloat(),
                    valueRange = 0f..36f,
                    isTablet = isTablet,
                    onValueChange = { r ->
                        AppearanceSettingsRepository.update { it.copy(navBarCornerRadiusDp = r.roundToInt()) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Dynamic Island Split on Scroll",
                    description = "Scrolling up splits main tabs on the left and Profile into a round island on the right; scrolling down merges into one pill.",
                    checked = settings.navBarDynamicIslandEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(navBarDynamicIslandEnabled = enabled) }
                    },
                )
            }
        }
    }

    item(key = "dev_custom_navbar_tabs") {
        if (!DeveloperCustomizationFilterState.isVisible(DeveloperCustomizationTab.NAV_BAR)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Navigation Bar Tab Buttons",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = "Show Search Button",
                    description = "Include the Search tab in the bottom navigation bar.",
                    checked = settings.navBarShowSearchTab,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(navBarShowSearchTab = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Downloads Button",
                    description = "Include the Downloads manager tab in the middle of the bar.",
                    checked = settings.navBarShowDownloadsTab,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(navBarShowDownloadsTab = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Live Button",
                    description = "Include the Live TV & Sports aggregation tab in the navigation bar.",
                    checked = settings.navBarShowLiveTab,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(navBarShowLiveTab = show) }
                    },
                )
            }
        }
    }

    // 2. UI & Card Geometry
    item(key = "dev_custom_geometry") {
        if (!DeveloperCustomizationFilterState.isVisible(DeveloperCustomizationTab.GEOMETRY)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Global UI & Card Geometry",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                DevChipRow(
                    title = "UI Density Preset",
                    description = "Scale spacing, padding, and component sizes across the entire app.",
                    isTablet = isTablet,
                ) {
                    listOf(
                        0.90f to "Compact",
                        1.00f to "Standard",
                        1.08f to "Comfortable",
                    ).forEach { (scale, label) ->
                        GlassChip(
                            label = label,
                            selected = kotlin.math.abs(settings.uiDensityScale - scale) < 0.02f,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(uiDensityScale = scale) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Fine UI Scale",
                    valueLabel = "${(settings.uiDensityScale * 100).roundToInt()}%",
                    value = settings.uiDensityScale,
                    valueRange = 0.85f..1.15f,
                    isTablet = isTablet,
                    onValueChange = { scale ->
                        AppearanceSettingsRepository.update { it.copy(uiDensityScale = scale) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Poster & Card Corner Radius",
                    valueLabel = "${settings.cardRadiusDp} dp",
                    value = settings.cardRadiusDp.toFloat(),
                    valueRange = 0f..28f,
                    isTablet = isTablet,
                    onValueChange = { r ->
                        AppearanceSettingsRepository.update { it.copy(cardRadiusDp = r.roundToInt()) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Glass Card Corner Radius",
                    valueLabel = "${settings.glassCornerRadiusDp} dp",
                    value = settings.glassCornerRadiusDp.toFloat(),
                    valueRange = 8f..32f,
                    isTablet = isTablet,
                    onValueChange = { r ->
                        AppearanceSettingsRepository.update { it.copy(glassCornerRadiusDp = r.roundToInt()) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Card Border Thickness",
                    valueLabel = "${(settings.cardBorderWidthDp * 10).roundToInt() / 10f} dp",
                    value = settings.cardBorderWidthDp,
                    valueRange = 0f..2.5f,
                    isTablet = isTablet,
                    onValueChange = { w ->
                        AppearanceSettingsRepository.update { it.copy(cardBorderWidthDp = w) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Card Shadow Elevation",
                    valueLabel = "${settings.cardElevationDp} dp",
                    value = settings.cardElevationDp.toFloat(),
                    valueRange = 0f..16f,
                    isTablet = isTablet,
                    onValueChange = { e ->
                        AppearanceSettingsRepository.update { it.copy(cardElevationDp = e.roundToInt()) }
                    },
                )
            }
        }
    }

    // 3. Home & Poster Customization
    item(key = "dev_custom_home_posters") {
        if (!DeveloperCustomizationFilterState.isVisible(DeveloperCustomizationTab.HOME_POSTERS)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Home & Poster Layout",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                DevChipRow(
                    title = "Default Startup Tab",
                    description = "Choose which tab opens first when launching NavPlay.",
                    isTablet = isTablet,
                ) {
                    NavPlayLandingTab.entries.forEach { tab ->
                        GlassChip(
                            label = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                            selected = settings.defaultLandingTab == tab,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(defaultLandingTab = tab) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Home Layout Mode",
                    description = "Horizontal carousels or multi-column grid.",
                    isTablet = isTablet,
                ) {
                    NavPlayHomeLayout.entries.forEach { mode ->
                        GlassChip(
                            label = if (mode == NavPlayHomeLayout.HORIZONTAL_ROWS) "Rows" else "Grid",
                            selected = settings.homeLayoutMode == mode,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(homeLayoutMode = mode) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Row Density",
                    isTablet = isTablet,
                ) {
                    NavPlayRowDensity.entries.forEach { density ->
                        GlassChip(
                            label = density.name.lowercase().replaceFirstChar { it.uppercase() },
                            selected = settings.homeRowDensity == density,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(homeRowDensity = density) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Poster Size",
                    isTablet = isTablet,
                ) {
                    NavPlayPosterSize.entries.forEach { size ->
                        GlassChip(
                            label = size.name.lowercase().replaceFirstChar { it.uppercase() },
                            selected = settings.posterSize == size,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(posterSize = size) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Poster Aspect Ratio",
                    isTablet = isTablet,
                ) {
                    NavPlayPosterRatio.entries.forEach { ratio ->
                        GlassChip(
                            label = when (ratio) {
                                NavPlayPosterRatio.RATIO_2_3 -> "2:3 Portrait"
                                NavPlayPosterRatio.RATIO_16_9 -> "16:9 Wide"
                                NavPlayPosterRatio.SQUARE -> "1:1 Square"
                            },
                            selected = settings.posterRatio == ratio,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(posterRatio = ratio) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Poster Titles",
                    checked = settings.showTitles,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showTitles = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Rating Badges",
                    checked = settings.showRatings,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showRatings = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Hero Banner",
                    checked = settings.showHeroBanner,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showHeroBanner = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Continue Watching",
                    checked = settings.showContinueWatchingSection,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showContinueWatchingSection = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Poster Depth Effect",
                    description = "Adds 3D elevation shadow and specular rim lighting to movie posters.",
                    checked = settings.posterDepthEffectEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(posterDepthEffectEnabled = enabled) }
                    },
                )
                if (settings.posterDepthEffectEnabled) {
                    SettingsGroupDivider(isTablet = isTablet)
                    DevSliderRow(
                        title = "Poster Depth Intensity",
                        valueLabel = "${(settings.posterDepthStrength * 100f).roundToInt()}%",
                        value = settings.posterDepthStrength,
                        valueRange = 0.1f..1.0f,
                        isTablet = isTablet,
                        onValueChange = { strength ->
                            AppearanceSettingsRepository.update { it.copy(posterDepthStrength = strength) }
                        },
                    )
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Moving Poster Transitions",
                    description = "Smooth spring placement and fade animations when Home poster rows update.",
                    checked = settings.homePosterTransitionsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(homePosterTransitionsEnabled = enabled) }
                    },
                )
            }
        }
    }

    // 4. Motion & Performance
    item(key = "dev_custom_performance") {
        if (!DeveloperCustomizationFilterState.isVisible(DeveloperCustomizationTab.PERFORMANCE)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Motion & Performance",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = "Performance Mode (Reduce Transparency)",
                    description = "Disables heavy backdrop blur & specular overlays to eliminate UI lag.",
                    checked = settings.reduceTransparency,
                    isTablet = isTablet,
                    onCheckedChange = { reduce ->
                        AppearanceSettingsRepository.update { it.copy(reduceTransparency = reduce) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Enable Liquid Glass",
                    description = "Toggle frosted glass surfaces across cards and sheets.",
                    checked = settings.glassEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(glassEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Live Blur Everywhere",
                    description = "Real-time ColorOS-style backdrop blur on overlays, nav bar & sheets.",
                    checked = settings.liveBlurEverywhereEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(liveBlurEverywhereEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Player Controls Live Blur",
                    description = "Frost and blur live video behind player pills and action bars.",
                    checked = settings.playerControlsLiveBlurEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(playerControlsLiveBlurEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Player Controls Blur Radius",
                    valueLabel = "${settings.playerControlsBlurRadiusDp} dp",
                    value = settings.playerControlsBlurRadiusDp.toFloat(),
                    valueRange = 4f..32f,
                    enabled = settings.glassEnabled && settings.playerControlsLiveBlurEnabled && !settings.reduceTransparency,
                    isTablet = isTablet,
                    onValueChange = { radius ->
                        AppearanceSettingsRepository.update { it.copy(playerControlsBlurRadiusDp = radius.roundToInt()) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Drag Motion & Spring Quality",
                    description = "ColorOS fluid drag-follow tilt, spring squish & touch elasticity.",
                    isTablet = isTablet,
                ) {
                    NavPlayDragMotionQuality.entries.forEach { quality ->
                        GlassChip(
                            label = quality.label,
                            selected = settings.dragMotionQuality == quality,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(dragMotionQuality = quality) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Enable UI Animations",
                    description = "Turn off for instant snappy screen & tab transitions.",
                    checked = settings.animationsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(animationsEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Animation Speed",
                    valueLabel = "${((settings.animationSpeed * 10f).roundToInt() / 10f)}x",
                    value = settings.animationSpeed,
                    valueRange = 0.5f..2.0f,
                    enabled = settings.animationsEnabled,
                    isTablet = isTablet,
                    onValueChange = { speed ->
                        AppearanceSettingsRepository.update { it.copy(animationSpeed = speed) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Haptic Feedback",
                    description = "Tactile vibration when tapping navigation & poster actions.",
                    checked = settings.hapticFeedbackEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(hapticFeedbackEnabled = enabled) }
                    },
                )
            }
        }
    }

    // 5. Theme, Accent & Typography Overrides
    item(key = "dev_custom_overrides") {
        if (!DeveloperCustomizationFilterState.isVisible(DeveloperCustomizationTab.OVERRIDES)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Theme, Accent & Typography Overrides",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                DevChipRow(
                    title = "Active Streaming Experience",
                    description = "Quickly switch between all four OTT UI themes.",
                    isTablet = isTablet,
                ) {
                    NavPlayOttExperience.entries.forEach { exp ->
                        GlassChip(
                            label = exp.displayName,
                            selected = settings.ottExperience == exp,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(ottExperience = exp) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Override Accent in OTT Themes",
                    description = "Apply your custom accent color even when using Netflix, Prime, or Hotstar themes.",
                    checked = settings.allowAccentOverrideInOtt,
                    isTablet = isTablet,
                    onCheckedChange = { allow ->
                        AppearanceSettingsRepository.update { it.copy(allowAccentOverrideInOtt = allow) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevAccentSwatchRow(
                    selected = settings.accentPreset,
                    onSelect = { preset ->
                        AppearanceSettingsRepository.update {
                            it.copy(
                                accentPreset = preset,
                                customAccentHex = preset.primaryHex,
                                customSecondaryAccentHex = preset.secondaryHex,
                            )
                        }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevBackgroundCustomizationBlock(
                    settings = settings,
                    isTablet = isTablet,
                )
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Font Family",
                    isTablet = isTablet,
                ) {
                    NavPlayFontChoice.entries.forEach { font ->
                        GlassChip(
                            label = when (font) {
                                NavPlayFontChoice.JETBRAINS_SANS -> "JetBrains"
                                NavPlayFontChoice.SYSTEM_SANS -> "Sans"
                                NavPlayFontChoice.SYSTEM_SERIF -> "Serif"
                                NavPlayFontChoice.MONOSPACE -> "Mono"
                            },
                            selected = settings.fontChoice == font,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(fontChoice = font) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevChipRow(
                    title = "Font Weight",
                    isTablet = isTablet,
                ) {
                    NavPlayFontWeight.entries.forEach { weight ->
                        GlassChip(
                            label = weight.name.lowercase().replaceFirstChar { it.uppercase() },
                            selected = settings.fontWeightPreference == weight,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(fontWeightPreference = weight) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                DevSliderRow(
                    title = "Text Scale",
                    valueLabel = "${(settings.textScale * 100).roundToInt()}%",
                    value = settings.textScale,
                    valueRange = 0.85f..1.30f,
                    isTablet = isTablet,
                    onValueChange = { scale ->
                        AppearanceSettingsRepository.update { it.copy(textScale = scale) }
                    },
                )
            }
        }
    }

    // 6. Reset All
    item(key = "dev_custom_reset") {
        SettingsGroup(isTablet = isTablet) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Reset Developer Customizations",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Restore default navigation bar, geometry, and theme settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GlassButton(
                    variant = GlassButtonStyle.FROSTED,
                    onClick = {
                        AppearanceSettingsRepository.resetToDefault()
                        ThemeSettingsRepository.setNavBarStyle(NavBarStyle.ADAPTIVE)
                        ThemeSettingsRepository.setNavBarGlowEnabled(true)
                        ThemeSettingsRepository.setAmoled(true)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun DevSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isTablet: Boolean,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPadding = if (isTablet) 20.dp else 16.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        GlassSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DevChipRow(
    title: String,
    description: String? = null,
    isTablet: Boolean,
    chips: @Composable () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPadding = if (isTablet) 20.dp else 16.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.Medium,
        )
        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chips()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DevAccentSwatchRow(
    selected: NavPlayAccentPreset,
    onSelect: (NavPlayAccentPreset) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Accent Color Swatch",
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.Medium,
        )
                FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NavPlayAccentPreset.entries.filter { it != NavPlayAccentPreset.CUSTOM }.forEach { preset ->
                val isSelected = selected == preset
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(preset.primaryColor)
                        .border(
                            BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                            ),
                            shape = CircleShape,
                        )
                        .clickable { onSelect(preset) },
                )
            }
        }
    }
}

private val DevBackgroundPresets = listOf(
    "Obsidian" to "#0B0E17",
    "Deep Slate" to "#0F172A",
    "Cosmic Indigo" to "#110D22",
    "Charcoal" to "#141418",
    "Forest Night" to "#0A1512",
    "Crimson Dark" to "#180B12",
    "Pure Black" to "#000000",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DevBackgroundCustomizationBlock(
    settings: com.nuvio.app.core.ui.appearance.AppearanceSettings,
    isTablet: Boolean,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPadding = if (isTablet) 20.dp else 16.dp
    var hexInput by remember(settings.customBackgroundHex) {
        mutableStateOf(settings.customBackgroundHex)
    }
    var imageUrlInput by remember(settings.customBackgroundImageUrl) {
        mutableStateOf(settings.customBackgroundImageUrl)
    }

    SettingsSwitchRow(
        title = "Custom Background Color",
        description = "Override app & home page background with a custom color.",
        checked = settings.customBackgroundEnabled,
        isTablet = isTablet,
        onCheckedChange = { enabled ->
            AppearanceSettingsRepository.update { it.copy(customBackgroundEnabled = enabled) }
        },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Background Color Presets",
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            fontWeight = FontWeight.Medium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DevBackgroundPresets.forEach { (label, hex) ->
                val color = parseHexColorOrNull(hex) ?: Color(0xFF0B0E17)
                val isSelected = settings.customBackgroundEnabled &&
                    settings.customBackgroundHex.equals(hex, ignoreCase = true)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                BorderStroke(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) tokens.colors.accent else Color.White.copy(alpha = 0.28f),
                                ),
                                shape = CircleShape,
                            )
                            .clickable {
                                hexInput = hex
                                AppearanceSettingsRepository.update {
                                    it.copy(
                                        customBackgroundEnabled = true,
                                        customBackgroundHex = hex,
                                    )
                                }
                            },
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) tokens.colors.accent else tokens.colors.textMuted,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                NuvioInputField(
                    value = hexInput,
                    onValueChange = { hexInput = it },
                    placeholder = "#0B0E17",
                )
            }
            GlassButton(
                variant = GlassButtonStyle.FROSTED,
                onClick = {
                    val parsed = parseHexColorOrNull(hexInput)
                    if (parsed != null) {
                        AppearanceSettingsRepository.update {
                            it.copy(
                                customBackgroundEnabled = true,
                                customBackgroundHex = hexInput,
                            )
                        }
                    }
                },
            ) {
                Text(
                    text = "Apply",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.textPrimary,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Custom Background Image URL",
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            fontWeight = FontWeight.Medium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                NuvioInputField(
                    value = imageUrlInput,
                    onValueChange = { imageUrlInput = it },
                    placeholder = "https://example.com/wallpaper.jpg",
                )
            }
            GlassButton(
                variant = GlassButtonStyle.FROSTED,
                onClick = {
                    AppearanceSettingsRepository.update {
                        it.copy(customBackgroundImageUrl = imageUrlInput.trim())
                    }
                },
            ) {
                Text(
                    text = "Set",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.textPrimary,
                )
            }
            if (settings.customBackgroundImageUrl.isNotBlank()) {
                GlassButton(
                    variant = GlassButtonStyle.FROSTED,
                    onClick = {
                        imageUrlInput = ""
                        AppearanceSettingsRepository.update {
                            it.copy(customBackgroundImageUrl = "")
                        }
                    },
                ) {
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (settings.customBackgroundImageUrl.isNotBlank()) {
        DevSliderRow(
            title = "Background Image Visibility",
            valueLabel = "${(settings.customBackgroundImageOpacity * 100).roundToInt()}%",
            value = settings.customBackgroundImageOpacity,
            valueRange = 0.10f..0.85f,
            isTablet = isTablet,
            onValueChange = { opacity ->
                AppearanceSettingsRepository.update { it.copy(customBackgroundImageOpacity = opacity) }
            },
        )
    }
}
