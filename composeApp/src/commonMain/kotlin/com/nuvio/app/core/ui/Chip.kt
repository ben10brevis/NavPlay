package com.nuvio.app.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.nuvio.app.core.ui.glass.GlassSurface
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.liquidGlassInteractive

@Composable
fun Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = MaterialTheme.nuvio
    val style = LocalGlassStyle.current
    GlassSurface(
        modifier = modifier
            .liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 0.94f, maxTiltDegrees = 2f)
            .clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        tintColor = if (selected) tokens.colors.accent else style.backgroundTint,
        tintAlpha = when {
            !enabled -> 0.16f
            selected -> 0.36f
            else -> style.tintOpacity
        },
        useBackdropBlur = false,
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> tokens.colors.textDisabled
                selected -> tokens.colors.textPrimary
                else -> tokens.colors.textMuted
            },
            modifier = Modifier.padding(
                horizontal = NuvioTokens.Space.s12,
                vertical = tokens.components.chipVerticalPadding,
            ),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
