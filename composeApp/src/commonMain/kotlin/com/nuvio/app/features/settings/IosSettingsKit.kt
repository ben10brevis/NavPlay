package com.nuvio.app.features.settings
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.glass.LiquidGlassColors
import com.nuvio.app.core.ui.glass.NativeStyleSettingsIconBadge
import com.nuvio.app.core.ui.glass.liquidGlassInteractive
import com.nuvio.app.core.ui.nuvio

/**
 * Authentic iOS 27 Settings hero header card for top-level internal pages
 * (centered glossy rounded-square icon, bold title, concise description).
 */
@Composable
internal fun IosSettingsHeroHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconColor: Color,
    isTablet: Boolean = false,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(com.nuvio.app.core.ui.ott.NavPlayOttColors.Elevated)
                .border(0.75.dp, com.nuvio.app.core.ui.ott.NavPlayOttColors.BorderSubtle, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.colors.textPrimary,
                )
                if (!badgeText.isNullOrBlank()) {
                    IosSettingsStatusBadge(text = badgeText, color = com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan)
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )
        }
    }
}

/**
 * Muted explanatory footer caption rendered directly underneath an iOS inset grouped section.
 */
@Composable
internal fun IosSettingsFooterCaption(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
        color = MaterialTheme.nuvio.colors.textMuted,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/**
 * Subtle right-aligned value label for iOS Settings rows (e.g. "1080p", "English", "Auto").
 */
@Composable
internal fun IosSettingsValueText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.nuvio.colors.textMuted,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(end = 4.dp),
    )
}

/**
 * Compact rounded status pill (e.g. "Connected", "New", "Active", "Beta").
 */
@Composable
internal fun IosSettingsStatusBadge(
    text: String,
    color: Color = LiquidGlassColors.Accent,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.20f))
            .border(0.6.dp, color.copy(alpha = 0.42f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
        )
    }
}

/**
 * Clean inset rounded iOS Settings text input replacing boxy Material OutlinedTextField.
 */
@Composable
internal fun IosSettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 6,
    enabled: Boolean = true,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.Elevated else Color(0xFF0F172A).copy(alpha = 0.06f)
    val borderColor = when {
        isError -> LiquidGlassColors.Destructive.copy(alpha = 0.78f)
        focused -> com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandBlue.copy(alpha = 0.85f)
        isDark -> com.nuvio.app.core.ui.ott.NavPlayOttColors.BorderSubtle
        else -> Color(0xFF0F172A).copy(alpha = 0.10f)
    }

    Column(
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = tokens.colors.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(bgColor)
                .border(if (focused || isError) 1.1.dp else 0.6.dp, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.colors.textMuted.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.colors.textPrimary),
                    cursorBrush = SolidColor(tokens.colors.accent),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (trailingContent != null) {
                trailingContent()
            } else if (value.isNotEmpty() && enabled) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (isDark) 0.16f else 0.12f))
                        .liquidTouch{ onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = tokens.colors.textMuted,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

/**
 * Clean iOS Settings pill button (Primary blue, Secondary subtle slate, or Destructive red).
 */
@Composable
internal fun IosSettingsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    primary: Boolean = false,
    icon: ImageVector? = null,
    height: Dp = 44.dp,
) {
    val tokens = MaterialTheme.nuvio
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = when {
        !enabled -> if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.Card else Color.Black.copy(alpha = 0.05f)
        destructive -> LiquidGlassColors.Destructive.copy(alpha = if (primary) 0.92f else 0.14f)
        primary -> com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandBlue
        isDark -> com.nuvio.app.core.ui.ott.NavPlayOttColors.Elevated
        else -> Color(0xFF0F172A).copy(alpha = 0.07f)
    }
    val borderColor = when {
        !enabled -> Color.Transparent
        destructive -> LiquidGlassColors.Destructive.copy(alpha = 0.40f)
        primary -> Color.Transparent
        isDark -> com.nuvio.app.core.ui.ott.NavPlayOttColors.BorderSubtle
        else -> Color(0xFF0F172A).copy(alpha = 0.08f)
    }
    val textColor = when {
        !enabled -> tokens.colors.textDisabled
        destructive && !primary -> LiquidGlassColors.Destructive
        primary -> Color.White
        else -> tokens.colors.textPrimary
    }
    val btnShape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .height(height)
            .clip(btnShape)
            .background(bgColor)
            .border(0.75.dp, borderColor, btnShape)
            .liquidTouch(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Clean selectable iOS pill chip replacing Material FilterChip inside Settings pages.
 */
@Composable
internal fun IosSettingsOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    com.nuvio.app.core.ui.ott.OttFilterChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}

/**
 * Compact metric summary tile used inside Storage, Downloads, and Diagnostics dashboards.
 */
@Composable
internal fun IosSettingsStatTile(
    label: String,
    value: String,
    accent: Color = LiquidGlassColors.Accent,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.Card else Color.White)
            .border(0.6.dp, if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.BorderSubtle else Color(0xFF0F172A).copy(alpha = 0.06f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Sleek horizontal iOS Settings usage/progress bar.
 */
@Composable
internal fun IosSettingsProgressBar(
    fraction: Float,
    color: Color = LiquidGlassColors.Accent,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.08f)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandBlue,
                                com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan,
                            ),
                        ),
                    ),
            )
        }
    }
}
