package com.nuvio.app.core.ui.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

/**
 * Shared iOS 27 Liquid Glass navigation bar with optional large title,
 * circular back action, subtitle, and trailing glass actions.
 */
@Composable
fun LiquidGlassNavigationBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    largeTitle: Boolean = false,
    includeStatusBarPadding: Boolean = true,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val tokens = MaterialTheme.nuvio
    val statusTop = if (includeStatusBarPadding) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }
    val topScrim = Brush.verticalGradient(
        listOf(
            tokens.colors.background.copy(alpha = 0.88f),
            tokens.colors.background.copy(alpha = 0.50f),
            Color.Transparent,
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(topScrim)
            .padding(top = statusTop + 6.dp, bottom = if (largeTitle) 10.dp else 8.dp)
            .padding(horizontal = 16.dp),
    ) {
        if (largeTitle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (onBack != null) {
                    NuvioBackButton(
                        onClick = onBack,
                        buttonSize = 40.dp,
                        iconSize = 20.dp,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AnimatedContent(
                        targetState = title,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "lgNavLargeTitle",
                    ) { current ->
                        Text(
                            text = current,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 34.sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.9).sp,
                            ),
                            color = tokens.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        } else {
            GlassTopBar(
                title = title,
                subtitle = subtitle,
                onBack = onBack,
                hazeState = hazeState,
                actions = actions,
            )
        }
    }
}

/**
 * Shared floating iOS 27 Liquid Glass tab bar with an electric-blue glowing active capsule,
 * spring-animated sliding indicator, and subtle icon pop.
 */
@Composable
fun LiquidGlassTabBar(
    items: List<GlassNavItem>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    compact: Boolean = false,
) {
    if (items.isEmpty()) return
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val style = LocalGlassStyle.current
    val haptics = LocalHapticFeedback.current
    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val barHeight: Dp = if (compact) 52.dp else 64.dp
    val accentBlue = tokens.colors.accent

    GlassBottomBar(
        modifier = modifier,
        hazeState = hazeState,
        shape = RoundedCornerShape(32.dp),
        contentPadding = PaddingValues(5.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
        ) {
            val slotWidth = maxWidth / items.size
            val targetOffset = slotWidth * selectedIndex
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = anim.tabMorphSpring(),
                label = "iosTabBarIndicatorOffset",
            )
            val isTravelling = kotlin.math.abs((indicatorOffset - targetOffset).value) > 1.5f
            val lensSwell by animateFloatAsState(
                targetValue = if (isTravelling) 1f else 0f,
                animationSpec = anim.liquidSquishSpring(),
                label = "iosTabBarLensSwell",
            )

            // Active glowing electric-blue glass capsule
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .padding(2.dp)
                    .graphicsLayer {
                        scaleX = 1f + 0.05f * lensSwell
                        scaleY = 1f + 0.06f * lensSwell
                    }
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accentBlue.copy(alpha = 0.92f),
                                Color(0xFF1D4ED8).copy(alpha = 0.86f),
                            ),
                        ),
                    )
                    .border(
                        BorderStroke(
                            (0.8f + 0.3f * lensSwell).dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.56f * style.borderIntensity.coerceAtLeast(0.4f)),
                                    Color(0xFF93C5FD).copy(alpha = 0.24f),
                                ),
                            ),
                        ),
                        shape = RoundedCornerShape(26.dp),
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEach { item ->
                    val tint by animateColorAsState(
                        targetValue = if (item.selected) Color.White else tokens.colors.textSecondary.copy(alpha = 0.84f),
                        animationSpec = anim.fadeTween(baseMs = 150),
                        label = "iosTabItemTint",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (item.selected) 1.08f else 1f,
                        animationSpec = anim.pressSpring(),
                        label = "iosTabItemScale",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .liquidTouch(onClick = {
                                    if (anim.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    item.onClick()
                                }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(if (compact) 22.dp else 21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        if (!compact) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint,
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

/**
 * Apple Music-inspired pill Liquid Glass search bar with clear action, optional trailing icon,
 * and smooth animated focus illumination.
 */
@Composable
fun LiquidGlassSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    onSearchAction: (() -> Unit)? = null,
    clearContentDescription: String = "Clear",
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    val style = LocalGlassStyle.current
    val anim = LocalAnimationTokens.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var focused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> tokens.colors.accent.copy(alpha = 0.72f)
            isDark -> Color.White.copy(alpha = (0.22f * style.borderIntensity.coerceAtLeast(0.35f)).coerceIn(0.08f, 0.36f))
            else -> Color(0xFF0F172A).copy(alpha = 0.14f)
        },
        animationSpec = anim.fadeTween(baseMs = 160),
        label = "lgSearchBorder",
    )

    val capsuleHeight by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (focused) 54.dp else 48.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 380f),
        label = "lgSearchHeight",
    )
    val capsuleShape = RoundedCornerShape(LiquidTokens.Radii.SearchCapsule)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(capsuleHeight)
            .clip(capsuleShape)
            .background(if (isDark) LiquidTokens.Colors.NavPillFill else LiquidTokens.Colors.LavenderLightSurface)
            .border(BorderStroke(1.dp, borderColor), capsuleShape)
            .liquidFieldFocusRing(focused = focused)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (focused) tokens.colors.accentStrong else tokens.colors.textMuted,
                modifier = Modifier.size(20.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.colors.textMuted.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = tokens.colors.textPrimary,
                        textDirection = TextDirection.Content,
                    ),
                    cursorBrush = SolidColor(tokens.colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction?.invoke() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .onFocusChanged {
                            focused = it.isFocused
                            onFocusChange?.invoke(it.isFocused)
                        },
                )
            }
            if (value.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (isDark) 0.16f else 0.12f))
                        .liquidTouch{ onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = clearContentDescription,
                        tint = tokens.colors.textPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else {
                trailingAction?.invoke()
            }
        }
    }
}

/**
 * Floating iOS 27 Liquid Glass toolbar (horizontal action pill or vertical side rail).
 */
@Composable
fun LiquidGlassToolbar(
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    contentPadding: PaddingValues = if (vertical) {
        PaddingValues(horizontal = 8.dp, vertical = 12.dp)
    } else {
        PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    },
    spacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    val style = LocalGlassStyle.current
    val shape = RoundedCornerShape(if (vertical) 28.dp else 999.dp)
    GlassSurface(
        modifier = modifier,
        hazeState = hazeState,
        useBackdropBlur = hazeState != null && style.blurRadius > 0.dp,
        shape = shape,
        tintColor = Color(0xFF0A1120),
        tintAlpha = (style.tintOpacity + 0.16f).coerceIn(0.28f, 0.72f),
        contentPadding = contentPadding,
    ) {
        if (vertical) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                content()
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                content()
            }
        }
    }
}

/**
 * Compact action button designed for [LiquidGlassToolbar] with icon and optional tiny caption.
 */
@Composable
fun LiquidGlassToolbarButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    selected: Boolean = false,
    destructive: Boolean = false,
) {
    val tokens = MaterialTheme.nuvio
    val haptics = LocalHapticFeedback.current
    val anim = LocalAnimationTokens.current
    val tint = when {
        destructive -> LiquidGlassColors.Destructive
        selected -> tokens.colors.accentStrong
        else -> tokens.colors.textPrimary
    }
    Column(
        modifier = modifier
            .liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 0.90f, maxTiltDegrees = 1.5f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) tokens.colors.accent.copy(alpha = 0.22f) else Color.Transparent)
            .liquidTouch{
                if (anim.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = tint.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Floating iOS 27 Liquid Glass popover menu.
 */
@Composable
fun LiquidGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 8.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = LocalGlassStyle.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val containerColor = if (isDark) {
        Color(0xE011192A).copy(alpha = (0.76f + (1f - style.transparency) * 0.20f).coerceIn(0.74f, 0.96f))
    } else {
        Color(0xF5F8FAFF)
    }
    val rimBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = (0.36f * style.borderIntensity.coerceAtLeast(0.35f)).coerceIn(0.08f, 0.52f)),
            Color(0xFF60A5FA).copy(alpha = (0.14f * style.borderIntensity).coerceIn(0f, 0.22f)),
            Color.White.copy(alpha = (0.12f * style.borderIntensity).coerceIn(0f, 0.22f)),
        ),
    )
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = 216.dp),
        offset = offset,
        shape = RoundedCornerShape(24.dp),
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 20.dp,
        border = BorderStroke(0.9.dp, rimBrush),
        content = content,
    )
}

@Immutable
data class LiquidGlassContextMenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Native iOS 27 contextual menu with crisp icon + label rows, selection checkmarks,
 * destructive tinting, and hairline separators.
 */
@Composable
fun NativeStyleContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<LiquidGlassContextMenuAction>,
    modifier: Modifier = Modifier,
    title: String? = null,
    offset: DpOffset = DpOffset(0.dp, 8.dp),
) {
    val tokens = MaterialTheme.nuvio
    val haptics = LocalHapticFeedback.current
    val anim = LocalAnimationTokens.current

    LiquidGlassMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.colors.textMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = Color.White.copy(alpha = 0.10f),
            )
        }
        actions.forEachIndexed { index, action ->
            val contentColor = when {
                !action.enabled -> tokens.colors.textDisabled
                action.destructive -> LiquidGlassColors.Destructive
                action.selected -> tokens.colors.accentStrong
                else -> tokens.colors.textPrimary
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 1.dp)
                    .liquidGlassInteractive(maxOffsetDp = 2.5f, pressScale = 0.97f, maxTiltDegrees = 0.8f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (action.selected) tokens.colors.accent.copy(alpha = 0.16f) else Color.Transparent)
                    .liquidTouch(enabled = action.enabled) {
                        if (anim.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismissRequest()
                        action.onClick()
                    }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (action.icon != null) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (action.selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (action.selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = tokens.colors.accentStrong,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (index != actions.lastIndex && action.destructive != actions[index + 1].destructive) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
                    thickness = 0.5.dp,
                    color = Color.White.copy(alpha = 0.10f),
                )
            }
        }
    }
}

@Immutable
data class NativeSelectionOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
)

/**
 * Native iOS 27 option picker matching the Quality selector in the design reference:
 * clean title + circular close X, clear glass container, and crisp checkmark rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> NativeStyleSelectionSheet(
    visible: Boolean,
    title: String,
    options: List<NativeSelectionOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    onDismissRequest: () -> Unit,
    asDialog: Boolean = false,
) {
    if (!visible) return
    val tokens = MaterialTheme.nuvio
    val haptics = LocalHapticFeedback.current
    val anim = LocalAnimationTokens.current

    val listContent: @Composable ColumnScope.() -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                onClick = onDismissRequest,
                icon = Icons.Rounded.Close,
                contentDescription = "Close",
                size = 34.dp,
                iconSize = 16.dp,
                hazeState = null,
            )
        }
        options.forEachIndexed { index, option ->
            val selected = option.value == selectedValue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassInteractive(maxOffsetDp = 2.5f, pressScale = 0.98f, maxTiltDegrees = 0.8f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) tokens.colors.accent.copy(alpha = 0.16f) else Color.Transparent)
                    .liquidTouch{
                        if (anim.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option.value)
                        onDismissRequest()
                    }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (option.icon != null) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = if (selected) tokens.colors.accentStrong else tokens.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) tokens.colors.accentStrong else tokens.colors.textPrimary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!option.subtitle.isNullOrBlank()) {
                        Text(
                            text = option.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = tokens.colors.accentStrong,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (index != options.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    thickness = 0.5.dp,
                    color = Color.White.copy(alpha = 0.08f),
                )
            }
        }
    }

    if (asDialog) {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 360.dp),
                shape = RoundedCornerShape(26.dp),
                tintAlpha = 0.86f,
                useBackdropBlur = false,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(content = listContent)
            }
        }
    } else {
        LiquidGlassBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                content = listContent,
            )
        }
    }
}

/**
 * Clean monochrome OTT icon badge replacing glossy rainbow rounded squares.
 */
@Composable
fun NativeStyleSettingsIconBadge(
    icon: ImageVector,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = 20.dp,
    iconTint: Color = com.nuvio.app.core.ui.ott.NavPlayOttColors.TextPrimary.copy(alpha = 0.90f),
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Clean JioHotstar Help & Settings row:
 * crisp monochrome outline icon, bold white title, muted subtitle, optional value/badge, right chevron.
 */
@Composable
fun NativeStyleSettingsRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = LiquidGlassColors.Accent,
    badgeText: String? = null,
    trailingValue: String? = null,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 14.dp,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .liquidTouch(enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.colors.textPrimary.copy(alpha = 0.90f),
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandBlue.copy(alpha = 0.20f))
                    .border(
                        0.5.dp,
                        com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandBlue.copy(alpha = 0.48f),
                        RoundedCornerShape(4.dp),
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingContent != null) {
            trailingContent()
        } else if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
