package com.nuvio.app.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.glass.GlassBarSurface
import com.nuvio.app.core.ui.glass.GlassMaterialMode
import com.nuvio.app.core.ui.jelly.JellyMotion
import com.nuvio.app.core.ui.jelly.JellyTabRow
import com.nuvio.app.core.ui.jelly.JellyTabTargets
import com.nuvio.app.core.ui.jelly.drawJellyGlow
import com.nuvio.app.core.ui.jelly.drawJellyPill
import com.nuvio.app.core.ui.jelly.jellyPillPath
import com.nuvio.app.core.ui.jelly.jellyTabLabelHeight
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.max

internal actual val floatingNavigationGlowSupported: Boolean
    get() = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU

@Composable
internal actual fun FloatingNavigationBar(
    items: List<FloatingNavigationItem>,
    modifier: Modifier,
    scrollState: NuvioNavBarScrollState?,
    hazeState: HazeState?,
    contentPadding: PaddingValues,
    compactSize: Boolean,
    glowEnabled: Boolean,
) {
    if (items.isEmpty()) return
    val showGlow = !floatingNavigationGlowSupported || glowEnabled
    val glowStrength by animateFloatAsState(
        targetValue = if (showGlow) 1f else 0f,
        animationSpec = tween(420, easing = NuvioTokens.Motion.standard),
        label = "nav_glow_strength",
    )
    val tokens = MaterialTheme.nuvio
    val appearance = com.nuvio.app.core.ui.appearance.LocalAppearanceSettings.current
    val accentColor = tokens.colors.accent
    val isLightSurface = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val selectedSurface = if (isLightSurface) {
        Color.Black.copy(alpha = 0.06f)
    } else {
        accentColor.copy(alpha = NuvioTokens.Opacity.selected)
    }
    val labelFraction by animateFloatAsState(
        targetValue = scrollState?.labelVisibility ?: 1f,
        animationSpec = if (appearance.animationsEnabled) {
            tween(NuvioTokens.Motion.sheetEnterMillis, easing = NuvioTokens.Motion.standard)
        } else {
            tween(0)
        },
        label = "jelly_labels",
    )
    val isDynamicIslandSplit = appearance.navBarDynamicIslandEnabled &&
        !compactSize &&
        items.size >= 2 &&
        labelFraction > 0.5f
    val iconSize = if (compactSize) 24.dp else 26.dp
    val labelHeight = jellyTabLabelHeight(items, compactSize)
    val configuredBaseHeight = appearance.navBarHeightDp.dp
    val trackHeight = maxOf(
        (configuredBaseHeight - 14.dp) + (if (compactSize) 8.dp else 16.dp) * labelFraction,
        iconSize + labelHeight * labelFraction + 16.dp,
    )
    val navCornerShape = RoundedCornerShape(appearance.navBarCornerRadiusDp.coerceIn(0, 50).dp)
    val widthFraction = appearance.navBarWidthFraction.coerceIn(0.72f, 1.0f)
    val maxBarWidth = 420.dp * widthFraction
    val horizontalPadding = (50.dp - 34.dp * labelFraction) * widthFraction
    val splitFraction by animateFloatAsState(
        targetValue = if (isDynamicIslandSplit) 1f else 0f,
        animationSpec = if (appearance.animationsEnabled) {
            spring(stiffness = 300f, dampingRatio = 0.64f)
        } else {
            tween(0)
        },
        label = "dynamic_island_split_fraction",
    )
    val splitGap = (10f * splitFraction).dp
    val metaballBlendK = if (splitFraction < 0.02f) {
        0.dp
    } else {
        (kotlin.math.sin(splitFraction.toDouble() * kotlin.math.PI) * 26.0).toFloat().dp
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .padding(horizontal = horizontalPadding)
            .graphicsLayer {
                translationY = 4.dp.toPx() * (1f - labelFraction)
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (appearance.navBarDynamicIslandEnabled && !compactSize && items.size >= 2) {
            val detachedItem = items.firstOrNull { it.isSearch } ?: items.last()
            val mainItems = items.filterNot { it === detachedItem }
            val densityLocal = LocalDensity.current
            val trackHeightPx = with(densityLocal) { trackHeight.toPx() }
            val gapPx = with(densityLocal) { splitGap.toPx() }
            val isUnifiedGlass = splitFraction < 0.98f
            val isMergedCapsule = splitFraction <= 0.02f

            BoxWithConstraints(
                modifier = Modifier
                    .widthIn(max = maxBarWidth)
                    .fillMaxWidth()
                    .height(trackHeight),
            ) {
                val mergedSlotWidth = maxWidth / items.size
                val detachedWidth = trackHeight * splitFraction + mergedSlotWidth * (1f - splitFraction)
                val detachedWidthPx = with(densityLocal) { detachedWidth.toPx() }
                val totalW = with(densityLocal) { maxWidth.toPx() }

                // During merge / split transition, render unified sminPoly metaball or merged single capsule
                if (isUnifiedGlass && totalW > 0f) {
                    if (isMergedCapsule) {
                        GlassBarSurface(
                            hazeState = hazeState,
                            modifier = Modifier.matchParentSize(),
                            glowStrength = glowStrength,
                            cornerRadiusDp = trackHeight / 2,
                            material = GlassMaterialMode.REGULAR,
                            shape1Rect = Rect(0f, 0f, totalW, trackHeightPx),
                            shape2Rect = null,
                            radius2Dp = trackHeight / 2,
                            blendKDp = 0.dp,
                        )
                    } else {
                        val mainW = (totalW - detachedWidthPx - gapPx).coerceAtLeast(trackHeightPx)
                        val r1 = Rect(0f, 0f, mainW, trackHeightPx)
                        val r2 = Rect(
                            totalW - detachedWidthPx,
                            0f,
                            totalW,
                            trackHeightPx,
                        )
                        GlassBarSurface(
                            hazeState = hazeState,
                            modifier = Modifier.matchParentSize(),
                            glowStrength = glowStrength,
                            cornerRadiusDp = trackHeight / 2,
                            material = GlassMaterialMode.REGULAR,
                            shape1Rect = r1,
                            shape2Rect = r2,
                            radius2Dp = trackHeight / 2,
                            blendKDp = metaballBlendK,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(trackHeight),
                    horizontalArrangement = Arrangement.spacedBy(splitGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JellyFloatingBarPill(
                        items = mainItems,
                        modifier = Modifier
                            .weight(1f)
                            .height(trackHeight),
                        labelFraction = labelFraction,
                        compactSize = compactSize,
                        iconSize = iconSize,
                        navCornerShape = RoundedCornerShape(50),
                        hazeState = hazeState,
                        glowStrength = glowStrength,
                        accentColor = accentColor,
                        selectedSurface = selectedSurface,
                        drawOwnGlass = !isUnifiedGlass,
                    )
                    JellyFloatingBarPill(
                        items = listOf(detachedItem),
                        modifier = Modifier
                            .width(detachedWidth)
                            .height(trackHeight),
                        labelFraction = if (detachedItem.isSearch) 0f else labelFraction,
                        compactSize = compactSize,
                        iconSize = iconSize,
                        navCornerShape = RoundedCornerShape(50),
                        hazeState = hazeState,
                        glowStrength = glowStrength,
                        accentColor = accentColor,
                        selectedSurface = selectedSurface,
                        drawOwnGlass = !isUnifiedGlass,
                    )
                }
            }
        } else {
            JellyFloatingBarPill(
                items = items,
                modifier = Modifier
                    .widthIn(max = maxBarWidth)
                    .fillMaxWidth()
                    .height(trackHeight),
                labelFraction = labelFraction,
                compactSize = compactSize,
                iconSize = iconSize,
                navCornerShape = navCornerShape,
                hazeState = hazeState,
                glowStrength = glowStrength,
                accentColor = accentColor,
                selectedSurface = selectedSurface,
            )
        }
    }
}

@Composable
private fun JellyFloatingBarPill(
    items: List<FloatingNavigationItem>,
    modifier: Modifier,
    labelFraction: Float,
    compactSize: Boolean,
    iconSize: androidx.compose.ui.unit.Dp,
    navCornerShape: RoundedCornerShape,
    hazeState: HazeState?,
    glowStrength: Float,
    accentColor: androidx.compose.ui.graphics.Color,
    selectedSurface: androidx.compose.ui.graphics.Color,
    drawOwnGlass: Boolean = true,
) {
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val selectedIndex = items.indexOfFirst { it.selected }
    val visualSelectedIndex = visualNavIndex(selectedIndex, items.size, isRtl)
    val motion = remember(items.size, isRtl) { JellyMotion(visualSelectedIndex, items.size) }
    val currentItems by rememberUpdatedState(items)
    val currentIsRtl by rememberUpdatedState(isRtl)
    val density = LocalDensity.current
    val labelHeight = jellyTabLabelHeight(items, compactSize)

    LaunchedEffect(visualSelectedIndex, items.size) {
        motion.select(visualSelectedIndex)
    }
    LaunchedEffect(motion.running) {
        if (!motion.running) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (motion.running) {
            withFrameNanos { now ->
                motion.advance((now - previous) / 1_000_000_000.0)
                previous = now
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged {
                motion.resize(it.width / density.density, it.height / density.density, items.size)
            }
            .pointerInput(motion, density, items.size, isRtl) {
                detectJellyTabGestures(motion, density.density, { currentItems }, { currentIsRtl })
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    val frame = motion.frame
                    scaleX = frame.trackScale
                    scaleY = frame.trackScale
                },
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val frame = motion.frame
                        transformOrigin = TransformOrigin(
                            if (size.width > 0) frame.originX * density.density / size.width else 0.5f,
                            0.5f,
                        )
                        scaleX = frame.trackScaleX
                        translationY = frame.trackOffsetY * density.density
                    },
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { translationX = motion.frame.panelOffset * density.density },
                ) {
                    Box(
                        Modifier.matchParentSize()
                            .clip(navCornerShape)
                            .drawWithContent {
                                drawContent()
                                drawJellyGlow(motion.frame, accentColor.copy(alpha = accentColor.alpha * glowStrength))
                            },
                    ) {
                        if (drawOwnGlass) {
                            GlassBarSurface(hazeState, Modifier.matchParentSize(), glowStrength)
                        }
                    }
                    Box(
                        Modifier.matchParentSize().drawWithContent {
                            if (selectedIndex >= 0) {
                                clipPath(jellyPillPath(motion.frame, items.size), ClipOp.Difference) {
                                    this@drawWithContent.drawContent()
                                }
                            } else {
                                drawContent()
                            }
                        },
                    ) {
                        JellyTabRow(
                            items, labelHeight, labelFraction, motion, active = false,
                            iconSize = iconSize, compactSize = compactSize, modifier = Modifier.matchParentSize(),
                        )
                    }
                    if (selectedIndex >= 0) {
                        Box(
                            Modifier.matchParentSize()
                                .clearAndSetSemantics {}
                                .drawWithContent {
                                    drawJellyPill(
                                        motion.frame,
                                        items.size,
                                        selectedSurface,
                                        accentColor.copy(alpha = accentColor.alpha * glowStrength),
                                    ) { drawContent() }
                                },
                        ) {
                            JellyTabRow(
                                items, labelHeight, labelFraction, motion, active = true,
                                iconSize = iconSize, compactSize = compactSize, modifier = Modifier.matchParentSize(),
                            )
                        }
                    }
                    JellyTabTargets(items, labelHeight, labelFraction, motion, compactSize, Modifier.matchParentSize())
                }
            }
        }
    }
}

internal fun visualNavIndex(logicalIndex: Int, count: Int, isRtl: Boolean): Int =
    if (logicalIndex in 0 until count && isRtl) count - 1 - logicalIndex else logicalIndex

internal fun logicalNavIndex(visualIndex: Int, count: Int, isRtl: Boolean): Int =
    if (visualIndex in 0 until count && isRtl) count - 1 - visualIndex else visualIndex

internal suspend fun PointerInputScope.detectJellyTabGestures(
    motion: JellyMotion,
    density: Float,
    currentItems: () -> List<FloatingNavigationItem>,
    isRtl: () -> Boolean,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        motion.begin(down.position.x / density, down.position.y / density)
        var claimed = false
        var finished = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (!motion.dragging) {
                    finished = true
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (event.changes.count { it.pressed } > 1) break
                val delta = change.position - down.position
                if (max(abs(delta.x), abs(delta.y)) > viewConfiguration.touchSlop) claimed = true
                if (claimed) change.consume()
                awaitPointerEvent(PointerEventPass.Main)
                if (!motion.dragging) {
                    finished = true
                    break
                }
                if (change.isConsumed && !claimed) break
                motion.drag(delta.x / density, delta.y / density)
                if (!change.pressed) {
                    val visualIndex = motion.finish()
                    val items = currentItems()
                    val logicalIndex = logicalNavIndex(visualIndex, items.size, isRtl())
                    finished = true
                    items.getOrNull(logicalIndex)?.onClick?.invoke()
                    change.consume()
                    break
                }
            }
        } finally {
            if (!finished) {
                val items = currentItems()
                val selectedIndex = items.indexOfFirst { it.selected }
                motion.cancel(visualNavIndex(selectedIndex, items.size, isRtl()))
            }
        }
    }
}
