package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Immutable tab descriptor for [LiquidLensNavigationBar].
 */
data class LiquidNavTab(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/**
 * Exact iOS 27 Liquid Glass Navigation Bar matching `ios27 ui.mp4` and `Main.dc.html`.
 *
 * - Floating dark glass pill (`266dp x 68dp`, fill `rgba(38,38,42,0.66)`, 24dp Haze blur,
 *   thin bright rim, soft shadow) with 4 tabs (`64dp x 52dp`, `5dp` inner horizontal padding).
 * - Separate round `68dp` glass Search button (`10dp` gap) that swells to `1.12x` on press.
 * - Resting active tab sits in darker inset capsule (`rgba(0,0,0,0.50)`) with `#2F9BFF`.
 * - On touch/drag: bar scales to `1.05`, clear glass lens (`84dp x 84dp`) appears,
 *   stretches across old+new tab (`76dp` tall), settles with spring (`0.55`, `300f`),
 *   magnifies icons & labels `1.3x`, and renders chromatic rim (blue left, pink right,
 *   mint bottom, white highlight top).
 */
@Composable
fun LiquidLensNavigationBar(
    tabs: List<LiquidNavTab>,
    searchIcon: ImageVector,
    searchContentDescription: String,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    searchSelected: Boolean = false,
) {
    if (tabs.isEmpty()) return

    val appearance = LocalAppearanceSettings.current
    val animationsEnabled = appearance.animationsEnabled
    val hapticsEnabled = appearance.hapticFeedbackEnabled
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val selectedIndex = tabs.indexOfFirst { it.selected }.coerceAtLeast(0)
    var activeTab by remember(selectedIndex) { mutableIntStateOf(selectedIndex) }
    var isLensActive by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var isSearchPressed by remember { mutableStateOf(false) }

    val tabCount = tabs.size
    val tabWidthDp = LiquidTokens.Navbar.TabWidth
    val innerPadDp = LiquidTokens.Navbar.InnerHorizontalPadding
    val pillHeightDp = LiquidTokens.Navbar.PillHeight
    val pillWidthDp = innerPadDp * 2 + tabWidthDp * tabCount
    val lensRestDp = LiquidTokens.Navbar.LensRestSize
    val lensStretchHDp = LiquidTokens.Navbar.LensStretchHeight

    var targetLensLeftDp by remember { mutableStateOf(tabWidthDp * selectedIndex - innerPadDp) }
    var targetLensWidthDp by remember { mutableStateOf(lensRestDp) }
    var targetLensHeightDp by remember { mutableStateOf(lensRestDp) }

    val lensSpec = if (animationsEnabled) LiquidTokens.Motion.lensSpring() else tween(0)
    val lensDpSpec = if (animationsEnabled) {
        androidx.compose.animation.core.spring<Dp>(dampingRatio = 0.55f, stiffness = 300f)
    } else {
        tween(0)
    }

    // Keep lens aligned if external selection changes while resting
    LaunchedEffect(selectedIndex) {
        if (!isDragging) {
            activeTab = selectedIndex
            targetLensLeftDp = tabWidthDp * selectedIndex - innerPadDp
            targetLensWidthDp = lensRestDp
            targetLensHeightDp = lensRestDp
        }
    }

    fun pickTab(index: Int, invokeCallback: Boolean = true) {
        val clamped = index.coerceIn(0, tabCount - 1)
        val old = activeTab
        if (clamped == old) return
        activeTab = clamped
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        val a = tabWidthDp * min(old, clamped) - innerPadDp
        val b = tabWidthDp * max(old, clamped) - innerPadDp + lensRestDp
        targetLensLeftDp = a
        targetLensWidthDp = b - a
        targetLensHeightDp = lensStretchHDp
        isLensActive = true

        scope.launch {
            delay(LiquidTokens.Navbar.StretchSettleDelayMs)
            targetLensLeftDp = tabWidthDp * clamped - innerPadDp
            targetLensWidthDp = lensRestDp
            targetLensHeightDp = lensRestDp
        }
        if (invokeCallback) {
            tabs[clamped].onClick()
        }
    }

    val barScale by animateFloatAsState(
        targetValue = if (isLensActive && animationsEnabled) LiquidTokens.Navbar.BarPressScale else 1f,
        animationSpec = lensSpec,
        label = "liquidNavBarScale",
    )
    val lensAlpha by animateFloatAsState(
        targetValue = if (isLensActive) 1f else 0f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 200 else 0),
        label = "liquidNavLensAlpha",
    )
    val capsuleAlpha by animateFloatAsState(
        targetValue = if (isLensActive) 0f else 1f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 220 else 0),
        label = "liquidNavCapsuleAlpha",
    )
    val lensScale by animateFloatAsState(
        targetValue = if (isLensActive) 1f else 0.85f,
        animationSpec = lensSpec,
        label = "liquidNavLensScale",
    )
    val animLensLeft by animateDpAsState(targetLensLeftDp, lensDpSpec, label = "lensLeft")
    val animLensWidth by animateDpAsState(targetLensWidthDp, lensDpSpec, label = "lensWidth")
    val animLensHeight by animateDpAsState(targetLensHeightDp, lensDpSpec, label = "lensHeight")
    val animCapsuleLeft by animateDpAsState(
        targetValue = innerPadDp + tabWidthDp * activeTab,
        animationSpec = lensDpSpec,
        label = "capsuleLeft",
    )
    val searchScale by animateFloatAsState(
        targetValue = if (isSearchPressed && animationsEnabled) LiquidTokens.Navbar.SearchPressScale else 1f,
        animationSpec = lensSpec,
        label = "searchOrbScale",
    )

    val pillShape = RoundedCornerShape(LiquidTokens.Radii.NavPill)
    val blurEnabled = hazeState != null && appearance.glassEnabled && !appearance.reduceTransparency
    val blurRadius = (appearance.liquidGlass.backgroundBlur * 24f).dp.coerceIn(0.dp, LiquidTokens.Navbar.BlurRadius)

    val pillBlurModifier = if (blurEnabled && blurRadius > 0.dp) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = LiquidTokens.Colors.NavPillFill,
                tints = listOf(HazeTint(LiquidTokens.Colors.NavPillFill.copy(alpha = 0.55f))),
                blurRadius = blurRadius,
            ),
        )
    } else {
        Modifier
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LiquidTokens.Navbar.SearchGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ---------------------------------------------------------------------
        // Main Floating Glass Pill (266dp x 68dp for 4 tabs)
        // ---------------------------------------------------------------------
        Box(
            modifier = Modifier
                .width(pillWidthDp)
                .height(pillHeightDp)
                .graphicsLayer {
                    scaleX = barScale
                    scaleY = barScale
                    clip = false
                }
                .pointerInput(tabCount, density) {
                    val pillW = with(density) { pillWidthDp.toPx() }
                    val padPx = with(density) { innerPadDp.toPx() }
                    val tabW = with(density) { tabWidthDp.toPx() }
                    fun indexAt(xPx: Float): Int {
                        val normX = (xPx / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * pillW
                        return ((normX - padPx) / tabW).toInt().coerceIn(0, tabCount - 1)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isDragging = true
                        isLensActive = true
                        pickTab(indexAt(down.position.x))
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                pickTab(indexAt(change.position.x))
                            }
                        } finally {
                            isDragging = false
                            scope.launch {
                                delay(LiquidTokens.Navbar.LensHideDelayMs)
                                if (!isDragging) isLensActive = false
                            }
                        }
                    }
                },
        ) {
            // Glass pill backdrop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(elevation = 16.dp, shape = pillShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                    .clip(pillShape)
                    .then(pillBlurModifier)
                    .background(LiquidTokens.Colors.NavPillFill)
                    .border(width = 1.dp, color = LiquidTokens.Colors.DarkGlassRim, shape = pillShape)
                    .drawWithContent {
                        drawContent()
                        // Top inner highlight (inset 0 1px 0 rgba(255,255,255,0.35))
                        drawLine(
                            color = LiquidTokens.Colors.DarkGlassInnerHighlight,
                            start = Offset(size.height * 0.45f, 1f),
                            end = Offset(size.width - size.height * 0.45f, 1f),
                            strokeWidth = 1.5f,
                        )
                    },
            )

            // Resting dark inset active capsule
            Box(
                modifier = Modifier
                    .offset(x = animCapsuleLeft, y = LiquidTokens.Navbar.TabTopOffset)
                    .width(tabWidthDp)
                    .height(LiquidTokens.Navbar.TabHeight)
                    .graphicsLayer { alpha = capsuleAlpha }
                    .clip(RoundedCornerShape(LiquidTokens.Radii.NavActiveCapsule))
                    .background(LiquidTokens.Colors.NavActiveCapsuleFill)
                    .border(
                        width = 1.dp,
                        color = LiquidTokens.Colors.NavActiveCapsuleBorder,
                        shape = RoundedCornerShape(LiquidTokens.Radii.NavActiveCapsule),
                    ),
            )

            // Base tab row
            TabRowContent(
                tabs = tabs,
                activeIndex = activeTab,
                tabWidth = tabWidthDp,
                innerPadding = innerPadDp,
                interactive = true,
            )

            // Floating Chromatic Magnifying Glass Lens (84dp x 84dp, taller than bar)
            if (lensAlpha > 0.01f) {
                val lensTopDp = (pillHeightDp - animLensHeight) / 2
                val lensShape = RoundedCornerShape(animLensHeight / 2)
                Box(
                    modifier = Modifier
                        .offset(x = animLensLeft, y = lensTopDp)
                        .width(animLensWidth)
                        .height(animLensHeight)
                        .graphicsLayer {
                            alpha = lensAlpha
                            scaleX = lensScale
                            scaleY = lensScale
                        }
                        .shadow(elevation = 14.dp, shape = lensShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(lensShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.26f),
                                    Color.White.copy(alpha = 0.08f),
                                    Color.White.copy(alpha = 0.14f),
                                ),
                            ),
                        )
                        .drawWithContent {
                            drawContent()
                            val r = size.height * 0.5f
                            // Top gloss dome
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(LiquidTokens.Colors.LensTopGloss, Color.Transparent),
                                    center = Offset(size.width * 0.5f, -size.height * 0.1f),
                                    radius = size.width * 0.65f,
                                ),
                            )
                            // Chromatic inner rim (blue left, pink right, mint bottom, white top)
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        LiquidTokens.Colors.LensRimBlueLeft,
                                        Color.Transparent,
                                        Color.Transparent,
                                        LiquidTokens.Colors.LensRimPinkRight,
                                    ),
                                ),
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = 3.dp.toPx()),
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        LiquidTokens.Colors.LensRimWhiteTop,
                                        Color.Transparent,
                                        Color.Transparent,
                                        LiquidTokens.Colors.LensRimMintBottom,
                                    ),
                                ),
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = 3.dp.toPx()),
                            )
                            // Crisp outer dark hairline
                            drawRoundRect(
                                color = LiquidTokens.Colors.LensOutlineDark,
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        },
                ) {
                    // 1.3x magnified copy of the tab row anchored to lens center
                    val centerInBarPx = with(density) { (animLensLeft + animLensWidth / 2).toPx() }
                    val pillWPx = with(density) { pillWidthDp.toPx() }.coerceAtLeast(1f)
                    val originX = (centerInBarPx / pillWPx).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .offset(x = -animLensLeft, y = -lensTopDp)
                            .width(pillWidthDp)
                            .height(pillHeightDp)
                            .graphicsLayer {
                                val mag = LiquidTokens.Navbar.LensMagnification
                                scaleX = mag
                                scaleY = mag
                                transformOrigin = TransformOrigin(originX, 0.5f)
                            },
                    ) {
                        TabRowContent(
                            tabs = tabs,
                            activeIndex = activeTab,
                            tabWidth = tabWidthDp,
                            innerPadding = innerPadDp,
                            interactive = false,
                        )
                    }
                }
            }
        }

        // ---------------------------------------------------------------------
        // Separate Round Glass Search Button (68dp x 68dp)
        // ---------------------------------------------------------------------
        val searchBlurModifier = if (blurEnabled && blurRadius > 0.dp) {
            Modifier.hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = LiquidTokens.Colors.NavPillFill,
                    tints = listOf(HazeTint(LiquidTokens.Colors.NavPillFill.copy(alpha = 0.55f))),
                    blurRadius = blurRadius,
                ),
            )
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .size(LiquidTokens.Navbar.SearchButtonSize)
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }
                .shadow(elevation = 14.dp, shape = CircleShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(CircleShape)
                .then(searchBlurModifier)
                .background(LiquidTokens.Colors.NavPillFill)
                .border(
                    width = 1.dp,
                    color = if (searchSelected) LiquidTokens.Colors.AccentBlue.copy(alpha = 0.65f) else LiquidTokens.Colors.DarkGlassRim,
                    shape = CircleShape,
                )
                .drawBehind {
                    drawLine(
                        color = LiquidTokens.Colors.DarkGlassInnerHighlight,
                        start = Offset(size.width * 0.25f, 1.5f),
                        end = Offset(size.width * 0.75f, 1.5f),
                        strokeWidth = 1.5f,
                    )
                }
                .semantics {
                    role = Role.Button
                    contentDescription = searchContentDescription
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isSearchPressed = true
                        if (hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.none { it.pressed }) break
                            }
                            onSearchClick()
                        } finally {
                            isSearchPressed = false
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = searchIcon,
                contentDescription = null,
                tint = if (searchSelected || isSearchPressed) LiquidTokens.Colors.AccentBlue else Color.White,
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        val iconZoom = if (isSearchPressed && animationsEnabled) 1.15f else 1f
                        scaleX = iconZoom
                        scaleY = iconZoom
                    },
            )
        }
    }
}

@Composable
private fun TabRowContent(
    tabs: List<LiquidNavTab>,
    activeIndex: Int,
    tabWidth: Dp,
    innerPadding: Dp,
    interactive: Boolean,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        tabs.forEachIndexed { index, tab ->
            val isActive = index == activeIndex
            val tint = if (isActive) LiquidTokens.Colors.AccentBlue else LiquidTokens.Colors.InactiveTabLight
            val semanticsMod = if (interactive) {
                Modifier.semantics {
                    role = Role.Tab
                    selected = isActive
                    contentDescription = tab.label
                }
            } else {
                Modifier
            }
            Column(
                modifier = Modifier
                    .offset(x = innerPadding + tabWidth * index, y = LiquidTokens.Navbar.TabTopOffset)
                    .width(tabWidth)
                    .height(LiquidTokens.Navbar.TabHeight)
                    .then(semanticsMod),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    color = tint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
