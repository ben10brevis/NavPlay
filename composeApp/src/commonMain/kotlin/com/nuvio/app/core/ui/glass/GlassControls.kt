package com.nuvio.app.core.ui.glass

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

enum class GlassButtonStyle {
    ACCENT_GRADIENT,
    FROSTED,
    SUBTLE,
}

@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: GlassButtonStyle = GlassButtonStyle.FROSTED,
    shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    content: @Composable RowScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleX by animateFloatAsState(
        targetValue = if (pressed) anim.squishScaleX else 1f,
        animationSpec = anim.liquidSquishSpring(),
        label = "glassBtnScaleX",
    )
    val scaleY by animateFloatAsState(
        targetValue = if (pressed) anim.squishScaleY else 1f,
        animationSpec = anim.liquidSquishSpring(),
        label = "glassBtnScaleY",
    )

    val clickMod = Modifier
        .graphicsLayer {
            this.scaleX = scaleX
            this.scaleY = scaleY
            alpha = if (enabled) 1f else 0.45f
        }
        .clip(shape)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (anim.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        )

    when (variant) {
        GlassButtonStyle.ACCENT_GRADIENT -> {
            val brush = Brush.horizontalGradient(listOf(tokens.colors.accent, tokens.colors.accentStrong))
            Row(
                modifier = modifier
                    .then(clickMod)
                    .background(brush, shape)
                    .border(
                        BorderStroke(0.75.dp, Color.White.copy(alpha = 0.28f)),
                        shape = shape,
                    )
                    .padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
        GlassButtonStyle.FROSTED, GlassButtonStyle.SUBTLE -> {
            GlassSurface(
                modifier = modifier.then(clickMod),
                hazeState = hazeState,
                useBackdropBlur = variant == GlassButtonStyle.FROSTED && hazeState != null,
                tintAlpha = if (variant == GlassButtonStyle.FROSTED) 0.56f else 0.34f,
                shape = shape,
                elevation = if (variant == GlassButtonStyle.FROSTED) 8.dp else 0.dp,
                contentPadding = contentPadding,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    content = content,
                )
            }
        }
    }
}

@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true,
    selected: Boolean = false,
    tint: Color = if (selected) MaterialTheme.nuvio.colors.accentStrong else MaterialTheme.nuvio.colors.textPrimary,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) anim.pressScale else 1f,
        animationSpec = anim.pressSpring(),
        label = "glassIconBtnScale",
    )

    GlassSurface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    if (anim.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
            ),
        hazeState = hazeState,
        useBackdropBlur = hazeState != null,
        shape = CircleShape,
        tintColor = if (selected) tokens.colors.accent.copy(alpha = 0.32f) else LocalGlassStyle.current.backgroundTint,
        tintAlpha = if (selected) 0.48f else 0.54f,
        elevation = 6.dp,
    ) {
        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
fun GlassChip(
    label: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    hazeState: HazeState? = null,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            tokens.colors.accent.copy(alpha = 0.28f)
        } else {
            tokens.colors.surfaceCard.copy(alpha = 0.56f)
        },
        animationSpec = anim.fadeTween(),
        label = "glassChipBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            tokens.colors.accentStrong.copy(alpha = 0.85f)
        } else {
            Color.White.copy(alpha = 0.16f)
        },
        animationSpec = anim.fadeTween(),
        label = "glassChipBorder",
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .colorOsFluidDragMotion(maxOffsetDp = 3f, pressScale = 0.94f, maxTiltDegrees = 1.5f)
            .clip(CircleShape)
            .then(clickMod)
            .background(bgColor, CircleShape)
            .border(BorderStroke(0.85.dp, borderColor), CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (selected) tokens.colors.accentStrong else tokens.colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) tokens.colors.textPrimary else tokens.colors.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = tokens.colors.accentStrong,
            activeTrackColor = tokens.colors.accent,
            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
            activeTickColor = Color.White.copy(alpha = 0.45f),
            inactiveTickColor = Color.White.copy(alpha = 0.2f),
        ),
    )
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val tokens = MaterialTheme.nuvio
    GlassSurface(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        hazeState = null,
        useBackdropBlur = false,
        shape = RoundedCornerShape(16.dp),
        tintAlpha = 0.48f,
        elevation = 0.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = tokens.colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.colors.textPrimary),
                    cursorBrush = SolidColor(tokens.colors.accentStrong),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            trailingContent?.invoke()
        }
    }
}

@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClear: () -> Unit = { onQueryChange("") },
    onSubmit: () -> Unit = {},
    hazeState: HazeState? = LocalNavPlayHazeState.current,
) {
    val tokens = MaterialTheme.nuvio
    GlassSurface(
        modifier = modifier.fillMaxWidth().heightIn(min = 50.dp),
        hazeState = hazeState,
        useBackdropBlur = hazeState != null,
        shape = RoundedCornerShape(25.dp),
        tintAlpha = 0.56f,
        elevation = 8.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = tokens.colors.accentStrong,
                modifier = Modifier.size(20.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.colors.textPrimary),
                    cursorBrush = SolidColor(tokens.colors.accentStrong),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = tokens.colors.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClear),
                )
            }
        }
    }
}

@Composable
fun <T> GlassDropdown(
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    leadingLabel: String? = null,
) {
    val tokens = MaterialTheme.nuvio
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        GlassSurface(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = true },
            hazeState = null,
            useBackdropBlur = false,
            shape = RoundedCornerShape(14.dp),
            tintAlpha = 0.52f,
            elevation = 2.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!leadingLabel.isNullOrBlank()) {
                    Text(
                        text = leadingLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.colors.textMuted,
                    )
                }
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    tint = tokens.colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val menuBg = if (isDark) Color(0xEA141926) else Color(0xF5FCFDFF)
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(26.dp),
            containerColor = menuBg,
            shadowElevation = 18.dp,
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.colors.textPrimary,
                        )
                    },
                    onClick = {
                        expanded = false
                        onOptionSelected(value)
                    },
                )
            }
        }
    }
}
