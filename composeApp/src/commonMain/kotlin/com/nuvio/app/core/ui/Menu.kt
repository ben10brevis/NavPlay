package com.nuvio.app.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.liquidGlassInteractive

private val MenuShape = RoundedCornerShape(14.dp)

private val MenuMinWidth = 204.dp

@Composable
fun Menu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(NuvioTokens.Space.none, NuvioTokens.Space.s8),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val glassStyle = LocalGlassStyle.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val containerColor = when {
        !glassStyle.enabled -> if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.Elevated else Color(0xFFFCFDFF)
        isDark -> Color(0xFF0F141F).copy(alpha = (0.72f + (1f - glassStyle.transparency) * 0.22f).coerceIn(0.64f, 0.92f))
        else -> Color(0xFFFCFDFF).copy(alpha = 0.86f)
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            if (isDark) Color.White.copy(alpha = (0.42f * glassStyle.borderIntensity).coerceIn(0.14f, 0.50f)) else Color(0xFFCBD5E1),
            com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan.copy(alpha = if (isDark) 0.14f else 0.06f),
            if (isDark) Color.White.copy(alpha = (0.12f * glassStyle.borderIntensity).coerceIn(0.04f, 0.20f)) else Color(0xFFE2E8F0),
        ),
    )
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = MenuMinWidth),
        offset = offset,
        shape = MenuShape,
        containerColor = containerColor,
        tonalElevation = tokens.elevation.flat,
        shadowElevation = 18.dp,
        border = BorderStroke(0.75.dp, rimBrush),
        content = content,
    )
}

@Composable
fun MenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) tokens.colors.accent.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = anim.fadeTween(baseMs = 150),
        label = "iosMenuItemBg",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .liquidGlassInteractive(maxOffsetDp = 3f, pressScale = 0.965f, maxTiltDegrees = 1f)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = when {
                !enabled -> tokens.colors.textDisabled
                selected -> tokens.colors.accentStrong
                else -> tokens.colors.textPrimary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = tokens.colors.accentStrong,
                modifier = Modifier.size(tokens.icons.md),
            )
        }
    }
}
