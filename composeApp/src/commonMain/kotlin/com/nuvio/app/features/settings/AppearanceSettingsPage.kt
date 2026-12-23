package com.nuvio.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.AppTheme
import com.nuvio.app.core.ui.NuvioBottomSheetActionRow
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioStatusModal
import com.nuvio.app.core.ui.appearance.AppearanceSettingsRepository
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.glass.liquidTouch
import com.nuvio.app.core.ui.labelRes
import com.nuvio.app.isIos
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.cd_selected
import nuvio.composeapp.generated.resources.settings_appearance_amoled_black
import nuvio.composeapp.generated.resources.settings_appearance_amoled_description
import nuvio.composeapp.generated.resources.settings_appearance_app_icon
import nuvio.composeapp.generated.resources.settings_appearance_app_language
import nuvio.composeapp.generated.resources.settings_appearance_app_language_restart_message
import nuvio.composeapp.generated.resources.settings_appearance_app_language_restart_title
import nuvio.composeapp.generated.resources.settings_appearance_app_language_sheet_title
import nuvio.composeapp.generated.resources.settings_appearance_section_display
import nuvio.composeapp.generated.resources.settings_appearance_section_theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
internal fun LazyListScope.appearanceSettingsContent(
    isTablet: Boolean,
    selectedTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
    amoledEnabled: Boolean,
    onAmoledToggle: (Boolean) -> Unit,
    appIconState: AppIconSettingsState,
    onAppIconSelected: (AppIconOption) -> Unit,
    onAppIconFailureDismissed: () -> Unit,
    selectedAppLanguage: AppLanguage,
    onAppLanguageSelected: (AppLanguage) -> Unit,
    onLiquidGlassClick: () -> Unit = {},
) {
    item(key = "appearance_ios_hero") {
        IosSettingsHeroHeader(
            title = "Appearance & Personalization",
            subtitle = "Customize theme mode, colors, icons, typography, motion, and Liquid Glass across NavPlay.",
            icon = Icons.Rounded.Palette,
            iconColor = Color(0xFF2F80FF),
            isTablet = isTablet,
        )
    }

    item {
        var showLanguageSheet by remember { mutableStateOf(false) }
        var showLanguageRestartDialog by remember { mutableStateOf(false) }
        val layoutDirection = LocalLayoutDirection.current
        var showAppIconPicker by remember { mutableStateOf(false) }
        SettingsSection(
            title = stringResource(Res.string.settings_appearance_section_display),
            isTablet = isTablet,
            footer = "AMOLED Black saves battery on OLED displays by using true black backgrounds.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_appearance_amoled_black),
                    description = stringResource(Res.string.settings_appearance_amoled_description),
                    checked = amoledEnabled,
                    isTablet = isTablet,
                    icon = Icons.Rounded.Contrast,
                    iconColor = Color(0xFF1E293B),
                    onCheckedChange = onAmoledToggle,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_appearance_app_icon),
                    description = null,
                    value = stringResource(appIconState.selected.labelResource),
                    icon = Icons.Rounded.Apps,
                    iconColor = Color(0xFF6366F1),
                    enabled = appIconState.pending == null,
                    isTablet = isTablet,
                    trailingContent = {
                        AppIconThumbnail(
                            icon = appIconState.selected,
                            modifier = Modifier.size(if (isTablet) 36.dp else 32.dp),
                            cornerRadius = 8.dp,
                        )
                    },
                    onClick = {
                        onAppIconFailureDismissed()
                        showAppIconPicker = true
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_appearance_app_language),
                    description = null,
                    value = stringResource(selectedAppLanguage.labelRes),
                    icon = Icons.Rounded.Language,
                    iconColor = Color(0xFF0EA5E9),
                    isTablet = isTablet,
                    onClick = { showLanguageSheet = true },
                )
            }
        }

        if (showLanguageSheet) {
            AppearanceLanguageBottomSheet(
                selectedLanguage = selectedAppLanguage,
                onLanguageSelected = {
                    onAppLanguageSelected(it)
                    showLanguageSheet = false
                    val newLayoutDirection = if (it.isRightToLeft()) LayoutDirection.Rtl else LayoutDirection.Ltr
                    if (isIos && newLayoutDirection != layoutDirection) showLanguageRestartDialog = true
                },
                onDismiss = { showLanguageSheet = false },
            )
        }

        NuvioStatusModal(
            title = stringResource(Res.string.settings_appearance_app_language_restart_title),
            message = stringResource(Res.string.settings_appearance_app_language_restart_message),
            isVisible = showLanguageRestartDialog,
            onConfirm = { showLanguageRestartDialog = false },
        )

        if (showAppIconPicker) {
            AppIconPicker(
                isTablet = isTablet,
                state = appIconState,
                onSelected = onAppIconSelected,
                onDismiss = {
                    onAppIconFailureDismissed()
                    showAppIconPicker = false
                },
            )
        }
    }

    item(key = "appearance_theme_and_fx") {
        val appearance = LocalAppearanceSettings.current
        var showFontSheet by remember { mutableStateOf(false) }

        SettingsGroup(isTablet = isTablet) {
            // Segmented Theme selector matching Apple / Euthopiar reference
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(4.dp)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val options = listOf(
                        "System" to com.nuvio.app.core.ui.appearance.NavPlayThemeMode.SYSTEM,
                        "Light" to com.nuvio.app.core.ui.appearance.NavPlayThemeMode.LIGHT,
                        "Dark" to com.nuvio.app.core.ui.appearance.NavPlayThemeMode.DARK,
                        "AMOLED" to com.nuvio.app.core.ui.appearance.NavPlayThemeMode.AMOLED_BLACK,
                    )
                    options.forEach { (label, targetMode) ->
                        val isSelected = appearance.themeMode == targetMode
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else Color.Transparent,
                                )
                                .semantics {
                                    this.selected = isSelected
                                    this.role = Role.Tab
                                }
                                .liquidTouch {
                                    onAmoledToggle(targetMode == com.nuvio.app.core.ui.appearance.NavPlayThemeMode.AMOLED_BLACK)
                                    AppearanceSettingsRepository.update {
                                        it.copy(themeMode = targetMode)
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            SettingsGroupDivider(isTablet = isTablet)

            SettingsNavigationRow(
                title = "Font",
                description = "Typography family used across NavPlay",
                value = when (appearance.fontChoice) {
                    com.nuvio.app.core.ui.appearance.NavPlayFontChoice.JETBRAINS_SANS -> "Default"
                    com.nuvio.app.core.ui.appearance.NavPlayFontChoice.SYSTEM_SANS -> "System Sans"
                    com.nuvio.app.core.ui.appearance.NavPlayFontChoice.SYSTEM_SERIF -> "Serif"
                    com.nuvio.app.core.ui.appearance.NavPlayFontChoice.MONOSPACE -> "Monospace"
                },
                icon = Icons.Rounded.Palette,
                iconColor = Color(0xFF8B5CF6),
                isTablet = isTablet,
                onClick = { showFontSheet = true },
            )

            SettingsGroupDivider(isTablet = isTablet)

            SettingsSwitchRow(
                title = "Reduce animation",
                description = "Freezes animated backdrops and simplifies transitions",
                checked = !appearance.animationsEnabled,
                isTablet = isTablet,
                onCheckedChange = { reduced ->
                    AppearanceSettingsRepository.update { it.copy(animationsEnabled = !reduced) }
                },
            )

            SettingsGroupDivider(isTablet = isTablet)

            SettingsSwitchRow(
                title = "Reduce dynamic blur",
                description = "Swaps frosted glass for solid fills across the app",
                checked = appearance.reduceTransparency,
                isTablet = isTablet,
                onCheckedChange = { reduced ->
                    AppearanceSettingsRepository.update {
                        it.copy(reduceTransparency = reduced)
                    }
                },
            )

            SettingsGroupDivider(isTablet = isTablet)

            SettingsSwitchRow(
                title = "Liquid Glass",
                description = "Clear optical glass surfaces, refraction & navbar lens",
                checked = appearance.liquidGlass.enabled,
                isTablet = isTablet,
                onCheckedChange = { enabled ->
                    AppearanceSettingsRepository.updateLiquidGlass { it.copy(enabled = enabled) }
                },
            )

            if (appearance.liquidGlass.enabled) {
                SettingsGroupDivider(isTablet = isTablet)

                SettingsSliderRow(
                    title = "Liquid glass blur",
                    value = (appearance.liquidGlass.backgroundBlur * 100).toInt().coerceIn(0, 100),
                    valueRange = 0..100,
                    step = 5,
                    valueText = { percent ->
                        when {
                            percent <= 10 -> "Clear ($percent%)"
                            percent >= 80 -> "Frosted ($percent%)"
                            else -> "$percent%"
                        }
                    },
                    isTablet = isTablet,
                    onValueChange = { percent ->
                        val t = percent / 100f
                        AppearanceSettingsRepository.updateLiquidGlass {
                            it.copy(
                                backgroundBlur = t,
                                transparency = (1f - t * 0.65f).coerceIn(0.25f, 1f),
                            )
                        }
                    },
                )
            }

            SettingsGroupDivider(isTablet = isTablet)

            SettingsSwitchRow(
                title = "Poster menu blur",
                description = "Blur background behind long-press poster menu",
                checked = appearance.posterMenuBlurEnabled,
                isTablet = isTablet,
                onCheckedChange = { enabled ->
                    AppearanceSettingsRepository.update { it.copy(posterMenuBlurEnabled = enabled) }
                },
            )

            if (appearance.posterMenuBlurEnabled) {
                SettingsGroupDivider(isTablet = isTablet)

                SettingsSliderRow(
                    title = "Poster menu blur radius",
                    value = appearance.posterMenuBlurRadiusDp,
                    valueRange = 8..60,
                    step = 2,
                    valueText = { "${it}dp" },
                    isTablet = isTablet,
                    onValueChange = { radius ->
                        AppearanceSettingsRepository.update { it.copy(posterMenuBlurRadiusDp = radius) }
                    },
                )
            }

            SettingsGroupDivider(isTablet = isTablet)

            SettingsSliderRow(
                title = "Poster menu backdrop dim",
                value = (appearance.posterMenuDimOpacity * 100).toInt().coerceIn(20, 90),
                valueRange = 20..90,
                step = 5,
                valueText = { "$it%" },
                isTablet = isTablet,
                onValueChange = { percent ->
                    AppearanceSettingsRepository.update { it.copy(posterMenuDimOpacity = percent / 100f) }
                },
            )

            SettingsGroupDivider(isTablet = isTablet)

            SettingsSwitchRow(
                title = "Haptic feedback",
                description = "Tactile vibration on taps, switches, and navigation",
                checked = appearance.hapticFeedbackEnabled,
                isTablet = isTablet,
                onCheckedChange = { enabled ->
                    AppearanceSettingsRepository.update {
                        it.copy(
                            hapticFeedbackEnabled = enabled,
                            hapticStrength = if (enabled && it.hapticStrength == com.nuvio.app.core.ui.appearance.NavPlayHapticStrength.OFF) {
                                com.nuvio.app.core.ui.appearance.NavPlayHapticStrength.MEDIUM
                            } else {
                                it.hapticStrength
                            },
                        )
                    }
                },
            )

            if (appearance.hapticFeedbackEnabled) {
                SettingsGroupDivider(isTablet = isTablet)

                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Haptic strength",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(4.dp)
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        com.nuvio.app.core.ui.appearance.NavPlayHapticStrength.entries
                            .filter { it != com.nuvio.app.core.ui.appearance.NavPlayHapticStrength.OFF }
                            .forEach { strength ->
                                val isSelected = appearance.hapticStrength == strength
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            else Color.Transparent,
                                        )
                                        .semantics {
                                            this.selected = isSelected
                                            this.role = Role.Tab
                                        }
                                        .liquidTouch {
                                            AppearanceSettingsRepository.update {
                                                it.copy(hapticFeedbackEnabled = true, hapticStrength = strength)
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = androidx.compose.ui.Alignment.Center,
                                ) {
                                    Text(
                                        text = strength.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                    }
                }
            }

            SettingsGroupDivider(isTablet = isTablet)

            SettingsNavigationRow(
                title = "Liquid Glass Customization",
                description = if (appearance.liquidGlass.enabled) {
                    "Opacity, blur, reflection & navbar lens"
                } else {
                    "Disabled — tap to preview and configure"
                },
                value = if (appearance.liquidGlass.enabled) "${(appearance.liquidGlass.transparency * 100).roundToInt()}%" else "Off",
                icon = Icons.Rounded.AutoAwesome,
                iconColor = Color(0xFF38BDF8),
                isTablet = isTablet,
                onClick = onLiquidGlassClick,
            )
        }

        if (showFontSheet) {
            val fontSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            NuvioModalBottomSheet(
                onDismissRequest = { showFontSheet = false },
                sheetState = fontSheetState,
            ) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    Text(
                        text = "Font",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                    val fontChoices = listOf(
                        com.nuvio.app.core.ui.appearance.NavPlayFontChoice.JETBRAINS_SANS to "Default (JetBrains Sans)",
                        com.nuvio.app.core.ui.appearance.NavPlayFontChoice.SYSTEM_SANS to "System Sans",
                        com.nuvio.app.core.ui.appearance.NavPlayFontChoice.SYSTEM_SERIF to "System Serif",
                        com.nuvio.app.core.ui.appearance.NavPlayFontChoice.MONOSPACE to "Monospace",
                    )
                    fontChoices.forEach { (choice, label) ->
                        NuvioBottomSheetActionRow(
                            title = label,
                            selected = appearance.fontChoice == choice,
                            onClick = {
                                AppearanceSettingsRepository.update { it.copy(fontChoice = choice) }
                                showFontSheet = false
                            },
                            trailingContent = {
                                if (appearance.fontChoice == choice) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    item(key = "appearance_profile_card_fx") {
        val appearance = LocalAppearanceSettings.current
        SettingsSection(
            title = "Profile Card Animation Effects",
            isTablet = isTablet,
            footer = "Animated effect displayed behind your profile name & mail card in Settings.",
        ) {
            SettingsGroup(isTablet = isTablet) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Live mini preview of the profile card effect
                    val isCompactCard = appearance.profileCardRatio == com.nuvio.app.core.ui.appearance.NavPlayProfileCardRatio.COMPACT
                    var previewBurstTrigger by remember { mutableIntStateOf(0) }
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewBurstTrigger++ },
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .profileCardRatioModifier(appearance.profileCardRatio, maxHeightDp = 280)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, androidx.compose.foundation.shape.RoundedCornerShape(18.dp)),
                        ) {
                            ProfileCardEffectBackdrop(
                                effect = appearance.profileCardEffect,
                                animationsEnabled = appearance.animationsEnabled,
                                focalY = appearance.resolvedProfileCardFocalY(),
                                customImageUri = appearance.customProfileCardImageUri,
                                modifier = Modifier.matchParentSize(),
                            )
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier
                                    .align(if (isCompactCard) Alignment.CenterStart else Alignment.BottomStart)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = appearance.profileCardEffect.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "${appearance.profileCardEffect.subtitle} • ${appearance.profileCardRatio.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            }
                        }
                        ProfileCardOuterLightningOverlay(
                            effect = appearance.profileCardEffect,
                            animationsEnabled = appearance.animationsEnabled,
                            cornerRadiusDp = 18f,
                            burstTrigger = previewBurstTrigger,
                            modifier = Modifier.matchParentSize(),
                        )
                    }

                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect.entries,
                            key = { it.name },
                        ) { fx ->
                            val selected = appearance.profileCardEffect == fx
                            com.nuvio.app.core.ui.glass.GlassChip(
                                label = fx.displayName,
                                selected = selected,
                                onClick = {
                                    AppearanceSettingsRepository.update { it.copy(profileCardEffect = fx) }
                                },
                            )
                        }
                    }

                    if (appearance.profileCardEffect == com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect.CUSTOM) {
                        val pickCustomCardMedia = rememberLocalVideoPicker(
                            onPicked = { picked ->
                                AppearanceSettingsRepository.update {
                                    it.copy(customProfileCardImageUri = picked.uri)
                                }
                            },
                            onError = { message ->
                                com.nuvio.app.core.ui.NuvioToastController.show(message)
                            },
                        )
                        androidx.compose.foundation.layout.Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            com.nuvio.app.core.ui.glass.GlassChip(
                                label = if (appearance.customProfileCardImageUri.isBlank()) "Choose Custom GIF / Image" else "Change Custom Media",
                                selected = appearance.customProfileCardImageUri.isNotBlank(),
                                onClick = pickCustomCardMedia,
                            )
                            if (appearance.customProfileCardImageUri.isNotBlank()) {
                                com.nuvio.app.core.ui.glass.GlassChip(
                                    label = "Clear",
                                    selected = false,
                                    onClick = {
                                        AppearanceSettingsRepository.update {
                                            it.copy(customProfileCardImageUri = "")
                                        }
                                    },
                                )
                            }
                        }
                    }

                    Text(
                        text = "Profile Tab Ratio",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = com.nuvio.app.core.ui.appearance.NavPlayProfileCardRatio.entries,
                            key = { it.name },
                        ) { ratio ->
                            val selected = appearance.profileCardRatio == ratio
                            com.nuvio.app.core.ui.glass.GlassChip(
                                label = ratio.displayName,
                                selected = selected,
                                onClick = {
                                    AppearanceSettingsRepository.update { it.copy(profileCardRatio = ratio) }
                                },
                            )
                        }
                    }

                    if (appearance.profileCardEffect == com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect.THOR ||
                        appearance.profileCardEffect == com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect.SPIDERMAN ||
                        (appearance.profileCardEffect == com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect.CUSTOM &&
                            appearance.customProfileCardImageUri.isNotBlank())
                    ) {
                        val currentFocal = appearance.resolvedProfileCardFocalY()
                        val focusPercent = (currentFocal * 100).toInt()
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Vertical Framing (Face Focus)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "$focusPercent%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        androidx.compose.material3.Slider(
                            value = currentFocal,
                            onValueChange = { value ->
                                AppearanceSettingsRepository.update { prev ->
                                    val updatedMap = prev.profileCardFocalByEffect.toMutableMap()
                                    updatedMap[prev.profileCardEffect.name] = value.coerceIn(0f, 1f)
                                    prev.copy(
                                        profileCardFocalY = if (prev.profileCardEffect == com.nuvio.app.core.ui.appearance.NavPlayProfileCardEffect.THOR) value else prev.profileCardFocalY,
                                        profileCardFocalByEffect = updatedMap,
                                    )
                                }
                            },
                            valueRange = 0f..1f,
                        )
                    }
                }
            }
        }
    }
}

private data class AppLanguageSheetOption(
    val language: AppLanguage,
    val labelRes: StringResource,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceLanguageBottomSheet(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val options = remember {
        AppLanguage.entries.map { language ->
            AppLanguageSheetOption(
                language = language,
                labelRes = language.labelRes,
            )
        }
    }

    NuvioModalBottomSheet(
        onDismissRequest = {
            coroutineScope.launch {
                dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
            }
        },
        sheetState = sheetState,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        ) {
            item {
                Text(
                    text = stringResource(Res.string.settings_appearance_app_language_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }

            items(options) { option ->
                NuvioBottomSheetActionRow(
                    title = stringResource(option.labelRes),
                    selected = option.language == selectedLanguage,
                    onClick = {
                        onLanguageSelected(option.language)
                        coroutineScope.launch {
                            dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
                        }
                    },
                    trailingContent = {
                        if (option.language == selectedLanguage) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(Res.string.cd_selected),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
        }
    }
}
