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
    val Background = Color(0xFF070910)
    val SurfaceElevated = Color(0xFF101522)
    val SurfaceCard = Color(0xFF161D2E)
    val SurfaceNav = Color(0xFF0B101D)
    val Accent = Color(0xFF60A5FA)
    val AccentSecondary = Color(0xFFA78BFA)
    val CyanHighlight = Color(0xFF38BDF8)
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
    val CardRadius = 24.dp
    val PillRadius = 32.dp
    val SheetRadius = 30.dp
    val DialogRadius = 28.dp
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
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.10f),
                        radius = size.maxDimension * 0.58f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryAccent.copy(alpha = 0.15f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.86f, size.height * 0.30f),
                        radius = size.maxDimension * 0.52f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.94f),
                        radius = size.maxDimension * 0.58f,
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
