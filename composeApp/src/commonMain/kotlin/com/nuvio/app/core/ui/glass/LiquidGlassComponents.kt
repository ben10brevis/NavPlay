package com.nuvio.app.core.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

object LiquidGlassColors {
    val Background = Color(0xFF08090D)
    val SurfaceElevated = Color(0xFF101116)
    val SurfaceCard = Color(0xFF171920)
    val SurfaceNav = Color(0xFF0B0D13)
    val Accent = Color(0xFF2B7FFF)
    val AccentBright = Color(0xFF38BDF8)
    val AccentSecondary = Color(0xFF6B5BFF)
    val CyanHighlight = Color(0xFF38BDF8)
    val Destructive = Color(0xFFEF4444)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val SpecularWhite = Color(0xFFFFFFFF)
}

object LiquidGlassGradients {
    val AmbientAurora = listOf(
        LiquidGlassColors.Accent.copy(alpha = 0.18f),
        LiquidGlassColors.AccentSecondary.copy(alpha = 0.14f),
        Color.Transparent,
    )

    val SpecularRim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.52f),
            LiquidGlassColors.Accent.copy(alpha = 0.36f),
            LiquidGlassColors.AccentSecondary.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.18f),
        ),
    )
}

object LiquidGlassDimensions {
    val CardRadius = 14.dp
    val PillRadius = 12.dp
    val SheetRadius = 24.dp
    val DialogRadius = 20.dp
}

/**
 * Level-1 ambient iOS 27 Liquid Glass backdrop with soft top/bottom atmospheric aura washes.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isLight) Color(0xFFF2F4FB) else LiquidGlassColors.Background),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isLight) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.20f, size.height * 0.10f),
                        radius = size.maxDimension * 0.62f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryAccent.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.86f, size.height * 0.34f),
                        radius = size.maxDimension * 0.56f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF7DD3FC).copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.94f),
                        radius = size.maxDimension * 0.60f,
                    ),
                )
            } else {
                // Deep obsidian-sapphire aurora ribbon glow inspired by iOS 27 Liquid Glass references
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2563EB).copy(alpha = 0.24f),
                            Color(0xFF38BDF8).copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.08f),
                        radius = size.maxDimension * 0.62f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF7C3AED).copy(alpha = 0.18f),
                            Color(0xFF4F46E5).copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.90f, size.height * 0.26f),
                        radius = size.maxDimension * 0.56f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0EA5E9).copy(alpha = 0.16f),
                            Color(0xFF6366F1).copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.42f, size.height * 0.72f),
                        radius = size.maxDimension * 0.64f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.68f, size.height * 0.96f),
                        radius = size.maxDimension * 0.52f,
                    ),
                )
            }
        }
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LiquidGlassDimensions.CardRadius),
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        hazeState = hazeState,
        shape = shape,
        useBackdropBlur = true,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LiquidGlassDimensions.CardRadius),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        modifier = modifier,
        hazeState = LocalNavPlayHazeState.current,
        shape = shape,
        onClick = onClick,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: GlassButtonStyle = GlassButtonStyle.FROSTED,
    shape: Shape = androidx.compose.foundation.shape.CircleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    GlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        variant = variant,
        shape = shape,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun LiquidGlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Text(
        text = title,
        style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        modifier = modifier,
    )
}
