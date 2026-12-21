package com.nuvio.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.player.*
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private enum class CaptionPreset(val label: String) {
    Cinema("Cinema"),
    Netflix("Netflix"),
    AppleGlass("Apple Glass"),
    AnimeCrisp("Anime Crisp"),
}

@Composable
internal fun SubtitleAppearanceSettings(
    style: SubtitleStyleState,
    isTablet: Boolean = false,
    enabled: Boolean = true,
    onStyleChanged: (SubtitleStyleState) -> Unit,
) {
    var showFonts by remember { mutableStateOf(false) }
    var showEdgeMenu by remember { mutableStateOf(false) }
    var showBgMenu by remember { mutableStateOf(false) }
    var colorTarget by remember { mutableStateOf<String?>(null) }

    val selectedPreset = remember(style) {
        when {
            style.backgroundColor.alpha in 0.45f..0.72f && style.appearance.backgroundRadius >= 12 -> CaptionPreset.AppleGlass
            style.bold && style.outlineEnabled && style.backgroundColor.alpha < 0.05f -> CaptionPreset.AnimeCrisp
            style.outlineEnabled && style.appearance.shadowEnabled && style.backgroundColor.alpha < 0.05f -> CaptionPreset.Netflix
            !style.outlineEnabled && style.appearance.shadowEnabled && style.backgroundColor.alpha < 0.05f -> CaptionPreset.Cinema
            else -> null
        }
    }

    val swatchColors = remember {
        listOf(
            Color.White,
            Color(0xFFFFF5D6),
            Color(0xFFFACC15),
            Color(0xFF38BDF8),
            Color(0xFF4ADE80),
            Color(0xFFF9A8D4),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFF182A35), Color(0xFF53646B), Color(0xFF1C2934))),
                    RoundedCornerShape(16.dp),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(Res.string.subtitle_preview),
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
            )
            Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), contentAlignment = Alignment.Center) {
                StyledSubtitleText(stringResource(Res.string.subtitle_preview_text), style)
            }
        }

        Text(
            text = "Subtitles & Captions",
            color = NavPlayOttColors.TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        // Quick presets
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Quick presets",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CaptionPreset.entries.forEach { preset ->
                    val isSelected = selectedPreset == preset
                    Surface(
                        onClick = {
                            if (!enabled) return@Surface
                            val updated = when (preset) {
                                CaptionPreset.Cinema -> style.copy(
                                    bold = false,
                                    textColor = Color(0xFFFFF5D6),
                                    backgroundColor = Color.Black.copy(alpha = 0f),
                                    outlineEnabled = false,
                                    appearance = style.appearance.copy(shadowEnabled = true, shadowOpacity = 70, shadowSize = 4, backgroundRadius = 0),
                                )
                                CaptionPreset.Netflix -> style.copy(
                                    bold = false,
                                    textColor = Color.White,
                                    backgroundColor = Color.Black.copy(alpha = 0f),
                                    outlineEnabled = true,
                                    outlineWidth = 2,
                                    appearance = style.appearance.copy(shadowEnabled = true, shadowOpacity = 80, shadowSize = 3, backgroundRadius = 0),
                                )
                                CaptionPreset.AppleGlass -> style.copy(
                                    bold = false,
                                    textColor = Color.White,
                                    backgroundColor = Color.Black.copy(alpha = 0.58f),
                                    outlineEnabled = false,
                                    appearance = style.appearance.copy(shadowEnabled = true, shadowOpacity = 60, shadowSize = 2, backgroundRadius = 16),
                                )
                                CaptionPreset.AnimeCrisp -> style.copy(
                                    bold = true,
                                    textColor = Color.White,
                                    backgroundColor = Color.Black.copy(alpha = 0f),
                                    outlineEnabled = true,
                                    outlineWidth = 3,
                                    appearance = style.appearance.copy(shadowEnabled = false, backgroundRadius = 0),
                                )
                            }
                            onStyleChanged(updated)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) Color.White else NavPlayOttColors.BackgroundSecondary,
                        border = BorderStroke(
                            0.75.dp,
                            if (isSelected) Color.White else Color.White.copy(alpha = 0.14f),
                        ),
                    ) {
                        Text(
                            text = preset.label,
                            color = if (isSelected) Color.Black else Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // Caption font size stepper
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Caption font size",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Display scale for dialogue text",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
            Surface(
                shape = CircleShape,
                color = NavPlayOttColors.BackgroundSecondary,
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease font size",
                        tint = Color.White,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(enabled = enabled && style.fontSizeSp > subtitleFontSizeRangeSp.first) {
                                onStyleChanged(style.copy(fontSizeSp = (style.fontSizeSp - 2).coerceIn(subtitleFontSizeRangeSp)))
                            },
                    )
                    Text(
                        text = "${style.fontSizeSp}sp",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase font size",
                        tint = Color.White,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(enabled = enabled && style.fontSizeSp < subtitleFontSizeRangeSp.last) {
                                onStyleChanged(style.copy(fontSizeSp = (style.fontSizeSp + 2).coerceIn(subtitleFontSizeRangeSp)))
                            },
                    )
                }
            }
        }

        // Caption font dropdown
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Caption font",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Typography style for dialogue lines",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
            CaptionDropdownPill(
                label = subtitleFontLabel(style.appearance.fontId),
                enabled = enabled,
                onClick = { showFonts = true },
            )
        }

        // Bold caption text
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Bold caption text",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Makes dialogue thicker and easier to scan",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
            LiquidGlassToggle(
                checked = style.bold,
                enabled = enabled,
                onCheckedChange = { onStyleChanged(style.copy(bold = it)) },
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        // Text color swatches
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Text color",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitleColorLabel(style.textColor),
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                swatchColors.forEach { swatch ->
                    val isSelected = style.textColor.copy(alpha = 1f) == swatch
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 38.dp else 32.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.5.dp, Color.White, CircleShape)
                                } else {
                                    Modifier.border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                },
                            )
                            .clickable(enabled = enabled) {
                                onStyleChanged(style.copy(textColor = swatch.copy(alpha = style.textColor.alpha)))
                            },
                    )
                }
            }
        }

        // Text edge & outline dropdown
        val edgeLabel = when {
            style.outlineEnabled && style.appearance.shadowEnabled -> "Outline & Shadow"
            style.outlineEnabled -> "Crisp Outline"
            style.appearance.shadowEnabled -> "Soft Shadow"
            else -> "None"
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Text edge & outline",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Crisp outline or shadow for bright scenes",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
            Box {
                CaptionDropdownPill(
                    label = edgeLabel,
                    enabled = enabled,
                    onClick = { showEdgeMenu = true },
                )
                DropdownMenu(
                    expanded = showEdgeMenu,
                    onDismissRequest = { showEdgeMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("None") },
                        onClick = {
                            showEdgeMenu = false
                            onStyleChanged(style.copy(outlineEnabled = false, appearance = style.appearance.copy(shadowEnabled = false)))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Soft Shadow") },
                        onClick = {
                            showEdgeMenu = false
                            onStyleChanged(style.copy(outlineEnabled = false, appearance = style.appearance.copy(shadowEnabled = true, shadowOpacity = 70, shadowSize = 4)))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Crisp Outline") },
                        onClick = {
                            showEdgeMenu = false
                            onStyleChanged(style.copy(outlineEnabled = true, outlineWidth = 2, appearance = style.appearance.copy(shadowEnabled = false)))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Outline & Shadow") },
                        onClick = {
                            showEdgeMenu = false
                            onStyleChanged(style.copy(outlineEnabled = true, outlineWidth = 2, appearance = style.appearance.copy(shadowEnabled = true, shadowOpacity = 75, shadowSize = 3)))
                        },
                    )
                }
            }
        }

        // Caption background dropdown
        val bgLabel = when {
            style.backgroundColor.alpha <= 0.02f -> "None"
            style.appearance.backgroundRadius >= 12 -> "Glass Pill"
            style.backgroundColor.alpha >= 0.85f -> "Solid Box"
            else -> "Cinema Box"
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Caption background",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Pill, cinema glass, or solid box behind text",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
            Box {
                CaptionDropdownPill(
                    label = bgLabel,
                    enabled = enabled,
                    onClick = { showBgMenu = true },
                )
                DropdownMenu(
                    expanded = showBgMenu,
                    onDismissRequest = { showBgMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("None") },
                        onClick = {
                            showBgMenu = false
                            onStyleChanged(style.copy(backgroundColor = style.backgroundColor.copy(alpha = 0f)))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Glass Pill") },
                        onClick = {
                            showBgMenu = false
                            onStyleChanged(style.copy(backgroundColor = Color.Black.copy(alpha = 0.58f), appearance = style.appearance.copy(backgroundRadius = 16)))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Cinema Box") },
                        onClick = {
                            showBgMenu = false
                            onStyleChanged(style.copy(backgroundColor = Color.Black.copy(alpha = 0.65f), appearance = style.appearance.copy(backgroundRadius = 6)))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Solid Box") },
                        onClick = {
                            showBgMenu = false
                            onStyleChanged(style.copy(backgroundColor = Color.Black.copy(alpha = 0.92f), appearance = style.appearance.copy(backgroundRadius = 4)))
                        },
                    )
                }
            }
        }

        // Background opacity slider
        val bgOpacityPercent = (style.backgroundColor.alpha * 100).roundToInt()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Background opacity",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "$bgOpacityPercent%",
                    color = NavPlayOttColors.TextMuted,
                    fontSize = 14.sp,
                )
            }
            Slider(
                value = bgOpacityPercent.toFloat(),
                onValueChange = { value ->
                    val snapped = ((value / 5f).roundToInt() * 5).coerceIn(0, 100)
                    onStyleChanged(style.copy(backgroundColor = style.backgroundColor.copy(alpha = snapped / 100f)))
                },
                valueRange = 0f..100f,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                ),
            )
        }

        SettingsGroup(isTablet) {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_playback_subtitle_vertical_offset),
                value = style.bottomOffset,
                valueText = { it.toString() },
                valueRange = 0..200,
                step = 5,
                isTablet = isTablet,
                enabled = enabled,
                onValueChange = { onStyleChanged(style.copy(bottomOffset = it)) },
            )
        }
        IosSettingsButton(
            text = stringResource(Res.string.subtitle_reset_appearance),
            onClick = { onStyleChanged(style.resetAppearance()) },
            enabled = enabled,
            destructive = true,
        )
    }
    if (showFonts) {
        SubtitleFontPicker(
            selectedId = style.appearance.fontId,
            onSelect = { onStyleChanged(style.copy(appearance = style.appearance.copy(fontId = it))) },
            onDismiss = { showFonts = false },
        )
    }
    colorTarget?.let { target ->
        val color = when (target) {
            "background" -> style.backgroundColor
            "outline" -> style.outlineColor
            else -> style.textColor
        }
        val title = when (target) {
            "background" -> Res.string.settings_playback_subtitle_background_color
            "outline" -> Res.string.settings_playback_subtitle_outline_color
            else -> Res.string.settings_playback_subtitle_text_color
        }
        SubtitleColorDialog(
            title = stringResource(title),
            colors = SubtitleColorSwatches + Color.Black,
            selectedColor = color.copy(alpha = 1f),
            onColorSelected = {
                val selected = it.copy(alpha = color.alpha)
                onStyleChanged(
                    when (target) {
                        "background" -> style.copy(backgroundColor = selected)
                        "outline" -> style.copy(outlineColor = selected)
                        else -> style.copy(textColor = selected)
                    },
                )
                colorTarget = null
            },
            onDismiss = { colorTarget = null },
        )
    }
}

@Composable
private fun CaptionDropdownPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = NavPlayOttColors.BackgroundSecondary,
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
