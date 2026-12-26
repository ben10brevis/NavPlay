package com.nuvio.app.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.glass.GlassSurface
import com.nuvio.app.core.ui.glass.LiquidGlassPhysics
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Geometry of the shelf card that was long-pressed, captured in root coordinates
 * right before the long-press callback fires. Used as the start frame of the
 * shared-element zoom in [NuvioPosterZoomActionOverlay].
 */
data class PosterZoomAnchor(
    val boundsInRoot: Rect,
    val imageUrl: String?,
    val cornerRadius: Dp,
) {
    internal var source: PosterLiftSource? = null
}

/**
 * Hand-off slot between the pressed card and the overlay host. The card stashes
 * its anchor synchronously inside the long-press callback; the host consumes it
 * in the same call stack, so the value can never go stale.
 */
object PosterZoomAnchorHolder {
    private var pending: PosterZoomAnchor? = null

    fun stash(anchor: PosterZoomAnchor) {
        pending = anchor
    }

    fun consume(): PosterZoomAnchor? = pending.also { pending = null }
}

object PosterZoomSiblingHolder {
    private var pending: List<Any>? = null

    fun stash(items: List<Any>) {
        pending = items
    }

    fun consume(): List<Any>? = pending.also { pending = null }
}

enum class PosterZoomOverlayExitAnimation {
    COLLAPSE,
    DISINTEGRATE,
}

class PosterZoomOverlayAction(
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
    val exitAnimation: PosterZoomOverlayExitAnimation = if (isDestructive) {
        PosterZoomOverlayExitAnimation.DISINTEGRATE
    } else {
        PosterZoomOverlayExitAnimation.COLLAPSE
    },
    val onSelected: () -> Unit,
)

private enum class PosterZoomPhase {
    Open,
    Closing,
    Disintegrating,
}

private const val PosterZoomVisibilityThreshold = 0.0005f
private val PosterZoomExpandSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 340f,
    visibilityThreshold = PosterZoomVisibilityThreshold,
)
private val PosterZoomCollapseSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 460f,
    visibilityThreshold = PosterZoomVisibilityThreshold,
)
private val PosterZoomMenuSpring = spring<Float>(
    dampingRatio = 0.8f,
    stiffness = 420f,
    visibilityThreshold = Spring.DefaultDisplacementThreshold,
)

/**
 * Apple-style long-press preview: the pressed poster lifts off the shelf and
 * springs to the centre of the screen, the app content behind is blurred and
 * dimmed, and an action menu cascades in underneath. Destructive actions burn
 * the centred poster away with [DisintegratingContainer] instead of zooming back.
 */
@Composable
fun NuvioPosterZoomActionOverlay(
    imageUrl: String?,
    title: String,
    subtitle: String?,
    isWatched: Boolean = false,
    blurred: Boolean = false,
    depthSurface: NuvioCardDepthSurface = NuvioCardDepthSurface.Posters,
    anchor: PosterZoomAnchor?,
    actions: List<PosterZoomOverlayAction>,
    hazeState: HazeState,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier,
    onSwipeSibling: ((delta: Int) -> Unit)? = null,
    imdbRating: String? = null,
    genres: List<String> = emptyList(),
    description: String? = null,
    onPlayClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    val previewShape = RoundedCornerShape(PosterZoomFinalCornerRadius)
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val source = remember(anchor) { anchor?.source }
    val currentOnDismissed by rememberUpdatedState(onDismissed)
    val currentOnSwipeSibling by rememberUpdatedState(onSwipeSibling)

    // A context menu shows a snapshot of the moment it was invoked; don't let
    // repository updates mid-animation relabel or reorder the rows.
    val frozenActions = remember(title, imageUrl) { actions }

    val zoom = remember { Animatable(0f) }
    val scrim = remember { Animatable(0f) }
    val menu = remember { Animatable(0f) }
    val shadowFade = remember { Animatable(1f) }
    val swipeOffsetX = remember { Animatable(0f) }
    var phase by remember { mutableStateOf(PosterZoomPhase.Open) }
    var destructiveAction by remember { mutableStateOf<PosterZoomOverlayAction?>(null) }
    var returnBounds by remember { mutableStateOf<Rect?>(null) }
    var lifted by remember { mutableStateOf(false) }
    var showFallback by remember { mutableStateOf(source == null) }

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var slotBounds by remember { mutableStateOf<Rect?>(null) }

    DisposableEffect(source) {
        onDispose { source?.land() }
    }

    LaunchedEffect(slotBounds != null, phase) {
        if (slotBounds == null || phase != PosterZoomPhase.Open) return@LaunchedEffect
        lifted = source?.lift() == true
        showFallback = !lifted
        launch { scrim.animateTo(1f, tween(durationMillis = 260, easing = NuvioTokens.Motion.standard)) }
        launch { zoom.animateTo(1f, PosterZoomExpandSpring) }
        launch {
            delay(60)
            menu.animateTo(1f, PosterZoomMenuSpring)
        }
    }

    fun close(afterClose: (() -> Unit)? = null) {
        if (phase != PosterZoomPhase.Open) return
        returnBounds = source?.bounds
        phase = PosterZoomPhase.Closing
        scope.launch {
            coroutineScope {
                launch { menu.animateTo(0f, tween(durationMillis = 140)) }
                launch {
                    delay(80)
                    scrim.animateTo(0f, tween(durationMillis = 260, easing = NuvioTokens.Motion.standard))
                }
                launch { zoom.animateTo(0f, PosterZoomCollapseSpring) }
            }
            currentOnDismissed()
            afterClose?.invoke()
        }
    }

    fun select(action: PosterZoomOverlayAction) {
        if (phase != PosterZoomPhase.Open) return
        if (action.exitAnimation == PosterZoomOverlayExitAnimation.DISINTEGRATE) {
            phase = PosterZoomPhase.Disintegrating
            destructiveAction = action
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                launch { menu.animateTo(0f, tween(durationMillis = 160)) }
                launch { shadowFade.animateTo(0f, tween(durationMillis = 350)) }
            }
        } else {
            close(afterClose = action.onSelected)
        }
    }

    PlatformBackHandler(enabled = true) {
        close()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> rootOrigin = coordinates.positionInRoot() }
            .pointerInput(Unit) {
                detectTapGestures { close() }
            },
    ) {
        val anchorAspect = anchor
            ?.boundsInRoot
            ?.takeIf { it.height > 0f }
            ?.let { it.width / it.height }
            ?: 0.675f
        val aspect = anchorAspect.coerceIn(0.35f, 2.4f)
        val maxPosterWidth = if (aspect >= 1f) maxWidth * 0.8f else maxWidth * 0.6f
        val posterHeight = min(maxPosterWidth / aspect, maxHeight * 0.44f)
        val posterWidth = posterHeight * aspect
        val menuWidth = min(280.dp, maxWidth - NuvioTokens.Space.s48)
        val infoWidth = min(332.dp, maxWidth - NuvioTokens.Space.s24)
        val columnWidth = max(posterWidth, menuWidth)

        val appearance = com.nuvio.app.core.ui.appearance.LocalAppearanceSettings.current
        if (appearance.posterMenuBlurEnabled && appearance.posterMenuBlurRadiusDp > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeEffect(state = hazeState) {
                        blurRadius = appearance.posterMenuBlurRadiusDp.dp
                        inputScale = HazeInputScale.Auto
                        noiseFactor = 0f
                        blurredEdgeTreatment = BlurredEdgeTreatment.Rectangle
                        clipToAreasBounds = false
                        expandLayerBounds = true
                        alpha = scrim.value.coerceIn(0f, 1f)
                    },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.Black.copy(alpha = appearance.posterMenuDimOpacity.coerceIn(0.1f, 0.95f) * scrim.value.coerceIn(0f, 1f)),
                ),
        )

        if (phase == PosterZoomPhase.Open) {
            Text(
                text = if (currentOnSwipeSibling != null) {
                    "Swipe Left / Right · Tap Outside to Close"
                } else {
                    "Drag for 3D · Tap Outside to Close"
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f * scrim.value.coerceIn(0f, 1f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .width(columnWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Invisible slot marking where the zoomed poster comes to rest.
            Box(
                modifier = Modifier
                    .size(width = posterWidth, height = posterHeight)
                    .onGloballyPositioned { coordinates -> slotBounds = coordinates.boundsInRoot() },
            )

            Spacer(modifier = Modifier.height(NuvioTokens.Space.s18))

            val useRichPreviewCard = onPlayClick != null || onInfoClick != null || !imdbRating.isNullOrBlank() || !description.isNullOrBlank()
            var showAllActions by remember(title, imageUrl) { mutableStateOf(false) }

            if (useRichPreviewCard && !showAllActions) {
                val cardShape = RoundedCornerShape(22.dp)
                val primaryListAction = frozenActions.firstOrNull()
                Column(
                    modifier = Modifier
                        .width(infoWidth)
                        .graphicsLayer {
                            val progress = menu.value.coerceIn(0f, 1f)
                            alpha = progress
                            translationY = (1f - progress) * NuvioTokens.Space.s10.toPx()
                        }
                        .clip(cardShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    Color(0xD90E111A),
                                ),
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.24f), cardShape)
                        .clickable(enabled = false) {}
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        imdbRating?.takeIf { it.isNotBlank() }?.let { rating ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFF5C518))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "IMDb $rating",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0A0A0F),
                                )
                            }
                        }
                        val metaLine = buildList {
                            subtitle?.takeIf { it.isNotBlank() }?.let { add(it) }
                            genres.take(2).forEach { g -> if (g.isNotBlank()) add(g) }
                        }.joinToString(" · ")
                        if (metaLine.isNotEmpty()) {
                            Text(
                                text = metaLine,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    description?.takeIf { it.isNotBlank() }?.let { desc ->
                        Text(
                            text = desc,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onPlayClick != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable(enabled = phase == PosterZoomPhase.Open) {
                                        close(afterClose = onPlayClick)
                                    },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color(0xFF0A0E17),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Play",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0A0E17),
                                )
                            }
                        }
                        if (primaryListAction != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(0.85.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                    .clickable(enabled = phase == PosterZoomPhase.Open) {
                                        select(primaryListAction)
                                    },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (primaryListAction.isDestructive) "✓ Saved" else "+ List",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                        if (onInfoClick != null) {
                            Row(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(0.85.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                    .clickable(enabled = phase == PosterZoomPhase.Open) {
                                        close(afterClose = onInfoClick)
                                    },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "ⓘ Info",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(0.85.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable(enabled = phase == PosterZoomPhase.Open) {
                                    showAllActions = true
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .width(columnWidth)
                        .graphicsLayer {
                            val progress = menu.value.coerceIn(0f, 1f)
                            alpha = progress
                            translationY = (1f - progress) * NuvioTokens.Space.s10.toPx()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = NuvioTokens.Space.s12),
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(NuvioTokens.Space.s4))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.colors.textMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = NuvioTokens.Space.s12),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(NuvioTokens.Space.s14))

                PosterZoomLiquidGlassMenu(
                    actions = frozenActions,
                    menuProgress = menu.value,
                    enabled = phase == PosterZoomPhase.Open,
                    menuWidth = menuWidth,
                    hazeState = hazeState,
                    onSelectAction = { select(it) },
                )
            }
        }

        // The travelling poster itself, drawn above the slot column.
        val posterWidthPx = with(LocalDensity.current) { posterWidth.toPx() }.coerceAtLeast(1f)
        Box(
            modifier = Modifier
                .align(AbsoluteAlignment.TopLeft)
                .size(width = posterWidth, height = posterHeight)
                .pointerInput(posterWidthPx, phase, appearance.posterMenu3dSwipeEnabled) {
                    if (phase != PosterZoomPhase.Open || !appearance.posterMenu3dSwipeEnabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val threshold = posterWidthPx * 0.28f
                            val dx = swipeOffsetX.value
                            val switcher = currentOnSwipeSibling
                            if (switcher != null && abs(dx) >= threshold) {
                                val delta = if (dx < 0f) 1 else -1
                                val exitTarget = if (dx < 0f) -posterWidthPx * 1.15f else posterWidthPx * 1.15f
                                scope.launch {
                                    swipeOffsetX.animateTo(exitTarget, tween(150))
                                    showFallback = true
                                    lifted = false
                                    switcher(delta)
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    swipeOffsetX.snapTo(-exitTarget * 0.85f)
                                    swipeOffsetX.animateTo(0f, spring(dampingRatio = 0.74f, stiffness = 360f))
                                }
                            } else {
                                scope.launch {
                                    swipeOffsetX.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 380f))
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                swipeOffsetX.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 380f))
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                val next = (swipeOffsetX.value + dragAmount).coerceIn(-posterWidthPx * 1.1f, posterWidthPx * 1.1f)
                                swipeOffsetX.snapTo(next)
                            }
                        },
                    )
                }
                .graphicsLayer {
                    val slot = slotBounds
                    if (slot == null || slot.width <= 0f) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val progress = zoom.value
                    val clamped = progress.coerceIn(0f, 1f)
                    val start = returnBounds ?: posterStartBounds(anchor = anchor, slot = slot)
                    val dragNorm = if (appearance.posterMenu3dSwipeEnabled) {
                        (swipeOffsetX.value / posterWidthPx).coerceIn(-1.2f, 1.2f)
                    } else {
                        0f
                    }
                    val depthScale = 1f - abs(dragNorm).coerceAtMost(1f) * 0.08f
                    val scale = lerp(start.width / slot.width, 1f, progress) * depthScale
                    scaleX = scale
                    scaleY = lerp(start.height / slot.height, 1f, progress) * depthScale
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = lerp(start.left, slot.left, progress) - rootOrigin.x + swipeOffsetX.value
                    translationY = lerp(start.top, slot.top, progress) - rootOrigin.y
                    rotationY = -dragNorm * appearance.posterMenu3dTiltDegrees.coerceIn(8f, 40f)
                    cameraDistance = 16f * density
                    alpha = when {
                        lifted -> 1f
                        !showFallback -> 0f
                        anchor == null -> clamped
                        else -> (clamped / 0.08f).coerceIn(0f, 1f)
                    } * (1f - abs(dragNorm).coerceIn(0f, 1f) * 0.35f)
                    shape = RoundedCornerShape(
                        if (lifted && anchor != null) {
                            anchor.cornerRadius.toPx() * slot.width / anchor.boundsInRoot.width
                        } else {
                            posterCornerRadiusPx(anchor, clamped, scale)
                        },
                    )
                    clip = false
                    shadowElevation = NuvioTokens.Space.s24.toPx() * clamped * shadowFade.value
                },
        ) {
            DisintegratingContainer(
                disintegrating = phase == PosterZoomPhase.Disintegrating,
                onDisintegrationStarted = {
                    destructiveAction?.onSelected?.invoke()
                    destructiveAction = null
                },
                onDisintegrated = {
                    scope.launch {
                        scrim.animateTo(0f, tween(durationMillis = 300, easing = NuvioTokens.Motion.standard))
                        currentOnDismissed()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                if (!showFallback && source != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind { drawLiftedPoster(source) },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val clamped = zoom.value.coerceIn(0f, 1f)
                                val slot = slotBounds
                                val scale = if (slot != null && slot.width > 0f) {
                                    posterScale(anchor = anchor, slot = slot, progress = zoom.value)
                                } else {
                                    1f
                                }
                                shape = RoundedCornerShape(posterCornerRadiusPx(anchor, clamped, scale))
                                clip = true
                            }
                            .background(tokens.colors.surfaceCard)
                            .nuvioCardDepth(
                                shape = previewShape,
                                surface = depthSurface,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (imageUrl != null) {
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = title,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (blurred) Modifier.blur(NuvioTokens.Space.s18) else Modifier),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Text(
                                text = title,
                                modifier = Modifier.padding(NuvioTokens.Space.s14),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.colors.textMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        NuvioPosterWatchedOverlay(
                            isWatched = isWatched,
                            modifier = Modifier.graphicsLayer {
                                val slot = slotBounds
                                if (slot != null && slot.width > 0f) {
                                    val scale = posterScale(
                                        anchor = anchor,
                                        slot = slot,
                                        progress = zoom.value,
                                    ).coerceAtLeast(0.001f)
                                    scaleX = 1f / scale
                                    scaleY = 1f / scale
                                    transformOrigin = TransformOrigin(1f, 0f)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterZoomLiquidGlassMenu(
    actions: List<PosterZoomOverlayAction>,
    menuProgress: Float,
    enabled: Boolean,
    menuWidth: Dp,
    hazeState: HazeState,
    onSelectAction: (PosterZoomOverlayAction) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val menuShape = RoundedCornerShape(22.dp)
    val pillShape = RoundedCornerShape(16.dp)

    val rowRects = remember(actions.size) {
        mutableStateListOf<Rect?>().apply { repeat(actions.size) { add(null) } }
    }
    var hoveredIndex by remember { mutableIntStateOf(-1) }
    var isDragging by remember { mutableStateOf(false) }

    // Rubber-band drag physics state
    val dragOffsetX = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val dragStretchY = remember { Animatable(1f) }
    var menuWidthPx by remember { mutableFloatStateOf(1f) }
    var menuHeightPx by remember { mutableFloatStateOf(1f) }

    // Sliding liquid glass pill geometry
    val targetRect = rowRects.getOrNull(hoveredIndex)
    val pillTop by animateFloatAsState(
        targetValue = targetRect?.top ?: 0f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 480f,
        ),
        label = "menuPillTop",
    )
    val pillHeight by animateFloatAsState(
        targetValue = targetRect?.height ?: 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 480f,
        ),
        label = "menuPillHeight",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (hoveredIndex in actions.indices) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "menuPillAlpha",
    )
    val hoveredAction = actions.getOrNull(hoveredIndex)
    val isDestructiveHover = hoveredAction?.isDestructive == true

    fun findRowAt(y: Float): Int {
        rowRects.forEachIndexed { index, rect ->
            if (rect != null && y >= rect.top && y <= rect.bottom) return index
        }
        return -1
    }

    fun rubberBand(delta: Float, maxPullPx: Float): Float {
        val absDelta = abs(delta)
        val damped = maxPullPx * (1f - 1f / (1f + absDelta / (maxPullPx * 1.6f)))
        return sign(delta) * damped
    }

    val maxPullY = with(density) { 18.dp.toPx() }
    val maxPullX = with(density) { 10.dp.toPx() }
    val outsideTolerancePx = with(density) { 28.dp.toPx() }

    GlassSurface(
        modifier = Modifier
            .width(menuWidth)
            .onGloballyPositioned { coords ->
                menuWidthPx = coords.size.width.toFloat().coerceAtLeast(1f)
                menuHeightPx = coords.size.height.toFloat().coerceAtLeast(1f)
            }
            .graphicsLayer {
                val clamped = menuProgress.coerceIn(0f, 1f)
                alpha = clamped
                val enterScale = 0.62f + 0.38f * menuProgress
                val stretch = dragStretchY.value
                scaleX = enterScale * (1f - (stretch - 1f) * 0.35f)
                scaleY = enterScale * stretch
                translationX = dragOffsetX.value
                translationY = dragOffsetY.value
                // Subtle 3D water-lens tilt following drag displacement
                rotationX = (-dragOffsetY.value / maxPullY) * 3.5f
                rotationY = (dragOffsetX.value / maxPullX) * 3.5f
                cameraDistance = 14f * this.density
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .pointerInput(actions, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    val startPos = down.position
                    val initialRow = findRowAt(startPos.y)
                    if (initialRow != hoveredIndex) {
                        hoveredIndex = initialRow
                        if (initialRow >= 0) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }

                    var lastPos = startPos
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            val releasedInBounds =
                                lastPos.x >= -outsideTolerancePx &&
                                    lastPos.x <= menuWidthPx + outsideTolerancePx &&
                                    lastPos.y >= -outsideTolerancePx &&
                                    lastPos.y <= menuHeightPx + outsideTolerancePx
                            val selectedIdx = if (releasedInBounds) hoveredIndex else -1
                            hoveredIndex = -1
                            isDragging = false
                            scope.launch {
                                dragOffsetX.animateTo(0f, LiquidGlassPhysics.Springs.Press.toFloatSpec())
                            }
                            scope.launch {
                                dragOffsetY.animateTo(0f, LiquidGlassPhysics.Springs.Press.toFloatSpec())
                            }
                            scope.launch {
                                dragStretchY.animateTo(1f, LiquidGlassPhysics.Springs.Press.toFloatSpec())
                            }
                            if (selectedIdx in actions.indices) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectAction(actions[selectedIdx])
                            }
                            break
                        }

                        change.consume()
                        lastPos = change.position
                        val deltaX = lastPos.x - startPos.x
                        val deltaY = lastPos.y - startPos.y

                        val inX = lastPos.x >= -outsideTolerancePx && lastPos.x <= menuWidthPx + outsideTolerancePx
                        val nextRow = if (inX) findRowAt(lastPos.y) else -1
                        if (nextRow != hoveredIndex) {
                            hoveredIndex = nextRow
                            if (nextRow >= 0) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }

                        // Rubber-band translation & subtle vertical stretch while dragging
                        val pulledX = rubberBand(deltaX, maxPullX)
                        val pulledY = rubberBand(deltaY, maxPullY)
                        val stretch = 1f + (abs(pulledY) / maxPullY) * 0.035f
                        scope.launch {
                            dragOffsetX.snapTo(pulledX)
                            dragOffsetY.snapTo(pulledY)
                            dragStretchY.snapTo(stretch)
                        }
                    }
                }
            },
        shape = menuShape,
        hazeState = hazeState,
        tintAlpha = 0.54f,
        elevation = 20.dp,
        useBackdropBlur = true,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF141A29).copy(alpha = 0.48f),
                            Color(0xFF0B0E17).copy(alpha = 0.62f),
                        ),
                    ),
                )
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.09f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.14f),
                        ),
                    ),
                ),
        ) {
            // Sliding concentric Liquid Glass highlight pill (no sharp rectangular edge gaps)
            if (pillAlpha > 0.01f && pillHeight > 0f) {
                val pillTopColor = if (isDestructiveHover) {
                    tokens.colors.danger.copy(alpha = 0.26f * pillAlpha)
                } else {
                    Color.White.copy(alpha = 0.20f * pillAlpha)
                }
                val pillBottomColor = if (isDestructiveHover) {
                    tokens.colors.danger.copy(alpha = 0.12f * pillAlpha)
                } else {
                    Color.White.copy(alpha = 0.08f * pillAlpha)
                }
                val pillBorderTop = if (isDestructiveHover) {
                    tokens.colors.danger.copy(alpha = 0.50f * pillAlpha)
                } else {
                    Color.White.copy(alpha = 0.36f * pillAlpha)
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, pillTop.roundToInt()) }
                        .fillMaxWidth()
                        .height(with(density) { pillHeight.toDp() })
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .background(
                            brush = Brush.verticalGradient(listOf(pillTopColor, pillBottomColor)),
                            shape = pillShape,
                        )
                        .border(
                            width = 0.8.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    pillBorderTop,
                                    Color.White.copy(alpha = 0.05f * pillAlpha),
                                ),
                            ),
                            shape = pillShape,
                        ),
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                actions.forEachIndexed { index, action ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = NuvioTokens.Space.s16)
                                .height(NuvioTokens.Space.hairline)
                                .background(Color.White.copy(alpha = 0.10f)),
                        )
                    }
                    PosterZoomMenuRow(
                        action = action,
                        isHovered = index == hoveredIndex,
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                rowRects[index] = coords.boundsInParent()
                            }
                            .graphicsLayer {
                                val stagger = index * 0.07f
                                val progress = ((menuProgress.coerceIn(0f, 1f) - stagger) / (1f - stagger))
                                    .coerceIn(0f, 1f)
                                alpha = progress
                                translationY = (1f - progress) * NuvioTokens.Space.s8.toPx()
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun PosterZoomMenuRow(
    action: PosterZoomOverlayAction,
    isHovered: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val rowScale by animateFloatAsState(
        targetValue = if (isHovered) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
        label = "menuRowScale",
    )
    val contentColor = if (action.isDestructive) tokens.colors.danger else tokens.colors.textPrimary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .padding(horizontal = NuvioTokens.Space.s18, vertical = NuvioTokens.Space.s16),
        horizontalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = action.label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            fontWeight = if (isHovered) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = action.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(NuvioTokens.Icon.md),
        )
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun posterStartBounds(anchor: PosterZoomAnchor?, slot: Rect): Rect =
    anchor?.boundsInRoot ?: slot.scaleAboutCenter(0.85f)

private fun posterScale(anchor: PosterZoomAnchor?, slot: Rect, progress: Float): Float =
    lerp(posterStartBounds(anchor = anchor, slot = slot).width / slot.width, 1f, progress)

private fun Rect.scaleAboutCenter(factor: Float): Rect {
    val newWidth = width * factor
    val newHeight = height * factor
    return Rect(
        offset = Offset(center.x - newWidth / 2f, center.y - newHeight / 2f),
        size = androidx.compose.ui.geometry.Size(newWidth, newHeight),
    )
}

private fun androidx.compose.ui.unit.Density.posterCornerRadiusPx(
    anchor: PosterZoomAnchor?,
    clampedProgress: Float,
    scale: Float,
): Float {
    val finalRadius = PosterZoomFinalCornerRadius.toPx()
    val startRadius = anchor?.cornerRadius?.toPx() ?: finalRadius
    val apparent = lerp(startRadius, finalRadius, clampedProgress)
    return if (scale > 0f) apparent / scale else apparent
}

private val PosterZoomFinalCornerRadius = NuvioTokens.Space.s18
