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
    val Background = Color(0xFF05070D)
    val SurfaceElevated = Color(0xFF0E1424)
    val SurfaceCard = Color(0xFF131B2E)
    val SurfaceNav = Color(0xFF0A0F1C)
    val Accent = Color(0xFF60A5FA)
    val AccentSecondary = Color(0xFFA78BFA)
    val CyanHighlight = Color(0xFF38BDF8)
    val SpecularWhite = Color(0xFFFFFFFF)
}

object LiquidGlassGradients {
    val AmbientAurora = listOf(
        LiquidGlassColors.Accent.copy(alpha = 0.16f),
        LiquidGlassColors.AccentSecondary.copy(alpha = 0.12f),
        Color.Transparent,
    )

    val SpecularRim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.44f),
            LiquidGlassColors.Accent.copy(alpha = 0.36f),
            LiquidGlassColors.AccentSecondary.copy(alpha = 0.26f),
            Color.White.copy(alpha = 0.14f),
        ),
    )
}

object LiquidGlassDimensions {
    val CardRadius = 20.dp
    val PillRadius = 28.dp
    val SheetRadius = 26.dp
    val DialogRadius = 24.dp
}

/**
 * Level-1 ambient Liquid Glass backdrop with subtle midnight depth and radial crystal-violet lighting.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isLight) Color(0xFFF4F7FC) else LiquidGlassColors.Background),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isLight) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.12f),
                        radius = size.maxDimension * 0.60f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFA5B4FC).copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.86f, size.height * 0.34f),
                        radius = size.maxDimension * 0.55f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.65f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.86f),
                        radius = size.maxDimension * 0.58f,
                    ),
                )
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LiquidGlassColors.Accent.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.12f),
                        radius = size.maxDimension * 0.55f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LiquidGlassColors.AccentSecondary.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.86f, size.height * 0.32f),
                        radius = size.maxDimension * 0.50f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LiquidGlassColors.CyanHighlight.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.88f),
                        radius = size.maxDimension * 0.55f,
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
    content: @Composable RowScope.() -> Unit,
) {
    GlassButton(
        onClick = onClick,
        modifier = modifier.colorOsFluidDragMotion(maxOffsetDp = 5f, pressScale = 0.96f, maxTiltDegrees = 2f),
        enabled = enabled,
        variant = variant,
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
