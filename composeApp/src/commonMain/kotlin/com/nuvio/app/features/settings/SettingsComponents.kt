package com.nuvio.app.features.settings
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.glass.GlassCard
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.NativeStyleSettingsIconBadge
import com.nuvio.app.core.ui.glass.liquidGlassInteractive
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.LocalNuvioListItemSpacing
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.NuvioActionLabel
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.NuvioDragHandle
import com.nuvio.app.core.ui.NuvioSectionLabel
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioConsumePointerEvents
import com.nuvio.app.features.home.HomeCatalogSettingsItem
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_homescreen_collection_with_addon
import nuvio.composeapp.generated.resources.settings_homescreen_display_name
import nuvio.composeapp.generated.resources.settings_homescreen_hero_source
import nuvio.composeapp.generated.resources.settings_homescreen_hidden
import nuvio.composeapp.generated.resources.settings_homescreen_not_in_hero
import nuvio.composeapp.generated.resources.settings_homescreen_pinned
import nuvio.composeapp.generated.resources.settings_homescreen_pinned_to_top
import nuvio.composeapp.generated.resources.settings_homescreen_reorder
import nuvio.composeapp.generated.resources.settings_homescreen_visible
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableCollectionItemScope

@Composable
private fun SettingsCard(
    isTablet: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassStyle = com.nuvio.app.core.ui.glass.LocalGlassStyle.current
    val shape = RoundedCornerShape(18.dp)
    val fillBrush = if (glassStyle.enabled && isDark) {
        androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.03f),
            ),
        )
    } else if (isDark) {
        androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface),
        )
    } else {
        androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.92f), Color(0xFFF8FAFC).copy(alpha = 0.86f)),
        )
    }
    val border = if (isDark) Color.White.copy(alpha = if (glassStyle.enabled) 0.18f else 0.08f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillBrush)
            .border(0.75.dp, border, shape),
        content = content,
    )
}

@Composable
internal fun SettingsGroup(
    isTablet: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsCard(
        isTablet = isTablet,
        modifier = modifier,
    ) {
        Column(content = content)
    }
}

@Composable
internal fun Modifier.settingsCardSegment(
    isFirst: Boolean,
    isLast: Boolean,
    isLifted: Boolean = false,
): Modifier {
    val tokens = MaterialTheme.nuvio
    val glassStyle = LocalGlassStyle.current
    val gap = LocalNuvioListItemSpacing.current ?: tokens.spacing.listGap
    val radius = NuvioTokens.Radius.card
    val surfaceColor = if (glassStyle.enabled) {
        glassStyle.backgroundTint.copy(alpha = glassStyle.tintOpacity)
    } else {
        tokens.colors.surface
    }
    val borderColor = tokens.colors.borderSubtle
    val borderWidth = tokens.borders.hairline
    val roundTop = isFirst || isLifted
    val roundBottom = isLast || isLifted
    val shape = RoundedCornerShape(
        topStart = if (roundTop) radius else 0.dp,
        topEnd = if (roundTop) radius else 0.dp,
        bottomStart = if (roundBottom) radius else 0.dp,
        bottomEnd = if (roundBottom) radius else 0.dp,
    )
    return this
        .then(
            if (isLast) {
                Modifier
            } else {
                Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, (placeable.height - gap.roundToPx()).coerceAtLeast(0)) {
                        placeable.place(0, 0)
                    }
                }
            },
        )
        .shadow(elevation = if (isLifted) NuvioTokens.Space.s8 else 0.dp, shape = shape, clip = false)
        .drawBehind {
            val cornerRadius = radius.toPx()
            val top = if (roundTop) 0f else -2 * cornerRadius
            val bottom = if (roundBottom) size.height else size.height + 2 * cornerRadius
            val stroke = borderWidth.toPx()
            clipRect {
                drawRoundRect(
                    color = surfaceColor,
                    topLeft = Offset(0f, top),
                    size = Size(size.width, bottom - top),
                    cornerRadius = CornerRadius(cornerRadius),
                )
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(stroke / 2, top + stroke / 2),
                    size = Size(size.width - stroke, bottom - top - stroke),
                    cornerRadius = CornerRadius(cornerRadius),
                    style = Stroke(stroke),
                )
            }
        }
        .clip(shape)
}

@Composable
internal fun SettingsGroupDivider(
    isTablet: Boolean,
    leadingInset: Dp = if (isTablet) 56.dp else 52.dp,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    HorizontalDivider(
        modifier = Modifier.padding(start = leadingInset, end = 16.dp),
        thickness = 0.6.dp,
        color = if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.Divider else Color(0xFF0F172A).copy(alpha = 0.08f),
    )
}

@Composable
internal fun TabletPageHeader(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Box(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .nuvioConsumePointerEvents(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.listGap),
        ) {
            if (showBack) {
                NuvioBackButton(
                    onClick = onBack,
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    containerColor = tokens.colors.surface,
                    contentColor = tokens.colors.textPrimary,
                    buttonSize = 38.dp,
                    iconSize = tokens.icons.md,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
internal fun SettingsSidebarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val primary = tokens.colors.accent
    val background = if (selected) primary.copy(alpha = tokens.opacity.hover) else Color.Transparent
    val iconChip = if (selected) primary.copy(alpha = tokens.opacity.selected) else Color.Transparent
    val contentColor = if (selected) tokens.colors.textPrimary else tokens.colors.textMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = tokens.spacing.listGap, vertical = NuvioTokens.Space.s2)
            .background(background, RoundedCornerShape(NuvioTokens.Space.s10))
            .liquidTouch(onClick = onClick)
            .padding(horizontal = tokens.spacing.screenHorizontal, vertical = tokens.spacing.listGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(tokens.icons.xl),
            color = iconChip,
            shape = RoundedCornerShape(NuvioTokens.Radius.md),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) primary else contentColor,
                )
            }
        }
        Spacer(modifier = Modifier.width(tokens.spacing.listGap))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
internal fun SettingsSection(
    title: String,
    isTablet: Boolean,
    footer: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isTablet) 20.dp else 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = tokens.colors.textPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        content()
        if (!footer.isNullOrBlank()) {
            IosSettingsFooterCaption(text = footer)
        }
    }
}

@Composable
internal fun SettingsNavigationRow(
    title: String,
    description: String?,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    iconColor: Color? = null,
    value: String? = null,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    isTablet: Boolean,
    horizontalPadding: Dp = if (isTablet) 20.dp else 16.dp,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val iconSize = if (isTablet) 36.dp else 32.dp
    val verticalPadding = if (isTablet) 14.dp else 12.dp
    val badgeColor = iconColor ?: tokens.colors.accent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassInteractive(maxOffsetDp = 2.5f, pressScale = 0.985f, maxTiltDegrees = 0.5f)
            .liquidTouch(enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
            .alpha(if (enabled) NuvioTokens.Opacity.visible else tokens.opacity.medium),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
                .widthIn(max = if (isTablet) 560.dp else Dp.Unspecified),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null || iconPainter != null) {
                if (iconPainter != null) {
                    Surface(
                        modifier = Modifier.size(iconSize),
                        color = badgeColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape((iconSize.value * 0.28f).dp),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.24f)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.foundation.Image(
                                painter = iconPainter,
                                contentDescription = null,
                                modifier = Modifier.size(if (isTablet) 24.dp else 20.dp),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                } else if (icon != null) {
                    NativeStyleSettingsIconBadge(
                        icon = icon,
                        containerColor = badgeColor,
                        size = iconSize,
                        iconSize = if (isTablet) 20.dp else 18.dp,
                    )
                }
                Spacer(modifier = Modifier.width(if (isTablet) 14.dp else 12.dp))
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (!value.isNullOrBlank()) {
            IosSettingsValueText(text = value)
        }
        if (trailingContent != null) {
            trailingContent.invoke(this)
        } else if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.colors.textMuted.copy(alpha = 0.58f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun Ios27ToggleSwitch(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            tokens.colors.accent
        } else if (isDark) {
            Color.White.copy(alpha = 0.16f)
        } else {
            Color(0xFF0F172A).copy(alpha = 0.14f)
        },
        animationSpec = anim.fadeTween(baseMs = 170),
        label = "iosSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = anim.iosBouncySpring(),
        label = "iosSwitchThumb",
    )
    Box(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .liquidGlassInteractive(maxOffsetDp = 3f, pressScale = 0.92f, maxTiltDegrees = 1f)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 0.75.dp,
                color = if (checked) Color.White.copy(alpha = 0.28f) else tokens.colors.borderSubtle,
                shape = CircleShape,
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(width = 26.dp, height = 24.dp)
                .shadow(elevation = 4.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    description: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    isTablet: Boolean,
    icon: ImageVector? = null,
    iconColor: Color? = null,
    horizontalPadding: Dp = if (isTablet) 20.dp else 16.dp,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val verticalPadding = if (isTablet) 14.dp else 12.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassInteractive(maxOffsetDp = 2.5f, pressScale = 0.985f, maxTiltDegrees = 0.5f)
            .liquidTouch(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            NativeStyleSettingsIconBadge(
                icon = icon,
                containerColor = iconColor ?: tokens.colors.accent,
                size = if (isTablet) 34.dp else 32.dp,
                iconSize = if (isTablet) 19.dp else 18.dp,
            )
            Spacer(modifier = Modifier.width(if (isTablet) 14.dp else 12.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
                .widthIn(max = if (isTablet) 560.dp else Dp.Unspecified)
                .alpha(if (enabled) NuvioTokens.Opacity.visible else tokens.opacity.medium),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
        }
        LiquidGlassToggle(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            contentDescriptionText = title,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsChipRow(
    title: String,
    description: String,
    isTablet: Boolean,
    footer: String? = null,
    chips: @Composable FlowRowScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isTablet) 20.dp else 16.dp,
                vertical = if (isTablet) 16.dp else 14.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = chips,
        )
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )
        }
    }
}

@Composable
internal fun HomescreenCatalogRow(
    item: HomeCatalogSettingsItem,
    isTablet: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onTitleChange: (String) -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    dragHandleScope: ReorderableCollectionItemScope?,
    onPinnedDragAttempt: () -> Unit = {},
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPadding = if (isTablet) 20.dp else 16.dp
    val verticalPadding = if (isTablet) 18.dp else 16.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidTouch{ onExpandedChange(!expanded) }
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
                    .then(if (isTablet) Modifier.widthIn(max = 560.dp) else Modifier),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (item.isCollection) {
                        stringResource(Res.string.settings_homescreen_collection_with_addon, item.addonName)
                    } else {
                        item.addonName
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textMuted,
                )
                Text(
                    text = buildString {
                        append(
                            if (item.enabled) {
                                stringResource(Res.string.settings_homescreen_visible)
                            } else {
                                stringResource(Res.string.settings_homescreen_hidden)
                            },
                        )
                        if (item.isCollection) {
                            if (item.isPinnedToTop) {
                                append(" • ")
                                append(stringResource(Res.string.settings_homescreen_pinned_to_top))
                            }
                        } else {
                            append(" • ")
                            append(
                                if (item.heroSourceEnabled) {
                                    stringResource(Res.string.settings_homescreen_hero_source)
                                } else {
                                    stringResource(Res.string.settings_homescreen_not_in_hero)
                                },
                            )
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassToggle(
                    checked = item.enabled,
                    enabled = true,
                    onCheckedChange = onEnabledChange,
                    contentDescriptionText = item.displayTitle,
                )
                if (item.isPinnedToTop) {
                    IconButton(
                        onClick = onPinnedDragAttempt,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(Res.string.settings_homescreen_pinned),
                            tint = tokens.colors.textMuted.copy(alpha = tokens.opacity.medium),
                        )
                    }
                } else if (item.canReorder && dragHandleScope != null) {
                    with(dragHandleScope) {
                        NuvioDragHandle(
                            contentDescription = stringResource(Res.string.settings_homescreen_reorder),
                            tint = tokens.colors.textMuted,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = expanded && !item.isCollection) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IosSettingsTextField(
                    value = item.customTitle,
                    onValueChange = onTitleChange,
                    label = stringResource(Res.string.settings_homescreen_display_name),
                    placeholder = item.defaultTitle,
                    singleLine = true,
                )
            }
        }
    }
}

