package com.nuvio.app.features.settings
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.appearance.AppearanceSettings
import com.nuvio.app.core.ui.appearance.AppearanceSettingsRepository
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayAccentPreset
import com.nuvio.app.core.ui.appearance.NavPlayButtonSize
import com.nuvio.app.core.ui.appearance.NavPlayContentRegion
import com.nuvio.app.core.ui.appearance.NavPlayFontChoice
import com.nuvio.app.core.ui.appearance.NavPlayFontWeight
import com.nuvio.app.core.ui.appearance.NavPlayHomeLayout
import com.nuvio.app.core.ui.appearance.NavPlayLandingTab
import com.nuvio.app.core.ui.appearance.NavPlayNavBarAppearance
import com.nuvio.app.core.ui.appearance.NavPlayPlayerLayout
import com.nuvio.app.core.ui.appearance.NavPlayPosterRatio
import com.nuvio.app.core.ui.appearance.NavPlayPosterSize
import com.nuvio.app.core.ui.appearance.NavPlayRowDensity
import com.nuvio.app.core.ui.appearance.NavPlayThemeMode
import com.nuvio.app.core.ui.appearance.PlatformAppearanceSupport
import com.nuvio.app.core.ui.appearance.normalizeHexColorOrDefault
import com.nuvio.app.core.ui.appearance.parseHexColorOrNull
import com.nuvio.app.core.ui.appearance.toHexRgbString
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassButtonStyle
import com.nuvio.app.core.ui.glass.GlassChip
import com.nuvio.app.core.ui.glass.GlassDialog
import com.nuvio.app.core.ui.glass.GlassSlider
import com.nuvio.app.core.ui.glass.GlassSurface
import com.nuvio.app.core.ui.glass.GlassTextField
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.nuvio
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class AppearanceStudioCategory(
    val label: String,
    val fullTitle: String,
    val icon: ImageVector,
) {
    ALL("All", "All Sections", Icons.Rounded.GridView),
    THEME("Theme", "Surface & Accent", Icons.Rounded.Palette),
    GLASS("Glass", "Liquid Glass", Icons.Rounded.AutoAwesome),
    MOTION("Motion", "Motion & Haptics", Icons.Rounded.Bolt),
    LAYOUT("Layout", "Layout & Home", Icons.Rounded.Dashboard),
    TEXT("Type", "Typography", Icons.Rounded.TextFields),
    PLAYER("Player", "Player HUD", Icons.Rounded.PlayCircle),
    BACKUP("Backup", "Backup & Reset", Icons.Rounded.Backup),
}

private object AppearanceStudioFilterState {
    var selected by mutableStateOf(AppearanceStudioCategory.THEME)
    fun isVisible(category: AppearanceStudioCategory): Boolean =
        selected == AppearanceStudioCategory.ALL || selected == category
}

/**
 * NavPlay Appearance Studio sections injected inside [appearanceSettingsContent].
 * Updates [AppearanceSettingsRepository] directly so every screen reacts in real time.
 */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.navPlayAppearanceStudioSections(
    isTablet: Boolean,
    onAmoledToggle: (Boolean) -> Unit,
    onOpenLiquidGlassClick: () -> Unit = {},
) {
    item(key = "navplay_studio_category_bar") {
        SettingsSection(
            title = "Appearance Categories",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                AppearanceCategoryGrid(
                    selected = AppearanceStudioFilterState.selected,
                    isTablet = isTablet,
                    onSelect = { AppearanceStudioFilterState.selected = it },
                )
            }
        }
    }

    // 1. NavPlay Theme Mode & Accent Studio
    item(key = "navplay_studio_theme_accent") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.THEME)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "NavPlay Surface & Accent",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsChipRow(
                    title = "Background Mode",
                    description = "Choose System adaptive, Light, Dark, or true AMOLED Black.",
                    isTablet = isTablet,
                ) {
                    NavPlayThemeMode.entries.forEach { mode ->
                        GlassChip(
                            label = mode.displayLabel(),
                            selected = settings.themeMode == mode,
                            onClick = {
                                AppearanceSettingsRepository.update { current ->
                                    current.copy(themeMode = mode)
                                }
                                onAmoledToggle(mode == NavPlayThemeMode.AMOLED_BLACK)
                            },
                        )
                    }
                }

                if (PlatformAppearanceSupport.supportsDynamicColor) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = "Android Dynamic Color",
                        description = "Blend Material You wallpaper colors into NavPlay surfaces.",
                        checked = settings.useDynamicColor,
                        isTablet = isTablet,
                        onCheckedChange = { enabled ->
                            AppearanceSettingsRepository.update { it.copy(useDynamicColor = enabled) }
                        },
                    )
                }

                SettingsGroupDivider(isTablet = isTablet)
                AccentPresetPickerRow(
                    settings = settings,
                    isTablet = isTablet,
                )

                AnimatedVisibility(visible = settings.accentPreset == NavPlayAccentPreset.CUSTOM) {
                    Column {
                        SettingsGroupDivider(isTablet = isTablet)
                        CustomAccentColorEditor(
                            settings = settings,
                            isTablet = isTablet,
                        )
                    }
                }
            }
        }
    }

    // 2. Liquid Glass Studio
    item(key = "navplay_studio_liquid_glass") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.GLASS)) return@item
        val settings = LocalAppearanceSettings.current
        val lg = settings.liquidGlass
        SettingsSection(
            title = "Liquid Glass Studio",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                LiquidGlassLivePreview(
                    settings = settings,
                    isTablet = isTablet,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = "Open Full Liquid Glass Studio",
                    description = "Interactive Navbar & glass preview, refraction, lens speed, and reset controls",
                    icon = Icons.Rounded.AutoAwesome,
                    isTablet = isTablet,
                    onClick = onOpenLiquidGlassClick,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Enable Liquid Glass",
                    description = "Translucent clear optical glass materials, refraction, and specular edge lighting.",
                    checked = lg.enabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(enabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Reduce Transparency",
                    description = "Increase surface solidity for higher contrast readability.",
                    checked = settings.reduceTransparency,
                    enabled = lg.enabled,
                    isTablet = isTablet,
                    onCheckedChange = { reduce ->
                        AppearanceSettingsRepository.update { it.copy(reduceTransparency = reduce) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Glass Strength",
                    valueLabel = "${(lg.glassStrength * 100).roundToInt()}%",
                    value = lg.glassStrength,
                    valueRange = 0f..1f,
                    enabled = lg.enabled && !settings.reduceTransparency,
                    isTablet = isTablet,
                    onValueChange = { strength ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(glassStrength = strength) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Transparency",
                    valueLabel = "${(lg.transparency * 100).roundToInt()}%",
                    value = lg.transparency,
                    valueRange = 0f..1f,
                    enabled = lg.enabled && !settings.reduceTransparency,
                    isTablet = isTablet,
                    onValueChange = { transp ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(transparency = transp) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Refraction",
                    valueLabel = "${(lg.refraction * 100).roundToInt()}%",
                    value = lg.refraction,
                    valueRange = 0f..1f,
                    enabled = lg.enabled && !settings.reduceTransparency,
                    isTablet = isTablet,
                    onValueChange = { refr ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(refraction = refr) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Edge Glow",
                    valueLabel = "${(lg.edgeGlow * 100).roundToInt()}%",
                    value = lg.edgeGlow,
                    valueRange = 0f..1f,
                    enabled = lg.enabled && !settings.reduceTransparency,
                    isTablet = isTablet,
                    onValueChange = { glow ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(edgeGlow = glow) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Background Blur",
                    valueLabel = "${(lg.backgroundBlur * 100).roundToInt()}%",
                    value = lg.backgroundBlur,
                    valueRange = 0f..1f,
                    enabled = lg.enabled && !settings.reduceTransparency,
                    isTablet = isTablet,
                    onValueChange = { blur ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(backgroundBlur = blur) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Corner Radius",
                    valueLabel = "${(lg.cornerRadius * 100).roundToInt()}%",
                    value = lg.cornerRadius,
                    valueRange = 0f..1f,
                    enabled = lg.enabled,
                    isTablet = isTablet,
                    onValueChange = { radius ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(cornerRadius = radius) }
                    },
                )
            }
        }
    }

    // 3. Animations & Motion
    item(key = "navplay_studio_motion") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.MOTION)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Motion & Haptics",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = "Enable Animations",
                    description = "Fluid springs, card press physics, and screen transitions.",
                    checked = settings.animationsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(animationsEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Animation Speed",
                    valueLabel = "${formatOneDecimal(settings.animationSpeed)}x",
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
                    title = "Respect System Reduced Motion",
                    description = "Honor OS accessibility motion preferences automatically.",
                    checked = settings.respectReducedMotion,
                    isTablet = isTablet,
                    onCheckedChange = { respect ->
                        AppearanceSettingsRepository.update { it.copy(respectReducedMotion = respect) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Fade Transitions",
                    description = "Smooth cross-fades across tabs and hero artwork.",
                    checked = settings.fadeTransitions,
                    enabled = settings.animationsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { fade ->
                        AppearanceSettingsRepository.update { it.copy(fadeTransitions = fade) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Slide Transitions",
                    description = "Directional push/pop motion when browsing details and sheets.",
                    checked = settings.slideTransitions,
                    enabled = settings.animationsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { slide ->
                        AppearanceSettingsRepository.update { it.copy(slideTransitions = slide) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Shared Poster Transitions",
                    description = "Morph selected posters smoothly into detail views.",
                    checked = settings.sharedElementTransitions,
                    enabled = settings.animationsEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { shared ->
                        AppearanceSettingsRepository.update { it.copy(sharedElementTransitions = shared) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Tactile Haptics",
                    description = "Subtle haptic clicks on glass buttons and navigation controls.",
                    checked = settings.hapticFeedbackEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { haptics ->
                        AppearanceSettingsRepository.update { it.copy(hapticFeedbackEnabled = haptics) }
                    },
                )
            }
        }
    }

    // 4. Layout & Navigation
    item(key = "navplay_studio_layout") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.LAYOUT)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Layout & Posters",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsChipRow(
                    title = "Navigation Bar Style",
                    description = "Customize the main bottom dock or pill bar style.",
                    isTablet = isTablet,
                ) {
                    NavPlayNavBarAppearance.entries.forEach { navStyle ->
                        GlassChip(
                            label = navStyle.displayLabel(),
                            selected = settings.navBarAppearance == navStyle,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(navBarAppearance = navStyle) }
                                val mappedNavStyle = when (navStyle) {
                                    NavPlayNavBarAppearance.LIQUID_GLASS -> com.nuvio.app.features.settings.NavBarStyle.LIQUID
                                    NavPlayNavBarAppearance.FLOATING_GLASS -> com.nuvio.app.features.settings.NavBarStyle.EXPANDED
                                    NavPlayNavBarAppearance.COMPACT_PILL -> com.nuvio.app.features.settings.NavBarStyle.COMPACT
                                    NavPlayNavBarAppearance.CLASSIC_DOCK -> com.nuvio.app.features.settings.NavBarStyle.CLASSIC
                                }
                                com.nuvio.app.features.settings.ThemeSettingsRepository.setNavBarStyle(mappedNavStyle)
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Navigation Labels",
                    description = "Display tab names below navigation icons.",
                    checked = settings.showNavBarLabels,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showNavBarLabels = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsChipRow(
                    title = "Home Catalog Layout",
                    description = "Switch between horizontal carousels and multi-column grids.",
                    isTablet = isTablet,
                ) {
                    NavPlayHomeLayout.entries.forEach { layoutMode ->
                        GlassChip(
                            label = layoutMode.displayLabel(),
                            selected = settings.homeLayoutMode == layoutMode,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(homeLayoutMode = layoutMode) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsChipRow(
                    title = "Catalog Density",
                    description = "Adjust spacing between rows and poster shelves.",
                    isTablet = isTablet,
                ) {
                    NavPlayRowDensity.entries.forEach { density ->
                        GlassChip(
                            label = density.displayLabel(),
                            selected = settings.homeRowDensity == density,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(homeRowDensity = density) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsChipRow(
                    title = "Poster Card Size",
                    description = "Scale poster artwork across Home, Search, and Library.",
                    isTablet = isTablet,
                ) {
                    NavPlayPosterSize.entries.forEach { size ->
                        GlassChip(
                            label = size.displayLabel(),
                            selected = settings.posterSize == size,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(posterSize = size) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsChipRow(
                    title = "Poster Aspect Ratio",
                    description = "Choose theatrical 2:3 posters, widescreen 16:9, or square tiles.",
                    isTablet = isTablet,
                ) {
                    NavPlayPosterRatio.entries.forEach { ratio ->
                        GlassChip(
                            label = ratio.displayLabel(),
                            selected = settings.posterRatio == ratio,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(posterRatio = ratio) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Poster Corner Radius",
                    valueLabel = "${settings.cardRadiusDp} dp",
                    value = settings.cardRadiusDp.toFloat(),
                    valueRange = 4f..28f,
                    isTablet = isTablet,
                    onValueChange = { radius ->
                        AppearanceSettingsRepository.update { it.copy(cardRadiusDp = radius.roundToInt()) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Poster Ratings",
                    description = "Display glass rating badges on media artwork.",
                    checked = settings.showRatings,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showRatings = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Poster Titles",
                    description = "Display titles underneath posters on shelves and grids.",
                    checked = settings.showTitles,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showTitles = show) }
                    },
                )
            }
        }
    }

    // 5. Typography
    item(key = "navplay_studio_typography") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.TEXT)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Typography",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsChipRow(
                    title = "Font Family",
                    description = "Applies across headlines, metadata, and menus.",
                    isTablet = isTablet,
                ) {
                    NavPlayFontChoice.entries.forEach { choice ->
                        GlassChip(
                            label = choice.displayLabel(),
                            selected = settings.fontChoice == choice,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(fontChoice = choice) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsChipRow(
                    title = "Font Weight",
                    description = "Tune overall stroke thickness for display & body text.",
                    isTablet = isTablet,
                ) {
                    NavPlayFontWeight.entries.forEach { weight ->
                        GlassChip(
                            label = weight.displayLabel(),
                            selected = settings.fontWeightPreference == weight,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(fontWeightPreference = weight) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Text Scale",
                    valueLabel = "${(settings.textScale * 100).roundToInt()}%",
                    value = settings.textScale,
                    valueRange = 0.85f..1.30f,
                    isTablet = isTablet,
                    onValueChange = { scale ->
                        AppearanceSettingsRepository.update { it.copy(textScale = scale) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                val tokens = MaterialTheme.nuvio
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "NavPlay Cinema Typography Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.colors.textPrimary,
                    )
                    Text(
                        text = "Powered by flexible addons, calibrated HDR playback, and crisp Liquid Glass surfaces.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                }
            }
        }
    }

    // 6. Home Customization
    item(key = "navplay_studio_home") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.LAYOUT)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Home Experience",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsChipRow(
                    title = "Default Landing Tab",
                    description = "Choose which tab opens first when launching NavPlay.",
                    isTablet = isTablet,
                ) {
                    NavPlayLandingTab.entries.forEach { tab ->
                        GlassChip(
                            label = tab.displayLabel(),
                            selected = settings.defaultLandingTab == tab,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(defaultLandingTab = tab) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsChipRow(
                    title = "Home Content & Region",
                    description = "Curate & sort Home posters by region/language using TMDB (including dubbed hits).",
                    isTablet = isTablet,
                    footer = settings.contentRegion.subtitle,
                ) {
                    NavPlayContentRegion.entries.forEach { region ->
                        GlassChip(
                            label = region.displayName,
                            selected = settings.contentRegion == region,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(contentRegion = region) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Hero Banner",
                    description = "Feature cinematic spotlight artwork at the top of Home.",
                    checked = settings.showHeroBanner,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showHeroBanner = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Continue Watching",
                    description = "Keep in-progress movies and episodes pinned near the top.",
                    checked = settings.showContinueWatchingSection,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(showContinueWatchingSection = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "3D Scroll Depth Effects",
                    description = "Apply subtle 3D CoverFlow perspective tilt to home rails while scrolling.",
                    checked = settings.home3dScrollDepthEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(home3dScrollDepthEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "3D Scroll Depth Intensity",
                    valueLabel = "${(settings.home3dScrollIntensity * 100).roundToInt()}%",
                    value = settings.home3dScrollIntensity,
                    valueRange = 0.0f..1.50f,
                    isTablet = isTablet,
                    onValueChange = { intensity ->
                        AppearanceSettingsRepository.update { it.copy(home3dScrollIntensity = intensity) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "3D Hero Parallax",
                    description = "Recede and tilt the spotlight hero banner in 3D as you scroll down.",
                    checked = settings.homeHeroParallaxEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(homeHeroParallaxEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "3D Poster Card Depth",
                    description = "Add 3D foreground/background separation to poster artwork.",
                    checked = settings.posterDepthEffectEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(posterDepthEffectEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Poster Depth Strength",
                    valueLabel = "${(settings.posterDepthStrength * 100).roundToInt()}%",
                    value = settings.posterDepthStrength,
                    valueRange = 0.0f..1.0f,
                    isTablet = isTablet,
                    onValueChange = { strength ->
                        AppearanceSettingsRepository.update { it.copy(posterDepthStrength = strength) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "3D Long-Press Swipe",
                    description = "Tilt and swipe left/right between posters in 3D when long-pressing.",
                    checked = settings.posterMenu3dSwipeEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(posterMenu3dSwipeEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Long-Press 3D Tilt Angle",
                    valueLabel = "${settings.posterMenu3dTiltDegrees.roundToInt()}°",
                    value = settings.posterMenu3dTiltDegrees,
                    valueRange = 8f..40f,
                    isTablet = isTablet,
                    onValueChange = { deg ->
                        AppearanceSettingsRepository.update { it.copy(posterMenu3dTiltDegrees = deg) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Long-Press Background Blur",
                    description = "Blur the Home screen behind the long-pressed poster overlay.",
                    checked = settings.posterMenuBlurEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.update { it.copy(posterMenuBlurEnabled = enabled) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Long-Press Backdrop Dim",
                    valueLabel = "${(settings.posterMenuDimOpacity * 100).roundToInt()}%",
                    value = settings.posterMenuDimOpacity,
                    valueRange = 0.15f..0.90f,
                    isTablet = isTablet,
                    onValueChange = { dim ->
                        AppearanceSettingsRepository.update { it.copy(posterMenuDimOpacity = dim) }
                    },
                )
                if (settings.hiddenHomeSections.isNotEmpty()) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = "Restore Hidden Home Sections",
                        description = "${settings.hiddenHomeSections.size} section(s) currently hidden",
                        icon = Icons.Rounded.Refresh,
                        isTablet = isTablet,
                        onClick = {
                            AppearanceSettingsRepository.update { it.copy(hiddenHomeSections = emptySet()) }
                        },
                    )
                }
            }
        }
    }

    // 7. Player Visual Customization
    item(key = "navplay_studio_player") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.PLAYER)) return@item
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Player Overlay Appearance",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsChipRow(
                    title = "Player Control Style",
                    description = "Visual layout only — underlying playback engines stay unchanged.",
                    isTablet = isTablet,
                ) {
                    NavPlayPlayerLayout.entries.forEach { layout ->
                        GlassChip(
                            label = layout.displayLabel(),
                            selected = settings.playerControlLayout == layout,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(playerControlLayout = layout) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsChipRow(
                    title = "Player Button Size",
                    description = "Scale center transport controls and action pills.",
                    isTablet = isTablet,
                ) {
                    NavPlayButtonSize.entries.forEach { size ->
                        GlassChip(
                            label = size.displayLabel(),
                            selected = settings.playerButtonSize == size,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(playerButtonSize = size) }
                            },
                        )
                    }
                }
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Player Glass Opacity",
                    valueLabel = "${(settings.playerGlassOpacity * 100).roundToInt()}%",
                    value = settings.playerGlassOpacity,
                    valueRange = 0.15f..0.95f,
                    isTablet = isTablet,
                    onValueChange = { opacity ->
                        AppearanceSettingsRepository.update { it.copy(playerGlassOpacity = opacity) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Player Glass Clarity",
                    valueLabel = "${(settings.playerGlassClarity * 100).roundToInt()}%",
                    value = settings.playerGlassClarity,
                    valueRange = 0.04f..0.40f,
                    isTablet = isTablet,
                    onValueChange = { clarity ->
                        AppearanceSettingsRepository.update { it.copy(playerGlassClarity = clarity) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Player Rim Specular",
                    valueLabel = "${(settings.playerGlassRimIntensity * 100).roundToInt()}%",
                    value = settings.playerGlassRimIntensity,
                    valueRange = 0.15f..0.90f,
                    isTablet = isTablet,
                    onValueChange = { rim ->
                        AppearanceSettingsRepository.update { it.copy(playerGlassRimIntensity = rim) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Player Drag & Spring Physics",
                    valueLabel = "${(settings.playerGlassDragIntensity * 100).roundToInt()}%",
                    value = settings.playerGlassDragIntensity,
                    valueRange = 0.0f..1.50f,
                    isTablet = isTablet,
                    onValueChange = { drag ->
                        AppearanceSettingsRepository.update { it.copy(playerGlassDragIntensity = drag) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                StudioSliderRow(
                    title = "Player Edge Margin",
                    valueLabel = "${settings.playerEdgeMarginDp} dp",
                    value = settings.playerEdgeMarginDp.toFloat(),
                    valueRange = 6f..32f,
                    isTablet = isTablet,
                    onValueChange = { margin ->
                        AppearanceSettingsRepository.update { it.copy(playerEdgeMarginDp = margin.roundToInt()) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Skip +/- Seek Buttons",
                    description = "Display quick backward/forward buttons beside Play/Pause.",
                    checked = settings.playerShowSeekButtons,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(playerShowSeekButtons = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Playback Speed Pill",
                    description = "Display quick speed adjustment inside player controls.",
                    checked = settings.playerShowSpeedButton,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(playerShowSpeedButton = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Screen Lock Button",
                    description = "Allow locking touch gestures during fullscreen playback.",
                    checked = settings.playerShowLockButton,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(playerShowLockButton = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Chapter Marks",
                    description = "Highlight chapter boundaries directly on the seek timeline.",
                    checked = settings.playerShowChapterMarks,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(playerShowChapterMarks = show) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Show Title & Episode Header",
                    description = "Show series/movie metadata while controls are visible.",
                    checked = settings.playerShowOverlayMetadata,
                    isTablet = isTablet,
                    onCheckedChange = { show ->
                        AppearanceSettingsRepository.update { it.copy(playerShowOverlayMetadata = show) }
                    },
                )
            }
        }
    }

    // 8. Export / Import & Reset
    item(key = "navplay_studio_backup") {
        if (!AppearanceStudioFilterState.isVisible(AppearanceStudioCategory.BACKUP)) return@item
        var showExportDialog by remember { mutableStateOf(false) }
        var showImportDialog by remember { mutableStateOf(false) }
        var showResetDialog by remember { mutableStateOf(false) }

        SettingsSection(
            title = "Appearance Backup & Reset",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = "Export Appearance Theme (JSON)",
                    description = "Copy your glass, color, layout, and player preset as JSON.",
                    icon = Icons.Rounded.Upload,
                    isTablet = isTablet,
                    onClick = { showExportDialog = true },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = "Import Appearance Theme (JSON)",
                    description = "Apply a shared or saved NavPlay theme configuration.",
                    icon = Icons.Rounded.Download,
                    isTablet = isTablet,
                    onClick = { showImportDialog = true },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = "Reset to NavPlay Defaults",
                    description = "Restore AMOLED Black, Electric Violet, and default Liquid Glass.",
                    icon = Icons.Rounded.Refresh,
                    isTablet = isTablet,
                    onClick = { showResetDialog = true },
                )
            }
        }

        if (showExportDialog) {
            AppearanceExportDialog(
                onDismiss = { showExportDialog = false },
            )
        }
        if (showImportDialog) {
            AppearanceImportDialog(
                onDismiss = { showImportDialog = false },
            )
        }
        if (showResetDialog) {
            AppearanceResetDialog(
                onConfirmReset = {
                    AppearanceSettingsRepository.resetToDefault()
                    onAmoledToggle(true)
                    showResetDialog = false
                },
                onDismiss = { showResetDialog = false },
            )
        }
    }
}

@Composable
private fun LiquidGlassLivePreview(
    settings: AppearanceSettings,
    isTablet: Boolean,
) {
    val tokens = MaterialTheme.nuvio
    val glassStyle = LocalGlassStyle.current
    val horizontalPad = if (isTablet) 20.dp else 16.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 14.dp)
            .clip(RoundedCornerShape(settings.glassCornerRadiusDp.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        settings.resolvedPrimaryAccentColor().copy(alpha = 0.45f),
                        Color(0xFF0A0F1E),
                        settings.resolvedSecondaryAccentColor().copy(alpha = 0.40f),
                    ),
                ),
            )
            .padding(14.dp),
    ) {
        GlassSurface(
            style = glassStyle,
            useBackdropBlur = false,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = tokens.colors.accentStrong,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "NavPlay Liquid Glass Preview",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = if (settings.liquidGlass.enabled) {
                            "Strength ${(settings.liquidGlass.glassStrength * 100).roundToInt()}% • Transp ${(settings.liquidGlass.transparency * 100).roundToInt()}% • Blur ${(settings.liquidGlass.backgroundBlur * 100).roundToInt()}%"
                        } else {
                            "Solid surface mode (Liquid Glass disabled)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                GlassChip(
                    label = settings.accentPreset.displayName,
                    selected = true,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPresetPickerRow(
    settings: AppearanceSettings,
    isTablet: Boolean,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPad = if (isTablet) 20.dp else 16.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = tokens.colors.accentStrong,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Accent Palette",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                text = "Active: ${settings.accentPreset.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NavPlayAccentPreset.entries.forEach { preset ->
                val selected = settings.accentPreset == preset
                val primary = if (preset == NavPlayAccentPreset.CUSTOM) {
                    parseHexColorOrNull(settings.customAccentHex) ?: preset.primaryColor
                } else {
                    preset.primaryColor
                }
                val secondary = if (preset == NavPlayAccentPreset.CUSTOM) {
                    parseHexColorOrNull(settings.customSecondaryAccentHex) ?: preset.secondaryColor
                } else {
                    preset.secondaryColor
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) primary.copy(alpha = 0.22f) else tokens.colors.surfaceCard.copy(alpha = 0.55f),
                        )
                        .border(
                            BorderStroke(
                                width = if (selected) 1.5.dp else 0.75.dp,
                                color = if (selected) primary else tokens.colors.borderSubtle,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .liquidTouch{
                            AppearanceSettingsRepository.update { current ->
                                current.copy(
                                    accentPreset = preset,
                                    useDynamicColor = false,
                                )
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(primary, secondary))),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) tokens.colors.textPrimary else tokens.colors.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomAccentColorEditor(
    settings: AppearanceSettings,
    isTablet: Boolean,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPad = if (isTablet) 20.dp else 16.dp
    val currentPrimary = remember(settings.customAccentHex) {
        parseHexColorOrNull(settings.customAccentHex) ?: NavPlayAccentPreset.ELECTRIC_VIOLET.primaryColor
    }
    val initialHsv = remember(currentPrimary) { colorToHsv(currentPrimary) }
    var hue by remember(currentPrimary) { mutableStateOf(initialHsv[0]) }
    var saturation by remember(currentPrimary) { mutableStateOf(initialHsv[1]) }
    var brightness by remember(currentPrimary) { mutableStateOf(initialHsv[2]) }
    var primaryHexInput by remember(settings.customAccentHex) { mutableStateOf(settings.customAccentHex) }
    var secondaryHexInput by remember(settings.customSecondaryAccentHex) { mutableStateOf(settings.customSecondaryAccentHex) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val bgLum = tokens.colors.background.luminance()
        val accentLum = currentPrimary.luminance()
        val contrastRatio = (maxOf(bgLum, accentLum) + 0.05f) / (minOf(bgLum, accentLum) + 0.05f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Custom Accent Mixer",
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (contrastRatio < 3.0f) {
                    "Low contrast (${((contrastRatio * 10).roundToInt() / 10f)}:1)"
                } else {
                    "Contrast ${((contrastRatio * 10).roundToInt() / 10f)}:1"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (contrastRatio < 3.0f) Color(0xFFF59E0B) else tokens.colors.textMuted,
            )
        }
        Text(
            text = "Hue (${hue.roundToInt()}°)",
            style = MaterialTheme.typography.labelMedium,
            color = tokens.colors.textSecondary,
        )
        GlassSlider(
            value = hue,
            valueRange = 0f..360f,
            onValueChange = { newHue ->
                hue = newHue
                val hex = hsvToColor(newHue, saturation, brightness).toHexRgbString()
                primaryHexInput = hex
                AppearanceSettingsRepository.update { it.copy(customAccentHex = hex) }
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Saturation",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.textSecondary,
                )
                GlassSlider(
                    value = saturation,
                    valueRange = 0.2f..1f,
                    onValueChange = { newSat ->
                        saturation = newSat
                        val hex = hsvToColor(hue, newSat, brightness).toHexRgbString()
                        primaryHexInput = hex
                        AppearanceSettingsRepository.update { it.copy(customAccentHex = hex) }
                    },
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Brightness",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.textSecondary,
                )
                GlassSlider(
                    value = brightness,
                    valueRange = 0.35f..1f,
                    onValueChange = { newVal ->
                        brightness = newVal
                        val hex = hsvToColor(hue, saturation, newVal).toHexRgbString()
                        primaryHexInput = hex
                        AppearanceSettingsRepository.update { it.copy(customAccentHex = hex) }
                    },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Primary Hex", style = MaterialTheme.typography.labelSmall, color = tokens.colors.textMuted)
                GlassTextField(
                    value = primaryHexInput,
                    onValueChange = { text ->
                        primaryHexInput = text
                        if (parseHexColorOrNull(text) != null) {
                            val normalized = normalizeHexColorOrDefault(text, settings.customAccentHex)
                            AppearanceSettingsRepository.update { it.copy(customAccentHex = normalized) }
                        }
                    },
                    placeholder = "#9D4EDD",
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Secondary Hex", style = MaterialTheme.typography.labelSmall, color = tokens.colors.textMuted)
                GlassTextField(
                    value = secondaryHexInput,
                    onValueChange = { text ->
                        secondaryHexInput = text
                        if (parseHexColorOrNull(text) != null) {
                            val normalized = normalizeHexColorOrDefault(text, settings.customSecondaryAccentHex)
                            AppearanceSettingsRepository.update { it.copy(customSecondaryAccentHex = normalized) }
                        }
                    },
                    placeholder = "#38BDF8",
                )
            }
        }
    }
}

@Composable
private fun StudioSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isTablet: Boolean,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPad = if (isTablet) 20.dp else 16.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) tokens.colors.textPrimary else tokens.colors.textMuted,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) tokens.colors.accentStrong else tokens.colors.textMuted,
                fontWeight = FontWeight.SemiBold,
            )
        }
        com.nuvio.app.core.ui.glass.LiquidGlassSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            showValueText = false,
        )
    }
}

@Composable
private fun AppearanceExportDialog(
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val clipboard = LocalClipboardManager.current
    val exportedJson = remember { AppearanceSettingsRepository.exportToJson() }
    var copied by remember { mutableStateOf(false) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Export NavPlay Theme",
        subtitle = "Share or back up your complete visual configuration.",
        actions = {
            GlassButton(
                onClick = onDismiss,
                variant = GlassButtonStyle.SUBTLE,
            ) {
                Text("Close", color = tokens.colors.textPrimary)
            }
            GlassButton(
                onClick = {
                    clipboard.setText(AnnotatedString(exportedJson))
                    copied = true
                },
                variant = GlassButtonStyle.ACCENT_GRADIENT,
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (copied) "Copied" else "Copy JSON", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.colors.surfaceCard.copy(alpha = 0.6f))
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(
                text = exportedJson,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = tokens.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun AppearanceImportDialog(
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val clipboard = LocalClipboardManager.current
    var inputJson by remember { mutableStateOf(clipboard.getText()?.text.orEmpty()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Import NavPlay Theme",
        subtitle = "Paste an exported NavPlay Appearance JSON configuration.",
        actions = {
            GlassButton(
                onClick = onDismiss,
                variant = GlassButtonStyle.SUBTLE,
            ) {
                Text("Cancel", color = tokens.colors.textPrimary)
            }
            GlassButton(
                onClick = {
                    val result = AppearanceSettingsRepository.importFromJson(inputJson)
                    if (result.isSuccess) {
                        onDismiss()
                    } else {
                        errorMessage = result.exceptionOrNull()?.message ?: "Invalid appearance JSON."
                    }
                },
                variant = GlassButtonStyle.ACCENT_GRADIENT,
            ) {
                Text("Apply Theme", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        GlassTextField(
            value = inputJson,
            onValueChange = {
                inputJson = it
                errorMessage = null
            },
            placeholder = "{ \"app\": \"NavPlay\", ... }",
            singleLine = false,
            modifier = Modifier.height(160.dp),
        )
        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.danger,
            )
        }
    }
}

@Composable
private fun AppearanceResetDialog(
    onConfirmReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Reset Appearance?",
        subtitle = "This restores NavPlay defaults (AMOLED Black, Electric Violet, Liquid Glass, default layout and typography).",
        actions = {
            GlassButton(
                onClick = onDismiss,
                variant = GlassButtonStyle.SUBTLE,
            ) {
                Text("Cancel", color = tokens.colors.textPrimary)
            }
            GlassButton(
                onClick = onConfirmReset,
                variant = GlassButtonStyle.ACCENT_GRADIENT,
            ) {
                Text("Reset", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Text(
            text = "Your addons, library, accounts, and playback preferences will remain untouched.",
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
        )
    }
}

private fun NavPlayThemeMode.displayLabel(): String = when (this) {
    NavPlayThemeMode.SYSTEM -> "System"
    NavPlayThemeMode.LIGHT -> "Light"
    NavPlayThemeMode.DARK -> "Dark"
    NavPlayThemeMode.AMOLED_BLACK -> "AMOLED Black"
}

private fun NavPlayNavBarAppearance.displayLabel(): String = when (this) {
    NavPlayNavBarAppearance.LIQUID_GLASS -> "Liquid"
    NavPlayNavBarAppearance.FLOATING_GLASS -> "Floating Glass"
    NavPlayNavBarAppearance.COMPACT_PILL -> "Compact Pill"
    NavPlayNavBarAppearance.CLASSIC_DOCK -> "Classic Dock"
}

private fun NavPlayHomeLayout.displayLabel(): String = when (this) {
    NavPlayHomeLayout.HORIZONTAL_ROWS -> "Rows"
    NavPlayHomeLayout.GRID -> "Grid"
}

private fun NavPlayRowDensity.displayLabel(): String = when (this) {
    NavPlayRowDensity.COMPACT -> "Compact"
    NavPlayRowDensity.STANDARD -> "Standard"
    NavPlayRowDensity.SPACIOUS -> "Spacious"
}

private fun NavPlayPosterSize.displayLabel(): String = when (this) {
    NavPlayPosterSize.SMALL -> "Small"
    NavPlayPosterSize.MEDIUM -> "Medium"
    NavPlayPosterSize.LARGE -> "Large"
}

private fun NavPlayPosterRatio.displayLabel(): String = when (this) {
    NavPlayPosterRatio.RATIO_2_3 -> "2:3"
    NavPlayPosterRatio.RATIO_16_9 -> "16:9"
    NavPlayPosterRatio.SQUARE -> "1:1"
}

private fun NavPlayFontChoice.displayLabel(): String = when (this) {
    NavPlayFontChoice.JETBRAINS_SANS -> "Modern Sans"
    NavPlayFontChoice.SYSTEM_SANS -> "System Sans"
    NavPlayFontChoice.SYSTEM_SERIF -> "Editorial Serif"
    NavPlayFontChoice.MONOSPACE -> "Mono"
}

private fun NavPlayFontWeight.displayLabel(): String = when (this) {
    NavPlayFontWeight.LIGHT -> "Light"
    NavPlayFontWeight.REGULAR -> "Regular"
    NavPlayFontWeight.MEDIUM -> "Medium"
    NavPlayFontWeight.BOLD -> "Bold"
}

private fun NavPlayLandingTab.displayLabel(): String = when (this) {
    NavPlayLandingTab.HOME -> "Home"
    NavPlayLandingTab.SEARCH -> "Search"
    NavPlayLandingTab.LIVE -> "Live"
    NavPlayLandingTab.LIBRARY -> "Library"
}

private fun NavPlayPlayerLayout.displayLabel(): String = when (this) {
    NavPlayPlayerLayout.MODERN_GLASS -> "Modern Glass"
    NavPlayPlayerLayout.COMPACT_MINIMAL -> "Minimal"
    NavPlayPlayerLayout.LEGACY -> "Classic"
}

private fun NavPlayButtonSize.displayLabel(): String = when (this) {
    NavPlayButtonSize.SMALL -> "Small"
    NavPlayButtonSize.MEDIUM -> "Medium"
    NavPlayButtonSize.LARGE -> "Large"
}

private fun formatOneDecimal(value: Float): String {
    val tenths = (value * 10f).roundToInt()
    val whole = tenths / 10
    val frac = abs(tenths % 10)
    return "$whole.$frac"
}

private fun colorToHsv(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val h = when {
        delta < 1e-5f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = if (max < 1e-5f) 0f else delta / max
    val v = max
    return floatArrayOf(h, s, v)
}

private fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
    val c = value * saturation
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = value - c
    val (rp, gp, bp) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(red = rp + m, green = gp + m, blue = bp + m, alpha = 1f)
}

@Composable
private fun AppearanceCategoryGrid(
    selected: AppearanceStudioCategory,
    isTablet: Boolean,
    onSelect: (AppearanceStudioCategory) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val columns = if (isTablet) 8 else 4
    val rows = remember(columns) { AppearanceStudioCategory.entries.chunked(columns) }
    val horizontalPad = if (isTablet) 16.dp else 12.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.accentStrong),
                )
                Text(
                    text = selected.fullTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected != AppearanceStudioCategory.ALL) {
                Text(
                    text = "Show All",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.accentStrong,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.colors.accent.copy(alpha = 0.16f))
                        .border(
                            BorderStroke(0.75.dp, tokens.colors.accentStrong.copy(alpha = 0.45f)),
                            CircleShape,
                        )
                        .liquidTouch{ onSelect(AppearanceStudioCategory.ALL) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { rowCategories ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowCategories.forEach { category ->
                        AppearanceCategoryTile(
                            category = category,
                            selected = selected == category,
                            onClick = { onSelect(category) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceCategoryTile(
    category: AppearanceStudioCategory,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val tileShape = RoundedCornerShape(16.dp)

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) anim.pressScale else 1f,
        animationSpec = anim.liquidSquishSpring(),
        label = "appearanceCatScale",
    )
    val iconBadgeColor by animateColorAsState(
        targetValue = if (selected) {
            tokens.colors.accentStrong.copy(alpha = 0.26f)
        } else {
            Color.White.copy(alpha = 0.06f)
        },
        animationSpec = anim.fadeTween(),
        label = "appearanceCatBadge",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) tokens.colors.accentStrong else tokens.colors.textSecondary,
        animationSpec = anim.fadeTween(),
        label = "appearanceCatIcon",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) tokens.colors.textPrimary else tokens.colors.textSecondary,
        animationSpec = anim.fadeTween(),
        label = "appearanceCatLabel",
    )

    val tileBackground = if (selected) {
        Brush.verticalGradient(
            colors = listOf(
                tokens.colors.accentStrong.copy(alpha = 0.26f),
                tokens.colors.accent.copy(alpha = 0.14f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                tokens.colors.surfaceCard.copy(alpha = 0.56f),
                tokens.colors.surfaceCard.copy(alpha = 0.36f),
            ),
        )
    }
    val tileBorder = if (selected) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f),
                tokens.colors.accentStrong.copy(alpha = 0.65f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(tileShape)
            .background(tileBackground, tileShape)
            .border(
                BorderStroke(width = if (selected) 1.15.dp else 0.75.dp, brush = tileBorder),
                shape = tileShape,
            )
            .liquidTouch(onClick = {
                    if (anim.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                })
            .padding(horizontal = 4.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(iconBadgeColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = category.fullTitle,
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = category.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = labelColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
