package com.nuvio.app.core.ui


import com.nuvio.app.core.ui.glass.liquidTouch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.liquidGlassInteractive

private val SheetShape = RoundedCornerShape(30.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuvioModalBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.nuvio.colors.surfaceSheet,
    contentColor: Color = MaterialTheme.nuvio.colors.textPrimary,
    showDragHandle: Boolean = true,
    fullHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (usesNativeNuvioBottomSheet) {
        NuvioNativeModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            containerColor = containerColor,
            contentColor = contentColor,
            showDragHandle = showDragHandle,
            fullHeight = fullHeight,
            content = content,
        )
    } else {
        val tokens = MaterialTheme.nuvio
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val glassStyle = com.nuvio.app.core.ui.glass.LocalGlassStyle.current
        val sheetBg = when {
            !glassStyle.enabled -> if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.BackgroundSecondary else containerColor
            isDark -> Color(0xFF0C1018).copy(alpha = (0.76f + (1f - glassStyle.transparency) * 0.20f).coerceIn(0.68f, 0.94f))
            else -> containerColor.copy(alpha = 0.88f)
        }
        val rimBrush = Brush.linearGradient(
            listOf(
                if (isDark) Color.White.copy(alpha = (0.42f * glassStyle.borderIntensity).coerceIn(0.14f, 0.50f)) else Color(0xFFCBD5E1),
                com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandCyan.copy(alpha = if (isDark) 0.12f else 0.06f),
                if (isDark) Color.White.copy(alpha = (0.12f * glassStyle.borderIntensity).coerceIn(0.04f, 0.20f)) else Color(0xFFE2E8F0),
            ),
        )
        val resolvedSheetShape = RoundedCornerShape(
            topStart = com.nuvio.app.core.ui.ott.NavPlayOttDimens.SheetCornerRadius,
            topEnd = com.nuvio.app.core.ui.ott.NavPlayOttDimens.SheetCornerRadius,
            bottomStart = 20.dp,
            bottomEnd = 20.dp,
        )
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            shape = RectangleShape,
            containerColor = Color.Transparent,
            contentColor = contentColor,
            scrimColor = Color.Black.copy(alpha = if (isDark) 0.72f else 0.30f),
            dragHandle = null,
        ) {
            CompositionLocalProvider(LocalBottomInsetsConsumed provides true) {
                Box(
                    modifier = modifier
                        .padding(horizontal = NuvioTokens.Space.s6, vertical = NuvioTokens.Space.s6)
                        .clip(resolvedSheetShape)
                        .border(0.75.dp, rimBrush, resolvedSheetShape),
                ) {
                    com.nuvio.app.core.ui.glass.TrueLiquidGlassSurface(
                        modifier = Modifier.matchParentSize(),
                        shape = resolvedSheetShape,
                        tintAlpha = if (isDark) 0.72f else 0.84f,
                        cornerRadius = com.nuvio.app.core.ui.ott.NavPlayOttDimens.SheetCornerRadius,
                        material = com.nuvio.app.core.ui.glass.GlassMaterialMode.REGULAR,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(sheetBg.copy(alpha = if (glassStyle.enabled) 0.42f else 1f)),
                    ) {
                        if (showDragHandle) {
                            NuvioBottomSheetDragHandle(Modifier.align(Alignment.CenterHorizontally))
                        }
                        content()
                    }
                }
            }
        }
    }
}

@Composable
fun NuvioBottomSheetDivider(
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    HorizontalDivider(
        modifier = modifier.padding(horizontal = tokens.spacing.screenHorizontal),
        thickness = tokens.borders.hairline,
        color = tokens.colors.borderDefault,
    )
}

@Composable
fun NuvioBottomSheetActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NuvioTokens.Space.s10, vertical = NuvioTokens.Space.s2)
            .heightIn(min = NuvioTokens.Space.s56)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) tokens.colors.accent.copy(alpha = 0.14f) else Color.Transparent)
            .liquidTouch(onClick = onClick)
            .padding(horizontal = NuvioTokens.Space.s10, vertical = NuvioTokens.Space.s8),
        horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(NuvioTokens.Space.s36)
                    .clip(RoundedCornerShape(11.dp))
                    .background(tokens.colors.accent.copy(alpha = tokens.opacity.selected)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tokens.colors.accent,
                    modifier = Modifier.size(NuvioTokens.Icon.md),
                )
            }
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else null,
            color = tokens.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailingContent?.invoke(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
suspend fun dismissNuvioBottomSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
) {
    if (usesNativeNuvioBottomSheet) {
        dismissNativeNuvioBottomSheet()
    } else if (sheetState.isVisible) {
        sheetState.hide()
    }
    onDismiss()
}

@Composable
private fun NuvioBottomSheetDragHandle(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Box(
        modifier = modifier
            .padding(top = NuvioTokens.Space.s10, bottom = NuvioTokens.Space.s6)
            .size(width = NuvioTokens.Space.s40, height = 4.5.dp)
            .clip(MaterialTheme.nuvio.shapes.chip)
            .background(if (isDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.16f)),
    )
}
