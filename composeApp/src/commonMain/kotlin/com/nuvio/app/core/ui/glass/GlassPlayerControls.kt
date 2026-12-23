package com.nuvio.app.core.ui.glass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayButtonSize
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

@Composable
fun GlassPlayerControls(
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    extraActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val appearance = LocalAppearanceSettings.current
    val tokens = MaterialTheme.nuvio
    val primarySize: Dp = when (appearance.playerButtonSize) {
        NavPlayButtonSize.SMALL -> 52.dp
        NavPlayButtonSize.MEDIUM -> 62.dp
        NavPlayButtonSize.LARGE -> 74.dp
    }
    val secondarySize: Dp = when (appearance.playerButtonSize) {
        NavPlayButtonSize.SMALL -> 40.dp
        NavPlayButtonSize.MEDIUM -> 48.dp
        NavPlayButtonSize.LARGE -> 56.dp
    }

    // Clear water Liquid Glass for media player (blur = 0 to keep video crisp)
    GlassSurface(
        modifier = modifier.liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 0.97f, maxTiltDegrees = 1.5f),
        hazeState = hazeState,
        useBackdropBlur = hazeState != null,
        shape = RoundedCornerShape(36.dp),
        tintColor = Color.White,
        tintAlpha = appearance.playerGlassOpacity.coerceIn(0.10f, 0.24f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (appearance.playerShowSeekButtons) {
                GlassIconButton(
                    onClick = onSeekBackward,
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "Rewind 10s",
                    size = secondarySize,
                    iconSize = secondarySize * 0.48f,
                    hazeState = hazeState,
                )
            }
            GlassIconButton(
                onClick = onPlayPause,
                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                size = primarySize,
                iconSize = primarySize * 0.52f,
                selected = true,
                tint = tokens.colors.textPrimary,
                hazeState = null,
            )
            if (appearance.playerShowSeekButtons) {
                GlassIconButton(
                    onClick = onSeekForward,
                    icon = Icons.Rounded.Forward10,
                    contentDescription = "Forward 10s",
                    size = secondarySize,
                    iconSize = secondarySize * 0.48f,
                    hazeState = null,
                )
            }
            extraActions?.invoke(this)
        }
    }
}

@Composable
fun GlassPlayerPillBar(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val appearance = LocalAppearanceSettings.current
    GlassSurface(
        modifier = modifier,
        hazeState = hazeState,
        useBackdropBlur = hazeState != null,
        shape = CircleShape,
        tintColor = Color(0xFF0A0C12),
        tintAlpha = appearance.playerGlassOpacity,
        contentPadding = contentPadding,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}
