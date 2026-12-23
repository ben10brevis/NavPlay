package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    title: String? = null,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val style = LocalGlassStyle.current
    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = tokens.colors.textPrimary,
        shape = sheetShape,
        dragHandle = null,
        modifier = modifier,
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = style.copy(cornerRadius = 30.dp),
            hazeState = hazeState,
            useBackdropBlur = hazeState != null,
            shape = sheetShape,
            tintAlpha = if (style.enabled) (style.tintOpacity + 0.24f).coerceIn(0.32f, 0.92f) else 0.96f,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                content()
            }
        }
    }
}

@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val style = LocalGlassStyle.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            modifier = modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 460.dp),
            style = style.copy(cornerRadius = style.cornerRadius.coerceIn(16.dp, 30.dp)),
            hazeState = hazeState,
            useBackdropBlur = hazeState != null,
            tintAlpha = if (style.enabled) (style.tintOpacity + 0.36f).coerceIn(0.42f, 0.92f) else 0.96f,
            contentPadding = PaddingValues(22.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.colors.textSecondary,
                        )
                    }
                }
                content()
                if (actions != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
            }
        }
    }
}

@Composable
fun GlassLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    strokeWidth: Dp = 3.dp,
) {
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val transition = if (anim.isMotionActive) {
        rememberInfiniteTransition(label = "navplaySpinner")
    } else {
        null
    }
    val rotationState = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (860 / anim.speedMultiplier).toInt().coerceAtLeast(350),
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "navplaySpinnerAngle",
    )
    val pulseState = transition?.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (1100 / anim.speedMultiplier).toInt().coerceAtLeast(450),
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "navplaySpinnerPulse",
    )
    val accent = tokens.colors.accent
    val accentStrong = tokens.colors.accentStrong

    Canvas(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val strokePx = strokeWidth.toPx()
                val brush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.22f to accent.copy(alpha = 0.25f),
                    0.65f to accentStrong.copy(alpha = 0.85f),
                    0.95f to Color.White.copy(alpha = 0.96f),
                    1.00f to Color.Transparent,
                )
                onDrawBehind {
                    val pulse = pulseState?.value ?: 0.85f
                    val rotation = rotationState?.value ?: 45f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f * pulse),
                        style = Stroke(width = strokePx),
                    )
                    rotate(degrees = rotation) {
                        drawArc(
                            brush = brush,
                            startAngle = 15f,
                            sweepAngle = 290f,
                            useCenter = false,
                            alpha = pulse,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }
            },
    ) {}
}
