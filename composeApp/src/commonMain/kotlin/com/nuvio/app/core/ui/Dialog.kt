package com.nuvio.app.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.glass.GlassSurface
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.colorOsFluidDragMotion

enum class DialogButtonStyle {
    Primary,
    Secondary,
    Destructive,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogSurface(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    properties: DialogProperties = DialogProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val glassStyle = LocalGlassStyle.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dialogAlpha = if (glassStyle.enabled) {
        (glassStyle.tintOpacity + 0.44f).coerceIn(0.46f, 0.94f)
    } else {
        1f
    }
    val dialogBg = if (glassStyle.enabled) {
        (if (isDark) Color(0xFF0E1320) else Color(0xFFFCFDFF)).copy(alpha = dialogAlpha)
    } else {
        tokens.colors.surfaceDialog
    }
    val borderAlphaTop = if (glassStyle.enabled) {
        ((if (isDark) 0.40f else 0.90f) * glassStyle.borderIntensity).coerceIn(0.04f, 0.92f)
    } else {
        0.14f
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = borderAlphaTop),
            tokens.colors.accent.copy(alpha = if (glassStyle.enabled) 0.20f * glassStyle.borderIntensity else 0f),
            Color.White.copy(alpha = borderAlphaTop * 0.35f),
        ),
    )
    BasicAlertDialog(onDismissRequest = onDismissRequest, properties = properties) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = tokens.components.dialogMaxWidth),
            shape = RoundedCornerShape(glassStyle.cornerRadius.coerceIn(14.dp, 30.dp)),
            color = dialogBg,
            contentColor = tokens.colors.textPrimary,
            shadowElevation = if (glassStyle.enabled) 18.dp else 12.dp,
            border = BorderStroke(0.9.dp, rimBrush),
        ) {
            Column(
                modifier = Modifier.padding(tokens.spacing.dialogPadding),
                verticalArrangement = Arrangement.spacedBy(tokens.spacing.listGap),
            ) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.colors.textPrimary,
                    )
                }
                if (message != null) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.colors.textSecondary,
                    )
                }
                content()
            }
        }
    }
}

@Composable
fun DialogButtons(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = NuvioTokens.Space.s8),
    ) { measurables, constraints ->
        val gap = NuvioTokens.Space.s10.roundToPx()
        val width = constraints.maxWidth
        val totalGap = gap * (measurables.size - 1).coerceAtLeast(0)
        val itemWidth = (width - totalGap) / measurables.size.coerceAtLeast(1)
        if (measurables.all { it.maxIntrinsicWidth(constraints.maxHeight) <= itemWidth }) {
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(itemWidth)) }
            layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
                placeables.forEachIndexed { index, placeable ->
                    placeable.placeRelative(index * (itemWidth + gap), 0)
                }
            }
        } else {
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(width)) }.asReversed()
            layout(width, placeables.sumOf { it.height } + totalGap) {
                var y = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height + gap
                }
            }
        }
    }
}

@Composable
fun DialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: DialogButtonStyle = DialogButtonStyle.Secondary,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val tokens = MaterialTheme.nuvio
    val glassStyle = LocalGlassStyle.current
    val containerColor = when (style) {
        DialogButtonStyle.Primary -> tokens.colors.accent
        DialogButtonStyle.Secondary -> glassStyle.backgroundTint
        DialogButtonStyle.Destructive -> tokens.colors.danger
    }
    val tintAlpha = when (style) {
        DialogButtonStyle.Primary -> if (enabled) 0.52f else 0.24f
        DialogButtonStyle.Secondary -> if (enabled) 0.42f else 0.20f
        DialogButtonStyle.Destructive -> if (enabled) 0.52f else 0.24f
    }
    val contentColor = if (enabled) tokens.colors.textPrimary else tokens.colors.textDisabled
    GlassSurface(
        modifier = modifier
            .heightIn(min = NuvioTokens.Space.s48)
            .colorOsFluidDragMotion(maxOffsetDp = 4f, pressScale = 0.94f, maxTiltDegrees = 1.5f)
            .clickable(enabled = enabled && !loading, onClick = onClick),
        shape = CircleShape,
        tintColor = containerColor,
        tintAlpha = tintAlpha,
        useBackdropBlur = false,
        contentPadding = PaddingValues(horizontal = NuvioTokens.Space.s16),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                NuvioLoadingIndicator(
                    modifier = Modifier.size(tokens.icons.sm),
                    color = contentColor,
                )
                Spacer(modifier = Modifier.width(NuvioTokens.Space.s8))
            }
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DialogOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    role: Role = Role.RadioButton,
    leading: (@Composable () -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            tokens.colors.accent.copy(alpha = 0.18f)
        } else {
            tokens.colors.textPrimary.copy(alpha = tokens.opacity.subtle)
        },
        animationSpec = anim.fadeTween(baseMs = 150),
        label = "dialogOptionBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) tokens.colors.accent.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = anim.fadeTween(baseMs = 150),
        label = "dialogOptionBorder",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .colorOsFluidDragMotion(maxOffsetDp = 3f, pressScale = 0.97f, maxTiltDegrees = 1f)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(18.dp))
            .selectable(selected = selected, enabled = enabled, role = role, onClick = onClick)
            .padding(horizontal = NuvioTokens.Space.s14, vertical = NuvioTokens.Space.s12),
        horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s2),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else null,
                color = if (enabled) tokens.colors.textPrimary else tokens.colors.textDisabled,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = tokens.colors.accent,
                modifier = Modifier.size(tokens.icons.md),
            )
        }
    }
}
