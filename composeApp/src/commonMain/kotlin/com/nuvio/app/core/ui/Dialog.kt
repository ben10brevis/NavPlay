package com.nuvio.app.core.ui


import com.nuvio.app.core.ui.glass.liquidTouch
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.nuvio.app.core.ui.glass.liquidGlassInteractive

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
    val dialogBg = when {
        !glassStyle.enabled -> if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.BackgroundSecondary else Color(0xFFFCFDFF)
        isDark -> Color(0xFF0D111A).copy(alpha = (0.72f + (1f - glassStyle.transparency) * 0.22f).coerceIn(0.66f, 0.94f))
        else -> Color(0xFFF8FAFF).copy(alpha = 0.86f)
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            if (isDark) Color.White.copy(alpha = (0.44f * glassStyle.borderIntensity).coerceIn(0.14f, 0.52f)) else Color(0xFFCBD5E1),
            com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan.copy(alpha = if (isDark) 0.14f else 0.08f),
            if (isDark) Color.White.copy(alpha = (0.14f * glassStyle.borderIntensity).coerceIn(0.05f, 0.22f)) else Color(0xFFE2E8F0),
        ),
    )
    BasicAlertDialog(onDismissRequest = onDismissRequest, properties = properties) {
        val dialogShape = RoundedCornerShape(com.nuvio.app.core.ui.ott.NavPlayOttDimens.DialogCornerRadius)
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = tokens.components.dialogMaxWidth),
            shape = dialogShape,
            color = Color.Transparent,
            contentColor = tokens.colors.textPrimary,
            shadowElevation = 20.dp,
            border = BorderStroke(0.75.dp, rimBrush),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                com.nuvio.app.core.ui.glass.TrueLiquidGlassSurface(
                    modifier = Modifier.matchParentSize(),
                    shape = dialogShape,
                    tintAlpha = if (isDark) 0.72f else 0.86f,
                    cornerRadius = com.nuvio.app.core.ui.ott.NavPlayOttDimens.DialogCornerRadius,
                    material = com.nuvio.app.core.ui.glass.GlassMaterialMode.REGULAR,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(dialogBg.copy(alpha = if (glassStyle.enabled) 0.44f else 1f))
                        .padding(tokens.spacing.dialogPadding),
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
        DialogButtonStyle.Destructive -> Color(0xFFFF453A)
    }
    val tintAlpha = when (style) {
        DialogButtonStyle.Primary -> if (enabled) 0.90f else 0.30f
        DialogButtonStyle.Secondary -> if (enabled) 0.38f else 0.18f
        DialogButtonStyle.Destructive -> if (enabled) 0.88f else 0.30f
    }
    val contentColor = when {
        !enabled -> tokens.colors.textDisabled
        style == DialogButtonStyle.Primary || style == DialogButtonStyle.Destructive -> Color.White
        else -> tokens.colors.textPrimary
    }
    GlassSurface(
        modifier = modifier
            .heightIn(min = NuvioTokens.Space.s48)
            .liquidTouch(
                enabled = enabled && !loading,
                clipShape = CircleShape,
                onClick = onClick,
            ),
        shape = CircleShape,
        tintColor = containerColor,
        tintAlpha = tintAlpha,
        useBackdropBlur = false,
        contentPadding = PaddingValues(horizontal = NuvioTokens.Space.s16),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
            .liquidGlassInteractive(maxOffsetDp = 3f, pressScale = 0.97f, maxTiltDegrees = 1f)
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
