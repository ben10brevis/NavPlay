package com.nuvio.app.features.party

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.player.LiquidGlassCapsule
import kotlinx.coroutines.delay
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.party_mic_mute
import nuvio.composeapp.generated.resources.party_mic_turn_on
import nuvio.composeapp.generated.resources.party_video_call_label
import nuvio.composeapp.generated.resources.party_video_expand
import nuvio.composeapp.generated.resources.party_video_minimize
import nuvio.composeapp.generated.resources.party_you
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Stable
internal class PartyVideoCallOverlayController {
    var tileBoundsInStage by mutableStateOf<Rect?>(null)
    var canPinch by mutableStateOf(false)
    var isPinching by mutableStateOf(false)
    var onPinchStart: () -> Unit = {}
    var onPinchTransform: (zoom: Float, pan: Offset) -> Unit = { _, _ -> }
    var onPinchEnd: () -> Unit = {}
}

@Composable
internal fun rememberPartyVideoCallOverlayController(): PartyVideoCallOverlayController =
    remember { PartyVideoCallOverlayController() }

/**
 * Intercepts two-finger pinch-in / pinch-out gestures anchored on or straddling the
 * floating video call tile so resizing works smoothly even when fingers start slightly
 * outside a small PiP tile, without stealing single-finger taps or player gestures.
 */
internal fun Modifier.partyVideoStagePinchGestures(
    controller: PartyVideoCallOverlayController,
    haloDp: Dp = 44.dp,
): Modifier = pointerInput(controller, haloDp) {
    val haloPx = haloDp.toPx()
    awaitEachGesture {
        var pinchActive = false
        var initialSpan = 0f
        var initialCentroid = Offset.Zero
        var previousSpan = 0f
        var previousCentroid = Offset.Zero
        val touchSlop = viewConfiguration.touchSlop

        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break

                if (!controller.canPinch) {
                    if (pinchActive) {
                        controller.onPinchEnd()
                        pinchActive = false
                    }
                    continue
                }

                if (pressed.size >= 2) {
                    val p1 = pressed[0].position
                    val p2 = pressed[1].position
                    val centroid = (p1 + p2) / 2f
                    val span = hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()).toFloat()

                    if (!pinchActive) {
                        val expandedBounds = controller.tileBoundsInStage?.inflate(haloPx)
                        val hitsTile = expandedBounds != null && (
                            expandedBounds.contains(p1) ||
                                expandedBounds.contains(p2) ||
                                expandedBounds.contains(centroid)
                            )
                        if (!hitsTile) {
                            initialSpan = 0f
                            previousSpan = 0f
                            continue
                        }
                        if (initialSpan <= 0f) {
                            initialSpan = span
                            initialCentroid = centroid
                            previousSpan = span
                            previousCentroid = centroid
                        }
                        val spanDelta = abs(span - initialSpan)
                        val centroidDelta = (centroid - initialCentroid).getDistance()
                        if (spanDelta > touchSlop * 0.5f || centroidDelta > touchSlop) {
                            pinchActive = true
                            controller.isPinching = true
                            controller.onPinchStart()
                            if (previousSpan > 1f && span > 1f) {
                                controller.onPinchTransform(span / previousSpan, centroid - previousCentroid)
                            }
                            previousSpan = span
                            previousCentroid = centroid
                        }
                        pressed.forEach { it.consume() }
                    } else {
                        pressed.forEach { it.consume() }
                        if (previousSpan > 1f && span > 1f) {
                            controller.onPinchTransform(span / previousSpan, centroid - previousCentroid)
                        }
                        previousSpan = span
                        previousCentroid = centroid
                    }
                } else {
                    if (pinchActive) {
                        // Consume the remaining finger until lift so releasing one finger
                        // after pinching does not trigger a stray seek/tap on the player.
                        pressed.forEach { it.consume() }
                    }
                    initialSpan = 0f
                    previousSpan = 0f
                }
            }
        } finally {
            if (pinchActive) {
                controller.isPinching = false
                controller.onPinchEnd()
            }
        }
    }
}

/**
 * Clean, WhatsApp-style floating PiP video call overlay on the media player stage.
 * Supports dragging anywhere across the entire screen, pinch-in/pinch-out resizing,
 * cinema auto-fade, minimize to a compact glass call pill, and tap-to-reveal minimal
 * Mic / Minimize controls.
 */
@Composable
internal fun PartyVideoCallOverlay(
    controlsVisible: Boolean,
    horizontalSafePadding: Dp,
    visible: Boolean = true,
    overlayController: PartyVideoCallOverlayController? = null,
    modifier: Modifier = Modifier,
) {
    val partyState by PartyRepository.state.collectAsStateWithLifecycle()
    val voiceState by PartyVoice.state.collectAsStateWithLifecycle()
    val videoState by PartyVideo.state.collectAsStateWithLifecycle()
    val party = partyState.party ?: return

    PartyVideoCallOverlayContent(
        party = party,
        voiceState = voiceState,
        videoState = videoState,
        controlsVisible = controlsVisible,
        horizontalSafePadding = horizontalSafePadding,
        visible = visible,
        overlayController = overlayController,
        onToggleMic = PartyVoice::toggleMic,
        modifier = modifier,
    )
}

@Composable
internal fun PartyVideoCallOverlayContent(
    party: ActiveParty,
    voiceState: PartyVoiceUiState,
    videoState: PartyVideoUiState,
    controlsVisible: Boolean,
    horizontalSafePadding: Dp,
    visible: Boolean = true,
    overlayController: PartyVideoCallOverlayController? = null,
    onToggleMic: () -> Unit = PartyVoice::toggleMic,
    modifier: Modifier = Modifier,
) {
    val hasRemoteCamera = videoState.remoteCamActiveMemberIds.any { it != party.memberId }
    val hasRemoteSpeaking = voiceState.speakingMemberIds.any { it != party.memberId }
    val remoteMembers = party.members.filter { it.id != party.memberId }

    val primaryMember = remember(remoteMembers, videoState.remoteCamActiveMemberIds, voiceState.speakingMemberIds) {
        remoteMembers.firstOrNull { it.id in videoState.remoteCamActiveMemberIds }
            ?: remoteMembers.firstOrNull { it.id in voiceState.speakingMemberIds }
            ?: remoteMembers.firstOrNull()
    }
    val selfMember = remember(party.members, party.memberId) {
        party.member(party.memberId)
    }

    val callActive = videoState.camEnabled ||
        hasRemoteCamera ||
        voiceState.micEnabled ||
        hasRemoteSpeaking

    val shouldDisplay = visible && callActive && (
        primaryMember != null ||
            (videoState.showSelfOnScreen && videoState.camEnabled)
        )

    var collapsed by remember(party.id) { mutableStateOf(false) }
    var callControlsOpen by remember(party.id) { mutableStateOf(false) }
    var controlsActivityTick by remember { mutableStateOf(0) }
    var userOffset by remember(party.id) { mutableStateOf<Offset?>(null) }
    var tileScale by remember(party.id) { mutableFloatStateOf(1f) }
    var isInteracting by remember { mutableStateOf(false) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var tileSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(callControlsOpen, controlsActivityTick) {
        if (!callControlsOpen) return@LaunchedEffect
        delay(CONTROLS_AUTO_HIDE_MS)
        callControlsOpen = false
    }

    if (!shouldDisplay) {
        DisposableEffect(overlayController) {
            overlayController?.canPinch = false
            overlayController?.tileBoundsInStage = null
            onDispose {}
        }
        return
    }

    val density = LocalDensity.current
    val safeInsets = WindowInsets.safeContent
    val baseWidthPx = with(density) { TILE_WIDTH.toPx() }
    val baseHeightPx = with(density) { TILE_HEIGHT.toPx() }
    val defaultSafeRightPx = with(density) { horizontalSafePadding.toPx() + 12.dp.toPx() }
    val hudTopOffsetPx = with(density) {
        safeInsets.getTop(density).toFloat() + if (controlsVisible) 66.dp.toPx() else 12.dp.toPx()
    }
    val animatedDefaultTopPx by animateFloatAsState(
        targetValue = hudTopOffsetPx,
        animationSpec = tween(200),
        label = "partyCallDefaultTop",
    )

    val effectiveScale = clampPartyVideoScale(tileScale, stageSize, baseWidthPx, baseHeightPx)
    LaunchedEffect(stageSize) {
        if (stageSize.width > 0 && stageSize.height > 0 && effectiveScale != tileScale) {
            tileScale = effectiveScale
        }
    }

    val activeTileWidthPx = if (tileSize.width > 0) tileSize.width.toFloat() else baseWidthPx * effectiveScale
    val activeTileHeightPx = if (tileSize.height > 0) tileSize.height.toFloat() else baseHeightPx * effectiveScale

    fun clampOffset(
        raw: Offset,
        widthPx: Float = activeTileWidthPx,
        heightPx: Float = activeTileHeightPx,
    ): Offset = clampPartyVideoOffset(raw, stageSize, widthPx, heightPx)

    LaunchedEffect(stageSize, tileSize) {
        userOffset?.let { current ->
            val clamped = clampOffset(current)
            if (clamped != current) userOffset = clamped
        }
    }

    val defaultX = if (stageSize.width > 0 && activeTileWidthPx > 0f) {
        (stageSize.width - activeTileWidthPx - defaultSafeRightPx)
            .coerceIn(0f, (stageSize.width - activeTileWidthPx).coerceAtLeast(0f))
    } else {
        0f
    }
    val defaultPos = clampOffset(Offset(defaultX, animatedDefaultTopPx))
    val currentPos = userOffset?.let { clampOffset(it) } ?: defaultPos

    fun ensureUserOffsetInitialized(): Offset {
        val current = userOffset
        if (current != null) return current
        userOffset = defaultPos
        return defaultPos
    }

    fun applyDrag(delta: Offset) {
        val base = ensureUserOffsetInitialized()
        userOffset = clampOffset(base + delta)
    }

    fun applyPinch(zoom: Float, pan: Offset) {
        val base = ensureUserOffsetInitialized()
        val (nextScale, nextOffset) = applyPartyVideoPinch(
            currentOffset = base,
            currentScale = tileScale,
            zoom = zoom,
            pan = pan,
            stageSize = stageSize,
            baseWidthPx = baseWidthPx,
            baseHeightPx = baseHeightPx,
        )
        tileScale = nextScale
        userOffset = nextOffset
    }

    val ensureUserOffsetInitializedState by rememberUpdatedState(::ensureUserOffsetInitialized)
    val applyDragState by rememberUpdatedState(::applyDrag)
    val applyPinchStartState by rememberUpdatedState {
        isInteracting = true
        ensureUserOffsetInitialized()
        Unit
    }
    val applyPinchTransformState by rememberUpdatedState(::applyPinch)
    val applyPinchEndState by rememberUpdatedState {
        isInteracting = false
    }

    if (overlayController != null) {
        overlayController.canPinch = stageSize.width > 0 && !collapsed && displayedReady(primaryMember, videoState)
        overlayController.tileBoundsInStage = if (stageSize.width > 0 && activeTileWidthPx > 0f && activeTileHeightPx > 0f) {
            Rect(
                left = currentPos.x,
                top = currentPos.y,
                right = currentPos.x + activeTileWidthPx,
                bottom = currentPos.y + activeTileHeightPx,
            )
        } else {
            null
        }
        overlayController.onPinchStart = { applyPinchStartState() }
        overlayController.onPinchTransform = { zoom, pan -> applyPinchTransformState(zoom, pan) }
        overlayController.onPinchEnd = { applyPinchEndState() }
        DisposableEffect(overlayController) {
            onDispose {
                overlayController.canPinch = false
                overlayController.tileBoundsInStage = null
            }
        }
    }

    val cinemaAlpha by animateFloatAsState(
        targetValue = if (!controlsVisible && videoState.cinemaAutoFade && !isInteracting && !callControlsOpen) {
            CINEMA_DIM_ALPHA
        } else {
            1f
        },
        animationSpec = tween(220),
        label = "partyCallCinemaAlpha",
    )

    val displayedMember = primaryMember ?: selfMember
    val isDisplayedSelf = primaryMember == null
    val displayedFrame: ImageBitmap? = when {
        displayedMember == null -> null
        isDisplayedSelf -> videoState.selfFrame.takeIf { videoState.camEnabled }
        else -> videoState.remoteFrames[displayedMember.id]
    }
    val displayedSpeaking = displayedMember != null && displayedMember.id in voiceState.speakingMemberIds
    val showSelfInset = primaryMember != null && videoState.showSelfOnScreen && videoState.camEnabled

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { stageSize = it },
    ) {
        val visiblePos = stageSize.width > 0
        AnimatedVisibility(
            visible = visiblePos,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(currentPos.x.roundToInt(), currentPos.y.roundToInt()) }
                    .onSizeChanged { tileSize = it }
                    .graphicsLayer { alpha = cinemaAlpha }
                    .pointerInput(party.id, collapsed, overlayController) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // Consume DOWN in Main pass (after child clickables saw it) so ancestor
                            // player surface tap/drag gestures ignore touches on the call overlay.
                            down.consume()

                            var dragging = false
                            var pinching = false
                            var totalDrag = Offset.Zero
                            var previousSpan = 0f
                            val touchSlop = viewConfiguration.touchSlop

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    if (overlayController?.isPinching == true) {
                                        break
                                    }
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break

                                    if (pressed.size >= 2 && !collapsed) {
                                        val p1 = pressed[0].position
                                        val p2 = pressed[1].position
                                        val span = hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()).toFloat()
                                        val pan = (pressed[0].positionChange() + pressed[1].positionChange()) / 2f
                                        if (!pinching) {
                                            pinching = true
                                            isInteracting = true
                                            ensureUserOffsetInitializedState()
                                            previousSpan = span
                                        } else if (previousSpan > 1f && span > 1f) {
                                            applyPinchTransformState(span / previousSpan, pan)
                                            previousSpan = span
                                        }
                                        pressed.forEach { it.consume() }
                                    } else if (!pinching) {
                                        val primary = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                                        val delta = primary.positionChange()
                                        if (!dragging) {
                                            totalDrag += delta
                                            if (totalDrag.getDistance() > touchSlop) {
                                                dragging = true
                                                isInteracting = true
                                                ensureUserOffsetInitializedState()
                                                applyDragState(totalDrag)
                                                primary.consume()
                                            }
                                        } else {
                                            applyDragState(delta)
                                            primary.consume()
                                        }
                                    }
                                }
                            } finally {
                                if (dragging || pinching) {
                                    isInteracting = false
                                }
                            }
                        }
                    },
            ) {
                if (collapsed) {
                    val activeSpeakerName = party.members
                        .firstOrNull { it.id in voiceState.speakingMemberIds }
                        ?.shortDisplayName()
                        ?: stringResource(Res.string.party_video_call_label)
                    CollapsedCallPill(
                        member = displayedMember,
                        frame = displayedFrame,
                        speaking = voiceState.speakingMemberIds.isNotEmpty(),
                        label = activeSpeakerName,
                        onExpand = { collapsed = false },
                    )
                } else if (displayedMember != null) {
                    FloatingCallTile(
                        member = displayedMember,
                        isSelfMain = isDisplayedSelf,
                        frame = displayedFrame,
                        speaking = displayedSpeaking,
                        showSelfInset = showSelfInset,
                        selfMember = selfMember,
                        selfFrame = videoState.selfFrame,
                        micEnabled = voiceState.micEnabled,
                        voiceSupported = voiceState.supported,
                        controlsOpen = callControlsOpen,
                        scale = effectiveScale,
                        onToggleControls = {
                            callControlsOpen = !callControlsOpen
                            if (callControlsOpen) controlsActivityTick += 1
                        },
                        onToggleMic = {
                            controlsActivityTick += 1
                            onToggleMic()
                        },
                        onMinimize = {
                            callControlsOpen = false
                            collapsed = true
                        },
                    )
                }
            }
        }
    }
}

private fun displayedReady(primaryMember: PartyMember?, videoState: PartyVideoUiState): Boolean =
    primaryMember != null || (videoState.showSelfOnScreen && videoState.camEnabled)

internal fun clampPartyVideoScale(
    rawScale: Float,
    stageSize: IntSize,
    baseWidthPx: Float,
    baseHeightPx: Float,
): Float {
    val maxScaleByStage = if (stageSize.width > 0 && stageSize.height > 0 && baseWidthPx > 0f && baseHeightPx > 0f) {
        minOf(
            (stageSize.width * MAX_STAGE_COVERAGE) / baseWidthPx,
            (stageSize.height * MAX_STAGE_COVERAGE) / baseHeightPx,
        )
    } else {
        PARTY_VIDEO_MAX_SCALE
    }
    val effectiveMax = minOf(PARTY_VIDEO_MAX_SCALE, maxScaleByStage).coerceAtLeast(PARTY_VIDEO_MIN_SCALE)
    return rawScale.coerceIn(PARTY_VIDEO_MIN_SCALE, effectiveMax)
}

internal fun clampPartyVideoOffset(
    raw: Offset,
    stageSize: IntSize,
    tileWidthPx: Float,
    tileHeightPx: Float,
): Offset {
    if (stageSize.width <= 0 || stageSize.height <= 0 || tileWidthPx <= 0f || tileHeightPx <= 0f) {
        return raw
    }
    val maxX = (stageSize.width.toFloat() - tileWidthPx).coerceAtLeast(0f)
    val maxY = (stageSize.height.toFloat() - tileHeightPx).coerceAtLeast(0f)
    return Offset(
        x = raw.x.coerceIn(0f, maxX),
        y = raw.y.coerceIn(0f, maxY),
    )
}

internal fun applyPartyVideoPinch(
    currentOffset: Offset,
    currentScale: Float,
    zoom: Float,
    pan: Offset,
    stageSize: IntSize,
    baseWidthPx: Float,
    baseHeightPx: Float,
): Pair<Float, Offset> {
    val safeZoom = zoom.takeIf { it.isFinite() && it > 0f } ?: 1f
    val oldW = baseWidthPx * currentScale
    val oldH = baseHeightPx * currentScale
    val newScale = clampPartyVideoScale(currentScale * safeZoom, stageSize, baseWidthPx, baseHeightPx)
    val newW = baseWidthPx * newScale
    val newH = baseHeightPx * newScale
    val centerShift = Offset((oldW - newW) / 2f, (oldH - newH) / 2f)
    val newOffset = clampPartyVideoOffset(currentOffset + centerShift + pan, stageSize, newW, newH)
    return newScale to newOffset
}

@Composable
private fun FloatingCallTile(
    member: PartyMember,
    isSelfMain: Boolean,
    frame: ImageBitmap?,
    speaking: Boolean,
    showSelfInset: Boolean,
    selfMember: PartyMember?,
    selfFrame: ImageBitmap?,
    micEnabled: Boolean,
    voiceSupported: Boolean,
    controlsOpen: Boolean,
    scale: Float,
    onToggleControls: () -> Unit,
    onToggleMic: () -> Unit,
    onMinimize: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val haptic = LocalHapticFeedback.current
    val tileWidth = TILE_WIDTH * scale
    val tileHeight = TILE_HEIGHT * scale
    val cornerRadius = (16f * scale).coerceIn(10f, 28f).dp
    val shape = RoundedCornerShape(cornerRadius)
    val borderWidth = if (speaking) 1.8.dp else 0.85.dp
    val borderColor = if (speaking) tokens.colors.accentStrong else Color.White.copy(alpha = 0.20f)
    val shortName = if (isSelfMain) stringResource(Res.string.party_you) else member.shortDisplayName()
    val insetWidth = (26f * scale).dp
    val insetHeight = (34f * scale).dp
    val insetPadding = (5f * scale).coerceIn(3f, 10f).dp
    val insetCorner = (7f * scale).coerceIn(4f, 14f).dp
    val insetAvatarSize = (20f * scale).dp
    val avatarSize = (42f * scale).dp
    val buttonSize = (28f * scale).coerceIn(20f, 40f).dp
    val buttonSpacing = (8f * scale).coerceIn(4f, 12f).dp
    val micIconSize = (15f * scale).coerceIn(11f, 21f).dp
    val minIconSize = (16f * scale).coerceIn(12f, 22f).dp
    val labelFontSize = (10f * scale).coerceIn(8.5f, 15f).sp
    val vignetteHorizontalPadding = (7f * scale).coerceIn(5f, 14f).dp
    val vignetteVerticalPadding = (5f * scale).coerceIn(3f, 10f).dp

    Box(
        modifier = Modifier
            .width(tileWidth)
            .height(tileHeight)
            .shadow(10.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.45f))
            .clip(shape)
            .background(Color(0xFF141720))
            .border(borderWidth, borderColor, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleControls()
            },
    ) {
        if (frame != null) {
            Image(
                bitmap = frame,
                contentDescription = shortName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                PartyAvatar(
                    member = member,
                    size = avatarSize,
                )
            }
        }

        // Optional WhatsApp-style self-preview corner inset inside the friend's floating tile
        if (showSelfInset && selfMember != null) {
            val insetShape = RoundedCornerShape(insetCorner)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(insetPadding)
                    .width(insetWidth)
                    .height(insetHeight)
                    .shadow(4.dp, shape = insetShape)
                    .clip(insetShape)
                    .background(Color(0xFF1E2433))
                    .border(0.8.dp, Color.White.copy(alpha = 0.35f), insetShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selfFrame != null) {
                    Image(
                        bitmap = selfFrame,
                        contentDescription = stringResource(Res.string.party_you),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    PartyAvatar(member = selfMember, size = insetAvatarSize)
                }
            }
        }

        // Clean bottom vignette (name + subtle active/speaking indicator) hidden while controls open
        AnimatedVisibility(
            visible = !controlsOpen,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(110)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                        ),
                    )
                    .padding(horizontal = vignetteHorizontalPadding, vertical = vignetteVerticalPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = shortName,
                    color = Color.White,
                    fontSize = labelFontSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (speaking) {
                    MiniVoiceWaveform(modifier = Modifier.padding(start = 4.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF34D399)),
                    )
                }
            }
        }

        // Tap-to-reveal minimal Mic / Minimize controls (auto-hides)
        AnimatedVisibility(
            visible = controlsOpen,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (6f * scale).coerceIn(4f, 12f).dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(buttonSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (voiceSupported) {
                    Box(
                        modifier = Modifier
                            .size(buttonSize)
                            .clip(CircleShape)
                            .background(
                                if (micEnabled) Color.Black.copy(alpha = 0.68f) else Color(0xFFF43F5E),
                            )
                            .border(
                                0.75.dp,
                                if (micEnabled) Color.White.copy(alpha = 0.28f) else Color.Transparent,
                                CircleShape,
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleMic()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = stringResource(
                                if (micEnabled) Res.string.party_mic_mute else Res.string.party_mic_turn_on,
                            ),
                            tint = Color.White,
                            modifier = Modifier.size(micIconSize),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(buttonSize)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onMinimize()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = stringResource(Res.string.party_video_minimize),
                        tint = Color.White,
                        modifier = Modifier.size(minIconSize),
                    )
                }
            }
        }
    }
}

@Composable
private fun CollapsedCallPill(
    member: PartyMember?,
    frame: ImageBitmap?,
    speaking: Boolean,
    label: String,
    onExpand: () -> Unit,
) {
    LiquidGlassCapsule(
        shape = CircleShape,
        onClick = onExpand,
        dragMotionEnabled = false,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (frame != null) {
                Image(
                    bitmap = frame,
                    contentDescription = stringResource(Res.string.party_video_expand),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape),
                )
            } else if (member != null) {
                PartyAvatar(member = member, size = 18.dp)
            }
            if (speaking) {
                MiniVoiceWaveform()
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399)),
                )
            }
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MiniVoiceWaveform(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "partyCallWave")
    val b1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "waveBar1",
    )
    val b2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340), RepeatMode.Reverse),
        label = "waveBar2",
    )
    val b3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "waveBar3",
    )
    Row(
        modifier = modifier.height(10.dp),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(b1, b2, b3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height((10f * frac).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF34D399)),
            )
        }
    }
}

private fun PartyMember.shortDisplayName(): String =
    displayName.trim().substringBefore(' ').ifBlank { displayName.trim() }

private val TILE_WIDTH = 84.dp
private val TILE_HEIGHT = 108.dp
internal const val PARTY_VIDEO_MIN_SCALE = 0.60f
internal const val PARTY_VIDEO_MAX_SCALE = 3.0f
private const val MAX_STAGE_COVERAGE = 0.92f
private const val CONTROLS_AUTO_HIDE_MS = 3_000L
private const val CINEMA_DIM_ALPHA = 0.68f
