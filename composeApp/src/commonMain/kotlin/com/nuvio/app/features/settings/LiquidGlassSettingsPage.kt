package com.nuvio.app.features.settings
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.FloatingNavigationBar
import com.nuvio.app.core.ui.FloatingNavigationItem
import com.nuvio.app.core.ui.appearance.AppearanceSettingsRepository
import com.nuvio.app.core.ui.appearance.LiquidGlassSettings
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayAccentPreset
import com.nuvio.app.core.ui.glass.GlassButtonStyle
import com.nuvio.app.core.ui.glass.GlassCard
import com.nuvio.app.core.ui.glass.GlassDialog
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassChip
import com.nuvio.app.core.ui.glass.LiquidGlassButton
import com.nuvio.app.core.ui.glass.LiquidGlassSlider
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt

internal fun LazyListScope.liquidGlassSettingsContent(
    isTablet: Boolean,
) {
    // Header + Master Toggle
    item(key = "liquid_glass_header_master") {
        val settings = LocalAppearanceSettings.current
        val lg = settings.liquidGlass
        val tokens = MaterialTheme.nuvio
        val horizontalPad = if (isTablet) 20.dp else 16.dp

        SettingsGroup(isTablet = isTablet) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.colors.accent.copy(alpha = 0.16f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = tokens.colors.accentStrong,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Liquid Glass",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Customize clear optical glass surfaces, refraction, edge highlights, and floating navbar lens physics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                }
            }
            SettingsGroupDivider(isTablet = isTablet)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Enable Liquid Glass",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (lg.enabled) {
                            "Optical glass, edge reflections, and movable selection lens active"
                        } else {
                            "Clean solid fallback surfaces active"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                    )
                }
                LiquidGlassToggle(
                    checked = lg.enabled,
                    onCheckedChange = { enabled ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(enabled = enabled) }
                    },
                    contentDescriptionText = "Enable Liquid Glass",
                )
            }
            SettingsGroupDivider(isTablet = isTablet)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Quick Presets",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassChip(
                        label = "True Water",
                        selected = false,
                        onClick = {
                            AppearanceSettingsRepository.update {
                                it.copy(
                                    reduceTransparency = false,
                                    liquidGlass = it.liquidGlass.copy(
                                        enabled = true,
                                        glassStrength = 0.86f,
                                        backgroundBlur = 0.72f,
                                        transparency = 0.88f,
                                        edgeGlow = 0.88f,
                                        refraction = 0.78f,
                                        dynamicEffectsEnabled = true,
                                    ),
                                )
                            }
                        },
                    )
                    GlassChip(
                        label = "iOS Clear",
                        selected = false,
                        onClick = {
                            AppearanceSettingsRepository.update {
                                it.copy(
                                    reduceTransparency = false,
                                    liquidGlass = it.liquidGlass.copy(
                                        enabled = true,
                                        glassStrength = 0.78f,
                                        backgroundBlur = 0.72f,
                                        transparency = 0.84f,
                                        edgeGlow = 0.70f,
                                        refraction = 0.65f,
                                        dynamicEffectsEnabled = true,
                                    ),
                                )
                            }
                        },
                    )
                    GlassChip(
                        label = "Frosted Studio",
                        selected = false,
                        onClick = {
                            AppearanceSettingsRepository.update {
                                it.copy(
                                    reduceTransparency = false,
                                    liquidGlass = it.liquidGlass.copy(
                                        enabled = true,
                                        glassStrength = 0.90f,
                                        backgroundBlur = 0.92f,
                                        transparency = 0.66f,
                                        edgeGlow = 0.45f,
                                        refraction = 0.40f,
                                    ),
                                )
                            }
                        },
                    )
                    GlassChip(
                        label = "Tinted Abyss",
                        selected = false,
                        onClick = {
                            AppearanceSettingsRepository.update {
                                it.copy(
                                    reduceTransparency = false,
                                    accentPreset = com.nuvio.app.core.ui.appearance.NavPlayAccentPreset.ICY_BLUE,
                                    liquidGlass = it.liquidGlass.copy(
                                        enabled = true,
                                        glassStrength = 0.88f,
                                        backgroundBlur = 0.80f,
                                        transparency = 0.76f,
                                        edgeGlow = 0.82f,
                                        refraction = 0.84f,
                                        dynamicEffectsEnabled = true,
                                    ),
                                )
                            }
                        },
                    )
                    GlassChip(
                        label = "Midnight OLED",
                        selected = false,
                        onClick = {
                            AppearanceSettingsRepository.update {
                                it.copy(
                                    reduceTransparency = false,
                                    themeMode = com.nuvio.app.core.ui.appearance.NavPlayThemeMode.AMOLED_BLACK,
                                    liquidGlass = it.liquidGlass.copy(
                                        enabled = true,
                                        glassStrength = 0.70f,
                                        backgroundBlur = 0.50f,
                                        transparency = 0.86f,
                                        edgeGlow = 0.90f,
                                        refraction = 0.55f,
                                        dynamicEffectsEnabled = true,
                                    ),
                                )
                            }
                        },
                    )
                    GlassChip(
                        label = "AMOLED Crisp",
                        selected = false,
                        onClick = {
                            AppearanceSettingsRepository.update {
                                it.copy(
                                    themeMode = com.nuvio.app.core.ui.appearance.NavPlayThemeMode.AMOLED_BLACK,
                                    liquidGlass = it.liquidGlass.copy(
                                        enabled = true,
                                        glassStrength = 0.55f,
                                        backgroundBlur = 0.35f,
                                        transparency = 0.78f,
                                        edgeGlow = 0.85f,
                                        refraction = 0.30f,
                                    ),
                                )
                            }
                        },
                    )
                    GlassChip(
                        label = "Battery Saver",
                        selected = false,
                        onClick = {
                            AppearanceSettingsRepository.update {
                                it.copy(
                                    reduceTransparency = true,
                                    liveBlurEverywhereEnabled = false,
                                    playerControlsLiveBlurEnabled = false,
                                    liquidGlass = it.liquidGlass.copy(
                                        enabled = false,
                                        backgroundBlur = 0f,
                                        dynamicEffectsEnabled = false,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    // Section 1: Live Interactive Preview
    item(key = "liquid_glass_live_preview") {
        val settings = LocalAppearanceSettings.current
        SettingsSection(
            title = "Live Preview",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                LiquidGlassInteractivePreview(
                    lg = settings.liquidGlass,
                    isTablet = isTablet,
                )
            }
        }
    }

    // Section 2: Global Glass Adjustments
    item(key = "liquid_glass_global_adjustments") {
        val lg = LocalAppearanceSettings.current.liquidGlass
        val enabled = lg.enabled
        val horizontalPad = if (isTablet) 20.dp else 16.dp

        SettingsSection(
            title = "Global Glass Adjustments",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // iOS-style Clear <-> Tinted Strength Customizer
                    val clarityTintLevel = (1f - lg.transparency).coerceIn(0f, 1f)
                    val clarityLabel = when {
                        clarityTintLevel < 0.33f -> "Clear"
                        clarityTintLevel < 0.67f -> "Balanced"
                        else -> "Tinted"
                    }
                    LiquidGlassSlider(
                        label = "Glass Clarity (Clear ↔ Tinted)",
                        valueText = clarityLabel,
                        value = clarityTintLevel,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass {
                                it.copy(
                                    transparency = (1f - v * 0.78f).coerceIn(0.18f, 0.96f),
                                    backgroundBlur = (v * 0.85f).coerceIn(0.0f, 0.95f),
                                )
                            }
                        },
                    )
                    Text(
                        text = "Clear is more transparent and tinted increases opacity, adding contrast to content and controls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.nuvio.colors.textMuted,
                    )
                    LiquidGlassSlider(
                        label = "Transparency",
                        value = lg.transparency,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(transparency = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Blur Strength",
                        value = lg.backgroundBlur,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(backgroundBlur = v) }
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Low Power / Crisp Solid (0% Blur)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.nuvio.colors.textPrimary,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Disables backdrop blur for smoother scrolling & lower GPU battery draw",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.nuvio.colors.textMuted,
                            )
                        }
                        LiquidGlassToggle(
                            checked = lg.backgroundBlur <= 0.001f,
                            enabled = enabled,
                            onCheckedChange = { lowPower ->
                                AppearanceSettingsRepository.updateLiquidGlass {
                                    it.copy(backgroundBlur = if (lowPower) 0f else 0.45f)
                                }
                            },
                            contentDescriptionText = "Low Power Crisp Solid",
                        )
                    }
                    LiquidGlassSlider(
                        label = "Reflection",
                        value = lg.refraction,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(refraction = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Highlight",
                        value = lg.edgeGlow,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(edgeGlow = v) }
                        },
                    )
                    val borderRatio = ((LocalAppearanceSettings.current.cardBorderWidthDp - 0.25f) / 1.50f).coerceIn(0f, 1f)
                    LiquidGlassSlider(
                        label = "Border Intensity",
                        value = borderRatio,
                        valueText = "${(borderRatio * 100f).roundToInt()}%",
                        enabled = enabled && lg.glassBordersEnabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.update {
                                it.copy(cardBorderWidthDp = (0.25f + v * 1.50f).coerceIn(0.25f, 1.75f))
                            }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Corner Radius",
                        value = lg.cornerRadius,
                        valueText = "${lg.resolvedGlobalCornerRadiusDp()}dp",
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(cornerRadius = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Glass Strength",
                        value = lg.glassStrength,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(glassStrength = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Animation Strength",
                        value = lg.animationIntensity,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(animationIntensity = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Reflection Intensity",
                        value = lg.reflectionIntensity,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(reflectionIntensity = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Bounce Strength",
                        value = lg.bounceStrength,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(bounceStrength = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Liquid Deformation",
                        value = lg.deformationStrength,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(deformationStrength = v) }
                        },
                    )
                }
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Dynamic Effects",
                    description = "Optical sheen, caustics, and interactive light reflections",
                    checked = lg.dynamicEffectsEnabled,
                    enabled = enabled,
                    isTablet = isTablet,
                    horizontalPadding = horizontalPad,
                    onCheckedChange = { next ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(dynamicEffectsEnabled = next) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Glass Borders",
                    description = "Delicate specular rims around glass surfaces",
                    checked = lg.glassBordersEnabled,
                    enabled = enabled,
                    isTablet = isTablet,
                    horizontalPadding = horizontalPad,
                    onCheckedChange = { next ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(glassBordersEnabled = next) }
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Smooth Animations",
                    description = "Spring-based press, tab, and sheet transitions",
                    checked = lg.smoothAnimationsEnabled,
                    enabled = enabled,
                    isTablet = isTablet,
                    horizontalPadding = horizontalPad,
                    onCheckedChange = { next ->
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(smoothAnimationsEnabled = next) }
                    },
                )
            }
        }
    }

    // Section 3: Navbar Customization
    item(key = "liquid_glass_navbar_customization") {
        val lg = LocalAppearanceSettings.current.liquidGlass
        val enabled = lg.enabled
        val horizontalPad = if (isTablet) 20.dp else 16.dp

        SettingsSection(
            title = "Navbar Customization",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassSlider(
                        label = "Navbar Glass Opacity",
                        value = lg.navbarGlassOpacity,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(navbarGlassOpacity = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Active Lens Intensity",
                        value = lg.activeLensIntensity,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(activeLensIntensity = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Active Lens Glow",
                        value = lg.activeLensGlow,
                        enabled = enabled,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(activeLensGlow = v) }
                            ThemeSettingsRepository.setNavBarGlowEnabled(v > 0.01f)
                        },
                    )
                    LiquidGlassSlider(
                        label = "Lens Animation Speed",
                        value = lg.lensAnimationSpeed,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(lensAnimationSpeed = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Lens Movement Smoothness",
                        value = lg.lensMovementSmoothness,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(lensMovementSmoothness = v) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Navbar Height",
                        value = lg.navbarHeightDp.toFloat(),
                        valueText = "${lg.navbarHeightDp} dp",
                        valueRange = 48f..76f,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(navbarHeightDp = v.roundToInt()) }
                        },
                    )
                    LiquidGlassSlider(
                        label = "Navbar Corner Radius",
                        value = lg.navbarCornerRadius,
                        onValueChange = { v ->
                            AppearanceSettingsRepository.updateLiquidGlass { it.copy(navbarCornerRadius = v) }
                        },
                    )
                }

                SettingsGroupDivider(isTablet = isTablet)
                val selectedNavBarStyle by ThemeSettingsRepository.navBarStyle.collectAsStateWithLifecycle()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Navigation Bar Mode",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.nuvio.colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Liquid is the iOS 27 default with floating optical lens & detached search orb.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.nuvio.colors.textMuted,
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            NavBarStyle.LIQUID to "Liquid (Default)",
                            NavBarStyle.ADAPTIVE to "Adaptive",
                            NavBarStyle.EXPANDED to "Expanded",
                            NavBarStyle.COMPACT to "Compact",
                            NavBarStyle.CLASSIC to "Classic",
                        ).forEach { (style, label) ->
                            GlassChip(
                                label = label,
                                selected = selectedNavBarStyle == style,
                                onClick = {
                                ThemeSettingsRepository.setNavBarStyle(style)
                                val mappedAppearance = when (style) {
                                    NavBarStyle.LIQUID, NavBarStyle.ADAPTIVE -> com.nuvio.app.core.ui.appearance.NavPlayNavBarAppearance.LIQUID_GLASS
                                    NavBarStyle.EXPANDED -> com.nuvio.app.core.ui.appearance.NavPlayNavBarAppearance.FLOATING_GLASS
                                    NavBarStyle.COMPACT -> com.nuvio.app.core.ui.appearance.NavPlayNavBarAppearance.COMPACT_PILL
                                    NavBarStyle.CLASSIC -> com.nuvio.app.core.ui.appearance.NavPlayNavBarAppearance.CLASSIC_DOCK
                                }
                                AppearanceSettingsRepository.update { it.copy(navBarAppearance = mappedAppearance) }
                            },
                            )
                        }
                    }
                }

                SettingsGroupDivider(isTablet = isTablet)
                NavbarAccentColorPickerRow(
                    lg = lg,
                    isTablet = isTablet,
                )
            }
        }
    }

    // Bottom Actions: Reset Liquid Glass & Restore Previous
    item(key = "liquid_glass_bottom_actions") {
        val currentLg = LocalAppearanceSettings.current.liquidGlass
        val initialSnapshot = remember { currentLg }
        var previousSnapshot by remember { mutableStateOf(initialSnapshot) }
        var showResetConfirm by remember { mutableStateOf(false) }
        val canRestorePrevious = currentLg != previousSnapshot
        val horizontalPad = if (isTablet) 20.dp else 16.dp
        val tokens = MaterialTheme.nuvio

        SettingsSection(
            title = "Actions",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassButton(
                        onClick = {
                            AppearanceSettingsRepository.updateLiquidGlass { previousSnapshot }
                        },
                        enabled = canRestorePrevious,
                        variant = GlassButtonStyle.FROSTED,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = tokens.colors.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Restore Previous",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    GlassButton(
                        onClick = { showResetConfirm = true },
                        variant = GlassButtonStyle.ACCENT_GRADIENT,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = tokens.colors.onAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Reset to Default",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.colors.onAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (showResetConfirm) {
            GlassDialog(
                onDismissRequest = { showResetConfirm = false },
                title = "Reset Liquid Glass?",
                subtitle = "Restores only Liquid Glass & Navbar settings to iOS 27 defaults. Unrelated NavPlay settings stay untouched.",
                actions = {
                    GlassButton(
                        onClick = { showResetConfirm = false },
                        variant = GlassButtonStyle.SUBTLE,
                    ) {
                        Text("Cancel", color = tokens.colors.textPrimary)
                    }
                    GlassButton(
                        onClick = {
                            previousSnapshot = currentLg
                            AppearanceSettingsRepository.resetLiquidGlassOnly()
                            showResetConfirm = false
                        },
                        variant = GlassButtonStyle.ACCENT_GRADIENT,
                    ) {
                        Text("Reset", color = tokens.colors.onAccent, fontWeight = FontWeight.SemiBold)
                    }
                },
            ) {
                Text(
                    text = "You can use Restore Previous afterwards if you want to undo this reset.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassInteractivePreview(
    lg: LiquidGlassSettings,
    isTablet: Boolean,
) {
    val tokens = MaterialTheme.nuvio
    val glassStyle = LocalGlassStyle.current
    val previewHazeState = rememberHazeState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var sampleActive by remember { mutableStateOf(true) }
    val horizontalPad = if (isTablet) 20.dp else 16.dp

    val previewItems = listOf(
        FloatingNavigationItem("Home", selectedTab == 0, { selectedTab = 0 }, icon = Icons.Filled.Home),
        FloatingNavigationItem("Downloads", selectedTab == 1, { selectedTab = 1 }, icon = Icons.Rounded.Download),
        FloatingNavigationItem("Live", selectedTab == 2, { selectedTab = 2 }, icon = Icons.Rounded.LiveTv),
        FloatingNavigationItem("Search", selectedTab == 3, { selectedTab = 3 }, icon = Icons.Rounded.Search),
        FloatingNavigationItem("My Space", selectedTab == 4, { selectedTab = 4 }, icon = Icons.Rounded.AutoAwesome),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(238.dp)
                .clip(RoundedCornerShape(glassStyle.cornerRadius.coerceAtLeast(16.dp))),
        ) {
            // Sharp colorful cinema background so 0% blur stays sharp and refraction/opacity changes are obvious
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .hazeSource(previewHazeState)
                    .background(Color(0xFF0A0D14)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF1D1336),
                                Color(0xFF0A1F30),
                                Color(0xFF281910),
                            ),
                        ),
                    )
                    // Sharp geometric & poster-like shapes behind the navbar & glass cards
                    drawCircle(
                        color = Color(0xFFF59E0B).copy(alpha = 0.72f),
                        radius = size.height * 0.28f,
                        center = Offset(size.width * 0.18f, size.height * 0.72f),
                    )
                    drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = 0.70f),
                        radius = size.height * 0.25f,
                        center = Offset(size.width * 0.52f, size.height * 0.65f),
                    )
                    drawCircle(
                        color = Color(0xFFEC4899).copy(alpha = 0.68f),
                        radius = size.height * 0.24f,
                        center = Offset(size.width * 0.85f, size.height * 0.74f),
                    )
                    // Crisp grid lines so Background Blur 0% vs >0% and Refraction are immediately visible
                    val cols = 6
                    val rows = 4
                    for (i in 1 until cols) {
                        val x = size.width * i / cols
                        drawLine(
                            color = Color.White.copy(alpha = 0.22f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    for (j in 1 until rows) {
                        val y = size.height * j / rows
                        drawLine(
                            color = Color.White.copy(alpha = 0.18f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.2.dp.toPx(),
                        )
                    }
                }

                // Sample Glass Card + Sample Glass Button in upper preview area
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCard(
                        modifier = Modifier.weight(1f),
                        hazeState = previewHazeState,
                        useBackdropBlur = true,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "Sample Glass Card",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (lg.enabled) {
                                "Blur ${(lg.backgroundBlur * 100).roundToInt()}% • Refr ${(lg.refraction * 100).roundToInt()}% • Transp ${(lg.transparency * 100).roundToInt()}%"
                            } else {
                                "Solid Fallback (Glass Off)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    LiquidGlassButton(
                        onClick = { sampleActive = !sampleActive },
                        variant = if (sampleActive) GlassButtonStyle.FROSTED else GlassButtonStyle.SUBTLE,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Sample Glass Button",
                            tint = if (sampleActive) {
                                lg.resolvedNavbarAccentColor(tokens.colors.accentStrong)
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (sampleActive) "Active" else "Glass",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Live Interactive Floating Liquid Glass Navbar (same implementation as main app)
            FloatingNavigationBar(
                items = previewItems,
                modifier = Modifier.align(Alignment.BottomCenter),
                hazeState = previewHazeState,
                contentPadding = PaddingValues(bottom = 12.dp),
                compactSize = false,
                glowEnabled = lg.activeLensGlow > 0.01f,
            )
        }

        Text(
            text = "Tap preview navigation tabs or the sample button to inspect lens travel, glass transparency, refraction, and blur live.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textMuted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NavbarAccentColorPickerRow(
    lg: LiquidGlassSettings,
    isTablet: Boolean,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPad = if (isTablet) 20.dp else 16.dp
    val presets = remember {
        NavPlayAccentPreset.entries.filter { it != NavPlayAccentPreset.CUSTOM }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Navbar Accent Colour",
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = if (lg.navbarAccentHex.isBlank()) {
                "Following active NavPlay theme accent"
            } else {
                "Custom Navbar accent (${lg.navbarAccentHex})"
            },
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textMuted,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val followsTheme = lg.navbarAccentHex.isBlank()
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (followsTheme) tokens.colors.accent.copy(alpha = 0.22f) else tokens.colors.surfaceCard.copy(alpha = 0.55f),
                    )
                    .border(
                        BorderStroke(
                            width = if (followsTheme) 1.5.dp else 0.75.dp,
                            color = if (followsTheme) tokens.colors.accentStrong else tokens.colors.borderSubtle,
                        ),
                        shape = CircleShape,
                    )
                    .liquidTouch{
                        AppearanceSettingsRepository.updateLiquidGlass { it.copy(navbarAccentHex = "") }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "Theme Default",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (followsTheme) tokens.colors.textPrimary else tokens.colors.textSecondary,
                    fontWeight = if (followsTheme) FontWeight.SemiBold else FontWeight.Medium,
                )
            }

            presets.forEach { preset ->
                val selected = lg.navbarAccentHex.equals(preset.primaryHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) preset.primaryColor.copy(alpha = 0.22f) else tokens.colors.surfaceCard.copy(alpha = 0.55f),
                        )
                        .border(
                            BorderStroke(
                                width = if (selected) 1.5.dp else 0.75.dp,
                                color = if (selected) preset.primaryColor else tokens.colors.borderSubtle,
                            ),
                            shape = CircleShape,
                        )
                        .liquidTouch{
                            AppearanceSettingsRepository.updateLiquidGlass {
                                it.copy(navbarAccentHex = preset.primaryHex)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(preset.primaryColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp),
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
