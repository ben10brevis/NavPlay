package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayDragMotionQuality
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState

/**
 * Interactive Liquid Glass touch physics:
 * - Immediate press compression & inward deformation
 * - Directional elastic stretch toward drag direction
 * - Moving specular reflection highlight following the finger
 * - Spring release with subtle overshoot back to rest
 */
fun Modifier.liquidGlassInteractive(
    maxOffsetDp: Float = 8f,
    pressScale: Float = 0.94f,
    maxTiltDegrees: Float = 3.5f,
    reflectionEnabled: Boolean = true,
): Modifier = composed {
    val appearance = LocalAppearanceSettings.current
    val style = LocalGlassStyle.current
    val quality = appearance.dragMotionQuality
    val animFactor = (appearance.liquidGlass.animationIntensity * 0.85f + 0.15f).coerceIn(0.2f, 1f)
    if (!appearance.animationsEnabled || quality == NavPlayDragMotionQuality.OFF) {
        return@composed this
    }

    var isPressed by remember { mutableStateOf(false) }
    var targetDx by remember { mutableFloatStateOf(0f) }
    var targetDy by remember { mutableFloatStateOf(0f) }
    var touchOffset by remember { mutableStateOf<Offset?>(null) }

    val springSpec = spring<Float>(
        dampingRatio = 0.56f,
        stiffness = 380f,
    )

    val resolvedPressScale = 1f - ((1f - pressScale) * (0.35f + 0.65f * animFactor))
    val scale by animateFloatAsState(
        targetValue = if (isPressed) resolvedPressScale else 1f,
        animationSpec = springSpec,
        label = "lgPressScale",
    )
    val dx by animateFloatAsState(
        targetValue = targetDx,
        animationSpec = springSpec,
        label = "lgDragDx",
    )
    val dy by animateFloatAsState(
        targetValue = targetDy,
        animationSpec = springSpec,
        label = "lgDragDy",
    )
    val reflectionAlpha by animateFloatAsState(
        targetValue = if (isPressed && reflectionEnabled && style.enabled) 0.24f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
        label = "lgReflectionAlpha",
    )

    val maxPx = with(LocalDensity.current) { maxOffsetDp.dp.toPx() } * (0.35f + 0.65f * animFactor)

    this
        .pointerInput(quality, maxPx) {
            awaitPointerEventScope {
                var downPos: Offset? = null
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull()
                    if (change == null) {
                        isPressed = false
                        targetDx = 0f
                        targetDy = 0f
                        downPos = null
                        continue
                    }
                    if (change.pressed) {
                        if (!isPressed) {
                            isPressed = true
                            downPos = change.position
                        }
                        touchOffset = change.position
                        val origin = downPos ?: change.position
                        val delta = change.position - origin
                        targetDx = (delta.x * 0.28f).coerceIn(-maxPx, maxPx)
                        targetDy = (delta.y * 0.28f).coerceIn(-maxPx, maxPx)
                    } else {
                        isPressed = false
                        targetDx = 0f
                        targetDy = 0f
                        downPos = null
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            val pos = touchOffset
            if (reflectionAlpha > 0.005f && pos != null) {
                val radius = size.maxDimension * 0.55f
                if (radius > 1f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = reflectionAlpha),
                                Color(0xFF38BDF8).copy(alpha = reflectionAlpha * 0.35f),
                                Color.Transparent,
                            ),
                            center = pos,
                            radius = radius,
                        ),
                    )
                }
            }
        }
        .graphicsLayer {
            val stretch = if (maxPx > 0f) {
                (kotlin.math.abs(dx) - kotlin.math.abs(dy)) / maxPx * 0.05f
            } else {
                0f
            }
            scaleX = (scale + stretch).coerceIn(0.86f, 1.10f)
            scaleY = (scale - stretch * 0.65f).coerceIn(0.86f, 1.10f)
            translationX = dx
            translationY = dy
            if (maxPx > 0f) {
                rotationZ = (dx / maxPx) * maxTiltDegrees
            }
        }
}

/**
 * Connected Liquid Glass Button Group (iOS 27 merging capsule effect).
 *
 * When [connected] is true, adjacent items smoothly close their gap, flatten inner corners,
 * and merge into a single continuous Liquid Glass capsule with flowing specular rim highlights.
 * When [connected] is false, items separate smoothly into individual rounded Liquid Glass pills.
 */
@Composable
fun ConnectedLiquidGlassGroup(
    itemCount: Int,
    modifier: Modifier = Modifier,
    connected: Boolean = true,
    outerRadius: Dp = 26.dp,
    separatedGap: Dp = 10.dp,
    tintColor: Color = LocalGlassStyle.current.backgroundTint,
    tintAlpha: Float = LocalGlassStyle.current.tintOpacity,
    useBackdropBlur: Boolean = true,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    itemContent: @Composable (index: Int, shape: Shape) -> Unit,
) {
    if (itemCount <= 0) return

    val mergeProgress by animateFloatAsState(
        targetValue = if (connected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "connectedGlassMerge",
    )
    val gapDp by animateDpAsState(
        targetValue = if (connected) 0.dp else separatedGap,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "connectedGlassGap",
    )
    val innerCorner = lerp(outerRadius, 0.dp, mergeProgress.coerceIn(0f, 1f))
    val containerShape = RoundedCornerShape(outerRadius)

    val rowContent: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(gapDp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (index in 0 until itemCount) {
                val itemShape = when {
                    itemCount == 1 -> RoundedCornerShape(outerRadius)
                    index == 0 -> RoundedCornerShape(
                        topStart = outerRadius,
                        bottomStart = outerRadius,
                        topEnd = innerCorner,
                        bottomEnd = innerCorner,
                    )
                    index == itemCount - 1 -> RoundedCornerShape(
                        topStart = innerCorner,
                        bottomStart = innerCorner,
                        topEnd = outerRadius,
                        bottomEnd = outerRadius,
                    )
                    else -> RoundedCornerShape(innerCorner)
                }
                itemContent(index, itemShape)
            }
        }
    }

    if (mergeProgress > 0.5f) {
        GlassSurface(
            modifier = modifier.liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 0.98f, maxTiltDegrees = 1.5f),
            shape = containerShape,
            tintColor = tintColor,
            tintAlpha = tintAlpha,
            useBackdropBlur = useBackdropBlur,
            hazeState = hazeState,
        ) {
            rowContent()
        }
    } else {
        Box(modifier = modifier) {
            rowContent()
        }
    }
}

/**
 * Interactive Liquid Glass Segmented Control built on [ConnectedLiquidGlassGroup].
 */
@Composable
fun LiquidGlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
) {
    val tokens = MaterialTheme.nuvio
    val haptics = LocalHapticFeedback.current
    ConnectedLiquidGlassGroup(
        itemCount = options.size,
        modifier = modifier,
        connected = true,
        outerRadius = height / 2,
        hazeState = hazeState,
    ) { index, shape ->
        val selected = index == selectedIndex
        Box(
            modifier = Modifier
                .height(height)
                .clip(shape)
                .then(
                    if (selected) {
                        Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        tokens.colors.accent.copy(alpha = 0.34f),
                                        tokens.colors.accentStrong.copy(alpha = 0.24f),
                                    ),
                                ),
                            )
                            .border(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.65f),
                                        tokens.colors.accent.copy(alpha = 0.35f),
                                    ),
                                ),
                                shape,
                            )
                    } else {
                        Modifier
                    },
                )
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(index)
                }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = options[index],
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (selected) tokens.colors.textPrimary else tokens.colors.textMuted,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
