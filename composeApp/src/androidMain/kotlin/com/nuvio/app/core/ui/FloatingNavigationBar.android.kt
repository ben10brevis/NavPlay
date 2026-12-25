package com.nuvio.app.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.glass.GlassBarSurface
import com.nuvio.app.core.ui.glass.GlassMaterialMode
import com.nuvio.app.core.ui.glass.GlassMorphGeometry
import com.nuvio.app.core.ui.glass.activeLiquidLensEffect
import com.nuvio.app.core.ui.jelly.JellyMotion
import com.nuvio.app.core.ui.jelly.JellyTabRow
import com.nuvio.app.core.ui.jelly.JellyTabTargets
import com.nuvio.app.core.ui.jelly.drawJellyGlow
import com.nuvio.app.core.ui.jelly.drawJellyPill
import com.nuvio.app.core.ui.jelly.jellyLensVerticalOutsetDp
import com.nuvio.app.core.ui.jelly.jellyPillPath
import com.nuvio.app.core.ui.jelly.jellyTabLabelHeight
import dev.chrisbanes.haze.HazeState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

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
    val appearance = com.nuvio.app.core.ui.appearance.LocalAppearanceSettings.current
    val lg = appearance.liquidGlass
    val useGlass = appearance.glassEnabled && lg.enabled && !appearance.reduceTransparency
    val showGlow = useGlass && lg.activeLensGlow > 0.01f
    val glowStrength by animateFloatAsState(
        targetValue = if (showGlow) lg.activeLensGlow else 0f,
        animationSpec = tween(180, easing = NuvioTokens.Motion.standard),
        label = "nav_glow_strength",
    )
    val tokens = MaterialTheme.nuvio
    val accentColor = lg.resolvedNavbarAccentColor(com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue)
    val isLightSurface = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val selectedSurface = if (isLightSurface) {
        Color.Black.copy(alpha = 0.08f)
    } else {
        accentColor.copy(alpha = NuvioTokens.Opacity.selected)
    }

    val expandFractionState: State<Float> = animateFloatAsState(
        targetValue = scrollState?.labelVisibility ?: 1f,
        animationSpec = if (appearance.animationsEnabled) {
            spring(stiffness = 420f, dampingRatio = 0.95f)
        } else {
            tween(0)
        },
        label = "nav_expand_fraction",
    )
    val labelFractionProvider: () -> Float = remember(expandFractionState) {
        {
            val t = expandFractionState.value.coerceIn(0f, 1f)
            ((t - 0.16f) / 0.84f).coerceIn(0f, 1f)
        }
    }
    val iconSize = when {
        compactSize -> 22.dp
        items.size >= 5 -> 22.dp
        else -> 24.dp
    }
    val labelHeight = jellyTabLabelHeight(items, compactSize)
    val configuredBaseHeight = lg.navbarHeightDp.dp
    val expandedTrackHeight = maxOf(
        configuredBaseHeight,
        iconSize + labelHeight + 16.dp,
    )
    val collapsedTrackHeight = maxOf(
        configuredBaseHeight - 10.dp,
        iconSize + 18.dp,
        48.dp,
    )
    val navCornerRadiusDp = lg.resolvedNavbarCornerRadiusDp(expandedTrackHeight.value).dp
    val navCornerShape = RoundedCornerShape(navCornerRadiusDp)
    val widthFraction = appearance.navBarWidthFraction.coerceIn(0.72f, 1.0f)
    val maxBarWidth = (if (items.size >= 5) 460.dp else 420.dp) * widthFraction
    val expandedHorizontalPadding = (if (items.size >= 5) 12.dp else 16.dp) * widthFraction
    val collapseShrinkInset = 30.dp * widthFraction
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val collapsedHeightPx = with(density) { collapsedTrackHeight.toPx() }
    val collapseShrinkInsetPx = with(density) { collapseShrinkInset.toPx() }
    val maxSplitGapPx = with(density) { 10.dp.toPx() }
    val configuredCornerPx = with(density) { navCornerRadiusDp.toPx() }
    val capsuleTintAlpha = if (useGlass) {
        (0.08f + lg.navbarGlassOpacity * 0.78f).coerceIn(0.08f, 0.86f)
    } else {
        0.94f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .padding(horizontal = expandedHorizontalPadding)
            .graphicsLayer {
                val t = expandFractionState.value.coerceIn(0f, 1f)
                translationY = 4.dp.toPx() * (1f - t)
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (appearance.navBarDynamicIslandEnabled && !compactSize && items.size >= 2) {
            val detachedItem = items.firstOrNull { it.isSearch } ?: items.last()
            val mainItems = items.filterNot { it === detachedItem }
            val orderedItems = remember(mainItems, detachedItem) { mainItems + detachedItem }
            var searchOrbPressed by remember { mutableStateOf(false) }
            var searchOrbDragOffsetPx by remember { mutableStateOf(Offset.Zero) }
            val motionBoost = if (appearance.animationsEnabled) lg.animationIntensity.coerceIn(0f, 1f) else 0f
            val searchOrbScale by animateFloatAsState(
                targetValue = if (searchOrbPressed) 1f + 0.12f * motionBoost else 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f),
                label = "search_orb_scale",
            )
            val animatedSearchOrbDrag by animateOffsetAsState(
                targetValue = if (searchOrbPressed) searchOrbDragOffsetPx else Offset.Zero,
                animationSpec = spring(dampingRatio = 0.50f, stiffness = 420f),
                label = "search_orb_drag",
            )
            val searchOrbGlow by animateFloatAsState(
                targetValue = if (searchOrbPressed) 1f else if (detachedItem.selected) 0.52f else 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                label = "search_orb_glow",
            )

            val selectedAllIndex = orderedItems.indexOfFirst { it.selected }
            val visualAllSelected = visualNavIndex(selectedAllIndex, orderedItems.size, isRtl)
            val unifiedMotion = remember(orderedItems.size, isRtl) { JellyMotion(visualAllSelected, orderedItems.size) }
            val currentAllItems by rememberUpdatedState(orderedItems)
            val currentAllIsRtl by rememberUpdatedState(isRtl)
            val isLightModeOuter = MaterialTheme.colorScheme.background.luminance() > 0.5f

            unifiedMotion.configureMotion(
                lensAnimationSpeed = lg.lensAnimationSpeed,
                lensMovementSmoothness = lg.lensMovementSmoothness,
                animationIntensity = if (appearance.animationsEnabled) lg.animationIntensity else 0f,
            )
            LaunchedEffect(visualAllSelected, orderedItems.size) {
                unifiedMotion.select(visualAllSelected)
            }
            LaunchedEffect(unifiedMotion.running) {
                if (!unifiedMotion.running) return@LaunchedEffect
                var previous = withFrameNanos { it }
                while (unifiedMotion.running) {
                    withFrameNanos { now ->
                        unifiedMotion.advance((now - previous) / 1_000_000_000.0)
                        previous = now
                    }
                }
            }

            var outerBoxSizePx by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
            LaunchedEffect(outerBoxSizePx, expandFractionState.value, isRtl, orderedItems.size) {
                if (outerBoxSizePx.width > 0 && outerBoxSizePx.height > 0) {
                    val wDp = outerBoxSizePx.width / density.density
                    val hDp = outerBoxSizePx.height / density.density
                    val t = expandFractionState.value.coerceIn(0f, 1f)
                    val sideInsetDp = (collapseShrinkInsetPx / density.density) * (1f - t)
                    val topInsetDp = (hDp - collapsedTrackHeight.value).coerceAtLeast(0f) * (1f - t)
                    val currentHDp = (hDp - topInsetDp).coerceAtLeast(1f)
                    val innerWDp = (wDp - 2f * sideInsetDp).coerceAtLeast(currentHDp)
                    val mergedSlotWDp = innerWDp / orderedItems.size
                    val detachedWDp = currentHDp * t + mergedSlotWDp * (1f - t)
                    unifiedMotion.configureSplit(10f * t, detachedWDp, isRtl)
                }
            }

            Box(
                modifier = Modifier
                    .widthIn(max = maxBarWidth)
                    .fillMaxWidth()
                    .height(expandedTrackHeight)
                    .onSizeChanged {
                        outerBoxSizePx = it
                        unifiedMotion.resize(it.width / density.density, it.height / density.density, orderedItems.size)
                    }
                    .pointerInput(unifiedMotion, density, orderedItems.size, isRtl) {
                        detectJellyTabGestures(unifiedMotion, density.density, { currentAllItems }, { currentAllIsRtl })
                    }
                    .drawBehind {
                        val t = expandFractionState.value.coerceIn(0f, 1f)
                        val orbGlowStrength = searchOrbGlow * t
                        if (useGlass && orbGlowStrength > 0.01f) {
                            val totalW = size.width
                            val totalH = size.height
                            val sideInset = collapseShrinkInsetPx * (1f - t)
                            val topInset = (totalH - collapsedHeightPx).coerceAtLeast(0f) * (1f - t)
                            val currentH = (totalH - topInset).coerceAtLeast(1f)
                            val leftEdge = sideInset
                            val rightEdge = (totalW - sideInset).coerceAtLeast(leftEdge + currentH)
                            val orbCenterX = (if (!isRtl) rightEdge - currentH * 0.5f else leftEdge + currentH * 0.5f) + animatedSearchOrbDrag.x
                            val orbCenterY = topInset + currentH * 0.5f + animatedSearchOrbDrag.y
                            val bloomRadius = currentH * (1.05f + 0.35f * (searchOrbScale - 1f) / 0.22f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = (0.34f * orbGlowStrength).coerceIn(0f, 0.42f)),
                                        accentColor.copy(alpha = (0.28f * orbGlowStrength).coerceIn(0f, 0.38f)),
                                        Color.Transparent,
                                    ),
                                    center = Offset(orbCenterX, orbCenterY),
                                    radius = bloomRadius.coerceAtLeast(1f),
                                ),
                                center = Offset(orbCenterX, orbCenterY),
                                radius = bloomRadius.coerceAtLeast(1f),
                            )
                        }
                    },
            ) {
                GlassBarSurface(
                    hazeState = hazeState,
                    modifier = Modifier.matchParentSize(),
                    glowStrength = if (useGlass) 1f else 0f,
                    cornerRadiusDp = navCornerRadiusDp,
                    material = GlassMaterialMode.CLEAR,
                    tintAlpha = capsuleTintAlpha,
                    morphGeometry = { totalW, totalH, dens ->
                        val t = expandFractionState.value.coerceIn(0f, 1f)
                        val sideInset = collapseShrinkInsetPx * (1f - t)
                        val topInset = (totalH - collapsedHeightPx).coerceAtLeast(0f) * (1f - t)
                        val currentH = (totalH - topInset).coerceAtLeast(1f)
                        val radius = configuredCornerPx.coerceAtMost(currentH * 0.5f)
                        val leftEdge = sideInset
                        val rightEdge = (totalW - sideInset).coerceAtLeast(leftEdge + currentH)
                        val innerW = (rightEdge - leftEdge).coerceAtLeast(currentH)
                        val mergedSlotW = innerW / items.size
                        val detachedW = currentH * t + mergedSlotW * (1f - t)
                        val gapPx = maxSplitGapPx * t
                        val overlapT = ((0.35f - t) / 0.35f).coerceIn(0f, 1f)
                        val overlapSmooth = overlapT * overlapT * (3f - 2f * overlapT)
                        val wave = sin(t * PI).toFloat()
                        val blendK = if (t <= 0.002f || t >= 0.998f) 0f else wave * wave * 16f * dens
                        val orbBoostPx = (detachedW * (searchOrbScale - 1f) * 0.5f) * t
                        val orbDragX = animatedSearchOrbDrag.x * t
                        val orbDragY = animatedSearchOrbDrag.y * t

                        if (!isRtl) {
                            val detachedLeft = rightEdge - detachedW
                            val mainRightBase = (detachedLeft - gapPx).coerceAtLeast(leftEdge + currentH)
                            val mainRight = mainRightBase + (rightEdge - mainRightBase) * overlapSmooth
                            val orbRect = Rect(
                                left = detachedLeft - orbBoostPx + orbDragX,
                                top = topInset - orbBoostPx + orbDragY,
                                right = rightEdge + orbBoostPx + orbDragX,
                                bottom = totalH + orbBoostPx + orbDragY,
                            )
                            GlassMorphGeometry(
                                cornerRadiusPx = radius,
                                shape1 = Rect(leftEdge, topInset, mainRight, totalH),
                                shape2 = orbRect,
                                radius2Px = (radius + orbBoostPx).coerceAtMost(orbRect.height * 0.5f),
                                blendKPx = blendK,
                            )
                        } else {
                            val detachedRight = leftEdge + detachedW
                            val mainLeftBase = (detachedRight + gapPx).coerceAtMost(rightEdge - currentH)
                            val mainLeft = mainLeftBase - (mainLeftBase - leftEdge) * overlapSmooth
                            val orbRect = Rect(
                                left = leftEdge - orbBoostPx + orbDragX,
                                top = topInset - orbBoostPx + orbDragY,
                                right = detachedRight + orbBoostPx + orbDragX,
                                bottom = totalH + orbBoostPx + orbDragY,
                            )
                            GlassMorphGeometry(
                                cornerRadiusPx = radius,
                                shape1 = Rect(mainLeft, topInset, rightEdge, totalH),
                                shape2 = orbRect,
                                radius2Px = (radius + orbBoostPx).coerceAtMost(orbRect.height * 0.5f),
                                blendKPx = blendK,
                            )
                        }
                    },
                )

                Layout(
                    modifier = Modifier
                        .matchParentSize()
                        .activeLiquidLensEffect(
                            enabled = useGlass && selectedAllIndex >= 0 && orderedItems.size > 1,
                            lensRectProvider = { widthPx, heightPx, d ->
                                val t = expandFractionState.value.coerceIn(0f, 1f)
                                val topInset = (heightPx - collapsedHeightPx).coerceAtLeast(0f) * (1f - t)
                                val sideInset = collapseShrinkInsetPx * (1f - t)
                                val availHeight = (heightPx - topInset).coerceAtLeast(1f)
                                val availWidth = (widthPx - sideInset * 2f).coerceAtLeast(1f)
                                val mergedSlotW = availWidth / orderedItems.size
                                val detachedW = availHeight * t + mergedSlotW * (1f - t)
                                val detachedGap = maxSplitGapPx * t
                                val inset = 4f * d
                                val itemH = (availHeight - 2f * inset).coerceAtLeast(1f)
                                val verticalOutset = jellyLensVerticalOutsetDp(unifiedMotion.frame, useGlass, lg.activeLensIntensity)
                                val f = unifiedMotion.frame
                                val halfH = (itemH * f.pillScaleY * 0.5f + verticalOutset * d).coerceAtLeast(1f)
                                val cy = topInset + availHeight * 0.5f
                                val mainCount = orderedItems.size - 1
                                val mainW = (availWidth - detachedW - detachedGap).coerceAtLeast(1f)
                                val mainTabW = ((mainW - 2f * inset) / mainCount).coerceAtLeast(1f)
                                fun slotCenter(slot: Int): Float = if (!isRtl) {
                                    if (slot < mainCount) sideInset + inset + (slot + 0.5f) * mainTabW
                                    else (widthPx - sideInset) - detachedW * 0.5f
                                } else {
                                    if (slot == 0) sideInset + detachedW * 0.5f
                                    else sideInset + detachedW + detachedGap + inset + ((slot - 1) + 0.5f) * mainTabW
                                }
                                fun slotHalfWidth(slot: Int): Float = if (!isRtl) {
                                    if (slot < mainCount) mainTabW * 0.5f + 2f * d
                                    else detachedW * 0.5f - 2f * d
                                } else {
                                    if (slot == 0) detachedW * 0.5f - 2f * d
                                    else mainTabW * 0.5f + 2f * d
                                }
                                val pos = f.position.coerceIn(0f, (orderedItems.size - 1).toFloat())
                                val idx0 = pos.toInt().coerceIn(0, orderedItems.size - 1)
                                val idx1 = (idx0 + 1).coerceIn(0, orderedItems.size - 1)
                                val frac = (pos - idx0).coerceIn(0f, 1f)
                                val cx = slotCenter(idx0) + (slotCenter(idx1) - slotCenter(idx0)) * frac
                                val baseHalfW = slotHalfWidth(idx0) + (slotHalfWidth(idx1) - slotHalfWidth(idx0)) * frac
                                val hw = (baseHalfW * f.pillScaleX).coerceAtLeast(1f)
                                Rect(cx - hw, cy - halfH, cx + hw, cy + halfH)
                            },
                            cornerRadiusPxProvider = { rect, d ->
                                val maxR = kotlin.math.min(rect.width, rect.height) * 0.5f
                                val minR = kotlin.math.min(10f * d, maxR)
                                minR + (maxR - minR) * lg.navbarCornerRadius.coerceIn(0f, 1f)
                            },
                            liftAmountProvider = { unifiedMotion.frame.lensLift },
                            travelSpeedProvider = { unifiedMotion.frame.travelSpeed },
                            refractionStrength = lg.refraction,
                            specStrength = lg.edgeGlow,
                            glowColor = accentColor.copy(alpha = accentColor.alpha * glowStrength),
                            isLightMode = isLightModeOuter,
                        )
                        .drawBehind {
                            if (selectedAllIndex >= 0) {
                                val t = expandFractionState.value.coerceIn(0f, 1f)
                                val topInset = (size.height - collapsedHeightPx).coerceAtLeast(0f) * (1f - t)
                                val currentH = (size.height - topInset).coerceAtLeast(1f)
                                val sideInset = collapseShrinkInsetPx * (1f - t)
                                val innerW = ((size.width - 2f * sideInset)).coerceAtLeast(currentH)
                                val mergedSlotW = innerW / items.size
                                val detachedW = currentH * t + mergedSlotW * (1f - t)
                                drawJellyPill(
                                    frame = unifiedMotion.frame,
                                    count = items.size,
                                    surfaceColor = selectedSurface,
                                    glowColor = accentColor.copy(alpha = accentColor.alpha * glowStrength),
                                    glassEnabled = useGlass,
                                    isLightMode = isLightModeOuter,
                                    lensIntensity = lg.activeLensIntensity,
                                    lensGlow = lg.activeLensGlow,
                                    edgeGlow = lg.edgeGlow,
                                    refraction = lg.refraction,
                                    glassStrength = lg.glassStrength,
                                    cornerRatio = lg.navbarCornerRadius,
                                    detachedGapPx = maxSplitGapPx * t,
                                    detachedWidthPx = detachedW,
                                    isRtl = isRtl,
                                    topInsetPx = topInset,
                                    sideInsetPx = sideInset,
                                ) {}
                            }
                        },
                    content = {
                        JellyFloatingBarPill(
                            items = mainItems,
                            modifier = Modifier,
                            labelFractionProvider = labelFractionProvider,
                            compactSize = compactSize,
                            iconSize = iconSize,
                            navCornerShape = navCornerShape,
                            hazeState = hazeState,
                            glowStrength = glowStrength,
                            accentColor = accentColor,
                            selectedSurface = selectedSurface,
                            drawOwnGlass = false,
                            suppressActivePill = true,
                            suppressLiquidLens = true,
                            gesturesEnabled = false,
                            externalMotion = unifiedMotion,
                            totalCount = orderedItems.size,
                            slotOffset = 0,
                        )
                        JellyFloatingBarPill(
                            items = listOf(detachedItem),
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = searchOrbScale
                                    scaleY = searchOrbScale
                                    translationX = animatedSearchOrbDrag.x
                                    translationY = animatedSearchOrbDrag.y
                                }
                                .pointerInput(motionBoost, density) {
                                    val maxDragPx = 14.dp.toPx()
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                                        searchOrbPressed = true
                                        searchOrbDragOffsetPx = Offset.Zero
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Main)
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed || event.changes.count { it.pressed } > 1) break
                                                val raw = (change.position - down.position) * 0.36f
                                                searchOrbDragOffsetPx = Offset(
                                                    x = raw.x.coerceIn(-maxDragPx, maxDragPx),
                                                    y = raw.y.coerceIn(-maxDragPx, maxDragPx),
                                                )
                                            }
                                        } finally {
                                            searchOrbPressed = false
                                            searchOrbDragOffsetPx = Offset.Zero
                                        }
                                    }
                                },
                            labelFractionProvider = { 0f },
                            compactSize = compactSize,
                            iconSize = iconSize,
                            navCornerShape = navCornerShape,
                            hazeState = hazeState,
                            glowStrength = glowStrength,
                            accentColor = accentColor,
                            selectedSurface = selectedSurface,
                            drawOwnGlass = false,
                            suppressActivePill = true,
                            suppressLiquidLens = true,
                            gesturesEnabled = false,
                            externalMotion = unifiedMotion,
                            totalCount = orderedItems.size,
                            slotOffset = mainItems.size,
                        )
                    },
                ) { measurables, constraints ->
                    val totalW = constraints.maxWidth.toFloat()
                    val totalH = constraints.maxHeight.toFloat()
                    val t = expandFractionState.value.coerceIn(0f, 1f)
                    val sideInset = collapseShrinkInsetPx * (1f - t)
                    val topInset = (totalH - collapsedHeightPx).coerceAtLeast(0f) * (1f - t)
                    val currentH = (totalH - topInset).roundToInt().coerceAtLeast(1)
                    val leftEdge = sideInset
                    val rightEdge = (totalW - sideInset).coerceAtLeast(leftEdge + currentH)
                    val innerW = (rightEdge - leftEdge).coerceAtLeast(currentH.toFloat())
                    val mergedSlotW = innerW / items.size
                    val detachedW = (currentH * t + mergedSlotW * (1f - t)).roundToInt().coerceAtLeast(1)
                    val gapPx = maxSplitGapPx * t
                    val mainW = (innerW - detachedW - gapPx).roundToInt().coerceAtLeast(1)

                    val mainPlaceable = measurables[0].measure(Constraints.fixed(mainW, currentH))
                    val detachedPlaceable = measurables[1].measure(Constraints.fixed(detachedW, currentH))
                    val topY = topInset.roundToInt()

                    layout(constraints.maxWidth, constraints.maxHeight) {
                        if (!isRtl) {
                            mainPlaceable.place(leftEdge.roundToInt(), topY)
                            detachedPlaceable.place((rightEdge - detachedW).roundToInt(), topY)
                        } else {
                            detachedPlaceable.place(leftEdge.roundToInt(), topY)
                            mainPlaceable.place((rightEdge - mainW).roundToInt(), topY)
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .widthIn(max = maxBarWidth)
                    .fillMaxWidth()
                    .height(expandedTrackHeight),
            ) {
                GlassBarSurface(
                    hazeState = hazeState,
                    modifier = Modifier.matchParentSize(),
                    glowStrength = if (useGlass) 1f else 0f,
                    cornerRadiusDp = navCornerRadiusDp,
                    material = GlassMaterialMode.CLEAR,
                    tintAlpha = capsuleTintAlpha,
                    morphGeometry = { totalW, totalH, _ ->
                        val t = expandFractionState.value.coerceIn(0f, 1f)
                        val sideInset = collapseShrinkInsetPx * (1f - t)
                        val topInset = (totalH - collapsedHeightPx).coerceAtLeast(0f) * (1f - t)
                        val currentH = (totalH - topInset).coerceAtLeast(1f)
                        val leftEdge = sideInset
                        val rightEdge = (totalW - sideInset).coerceAtLeast(leftEdge + currentH)
                        val radius = configuredCornerPx.coerceAtMost(currentH * 0.5f)
                        GlassMorphGeometry(
                            cornerRadiusPx = radius,
                            shape1 = Rect(leftEdge, topInset, rightEdge, totalH),
                        )
                    },
                )

                Layout(
                    modifier = Modifier.matchParentSize(),
                    content = {
                        JellyFloatingBarPill(
                            items = items,
                            modifier = Modifier,
                            labelFractionProvider = labelFractionProvider,
                            compactSize = compactSize,
                            iconSize = iconSize,
                            navCornerShape = navCornerShape,
                            hazeState = hazeState,
                            glowStrength = glowStrength,
                            accentColor = accentColor,
                            selectedSurface = selectedSurface,
                            drawOwnGlass = false,
                            suppressActivePill = false,
                            suppressLiquidLens = false,
                        )
                    },
                ) { measurables, constraints ->
                    val totalW = constraints.maxWidth.toFloat()
                    val totalH = constraints.maxHeight.toFloat()
                    val t = expandFractionState.value.coerceIn(0f, 1f)
                    val sideInset = collapseShrinkInsetPx * (1f - t)
                    val topInset = (totalH - collapsedHeightPx).coerceAtLeast(0f) * (1f - t)
                    val currentH = (totalH - topInset).roundToInt().coerceAtLeast(1)
                    val leftEdge = sideInset
                    val rightEdge = (totalW - sideInset).coerceAtLeast(leftEdge + currentH)
                    val innerW = (rightEdge - leftEdge).roundToInt().coerceAtLeast(1)
                    val pillPlaceable = measurables[0].measure(Constraints.fixed(innerW, currentH))
                    val topY = topInset.roundToInt()

                    layout(constraints.maxWidth, constraints.maxHeight) {
                        pillPlaceable.place(leftEdge.roundToInt(), topY)
                    }
                }
            }
        }
    }
}

@Composable
private fun JellyFloatingBarPill(
    items: List<FloatingNavigationItem>,
    modifier: Modifier,
    labelFractionProvider: () -> Float,
    compactSize: Boolean,
    iconSize: androidx.compose.ui.unit.Dp,
    navCornerShape: RoundedCornerShape,
    hazeState: HazeState?,
    glowStrength: Float,
    accentColor: Color,
    selectedSurface: Color,
    drawOwnGlass: Boolean = true,
    suppressActivePill: Boolean = false,
    suppressLiquidLens: Boolean = false,
    gesturesEnabled: Boolean = true,
    externalMotion: JellyMotion? = null,
    totalCount: Int = items.size,
    slotOffset: Int = 0,
) {
    val appearance = com.nuvio.app.core.ui.appearance.LocalAppearanceSettings.current
    val lg = appearance.liquidGlass
    val useGlass = appearance.glassEnabled && lg.enabled && !appearance.reduceTransparency
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val selectedIndex = items.indexOfFirst { it.selected }
    val visualSelectedIndex = visualNavIndex(selectedIndex, items.size, isRtl)
    val motion = externalMotion ?: remember(items.size, isRtl) { JellyMotion(visualSelectedIndex, items.size) }
    val currentItems by rememberUpdatedState(items)
    val currentIsRtl by rememberUpdatedState(isRtl)
    val density = LocalDensity.current
    val labelHeight = jellyTabLabelHeight(items, compactSize)

    val needsOwnMotion = !(suppressActivePill && suppressLiquidLens && !gesturesEnabled) && items.size > 1
    if (needsOwnMotion) {
        motion.configureMotion(
            lensAnimationSpeed = lg.lensAnimationSpeed,
            lensMovementSmoothness = lg.lensMovementSmoothness,
            animationIntensity = if (appearance.animationsEnabled) lg.animationIntensity else 0f,
        )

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
    }

    Box(
        modifier = modifier
            .then(
                if (needsOwnMotion) {
                    Modifier.onSizeChanged {
                        motion.resize(it.width / density.density, it.height / density.density, items.size)
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (gesturesEnabled && items.size > 1) {
                    Modifier.pointerInput(motion, density, items.size, isRtl) {
                        detectJellyTabGestures(motion, density.density, { currentItems }, { currentIsRtl })
                    }
                } else {
                    Modifier
                },
            ),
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
                                if (useGlass && glowStrength > 0.01f) {
                                    drawJellyGlow(motion.frame, accentColor.copy(alpha = accentColor.alpha * glowStrength))
                                }
                            },
                    ) {
                        if (drawOwnGlass) {
                            GlassBarSurface(hazeState, Modifier.matchParentSize(), glowStrength)
                        }
                    }
                    val verticalOutsetProvider: () -> Float = {
                        jellyLensVerticalOutsetDp(motion.frame, useGlass, lg.activeLensIntensity)
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .activeLiquidLensEffect(
                                enabled = !suppressLiquidLens && useGlass && selectedIndex >= 0 && items.size > 1,
                                lensRectProvider = { widthPx, heightPx, d ->
                                    val count = items.size.coerceAtLeast(1)
                                    val inset = 4f * d
                                    val tabW = ((widthPx - 2f * inset) / count).coerceAtLeast(1f)
                                    val itemH = (heightPx - 2f * inset).coerceAtLeast(1f)
                                    val f = motion.frame
                                    val cx = inset + (f.position + 0.5f) * tabW
                                    val hw = (tabW * f.pillScaleX * 0.5f + 2f * d).coerceAtLeast(1f)
                                    val hh = (itemH * f.pillScaleY * 0.5f + verticalOutsetProvider() * d).coerceAtLeast(1f)
                                    val cy = heightPx * 0.5f
                                    Rect(cx - hw, cy - hh, cx + hw, cy + hh)
                                },
                                cornerRadiusPxProvider = { rect, d ->
                                    val maxR = kotlin.math.min(rect.width, rect.height) * 0.5f
                                    val minR = kotlin.math.min(10f * d, maxR)
                                    minR + (maxR - minR) * lg.navbarCornerRadius.coerceIn(0f, 1f)
                                },
                                liftAmountProvider = { motion.frame.lensLift },
                                travelSpeedProvider = { motion.frame.travelSpeed },
                                refractionStrength = lg.refraction,
                                specStrength = lg.edgeGlow,
                                glowColor = accentColor.copy(alpha = accentColor.alpha * glowStrength),
                                isLightMode = isLightMode,
                            ),
                    ) {
                        Box(
                            Modifier.matchParentSize().drawWithContent {
                                if (selectedIndex >= 0 && !suppressActivePill) {
                                    clipPath(
                                        jellyPillPath(
                                            frame = motion.frame,
                                            count = items.size,
                                            cornerRatio = lg.navbarCornerRadius,
                                            verticalOutsetDp = verticalOutsetProvider(),
                                        ),
                                        ClipOp.Difference,
                                    ) {
                                        this@drawWithContent.drawContent()
                                    }
                                } else {
                                    drawContent()
                                }
                            },
                        ) {
                            JellyTabRow(
                                items = items,
                                labelHeight = labelHeight,
                                labelFraction = 1f,
                                motion = motion,
                                active = false,
                                iconSize = iconSize,
                                compactSize = compactSize,
                                modifier = Modifier.matchParentSize(),
                                labelFractionProvider = labelFractionProvider,
                                activeAccentColor = accentColor,
                            )
                        }
                        if (selectedIndex >= 0 && !suppressActivePill) {
                            Box(
                                Modifier.matchParentSize()
                                    .clearAndSetSemantics {}
                                    .drawWithContent {
                                        drawJellyPill(
                                            frame = motion.frame,
                                            count = items.size,
                                            surfaceColor = selectedSurface,
                                            glowColor = accentColor.copy(alpha = accentColor.alpha * glowStrength),
                                            glassEnabled = useGlass,
                                            isLightMode = isLightMode,
                                            lensIntensity = lg.activeLensIntensity,
                                            lensGlow = lg.activeLensGlow,
                                            edgeGlow = lg.edgeGlow,
                                            refraction = lg.refraction,
                                            glassStrength = lg.glassStrength,
                                            cornerRatio = lg.navbarCornerRadius,
                                        ) { drawContent() }
                                    },
                            ) {
                                JellyTabRow(
                                    items = items,
                                    labelHeight = labelHeight,
                                    labelFraction = 1f,
                                    motion = motion,
                                    active = true,
                                    iconSize = iconSize,
                                    compactSize = compactSize,
                                    modifier = Modifier.matchParentSize(),
                                    labelFractionProvider = labelFractionProvider,
                                    activeAccentColor = accentColor,
                                )
                            }
                        }
                    }
                    JellyTabTargets(
                        items = items,
                        labelHeight = labelHeight,
                        labelFraction = 1f,
                        motion = motion,
                        compactSize = compactSize,
                        modifier = Modifier.matchParentSize(),
                        labelFractionProvider = labelFractionProvider,
                        totalCount = totalCount,
                        slotOffset = slotOffset,
                    )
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
