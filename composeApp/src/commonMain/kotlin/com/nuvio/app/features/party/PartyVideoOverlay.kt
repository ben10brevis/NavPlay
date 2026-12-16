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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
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
import kotlin.math.roundToInt

/**
 * Clean, WhatsApp-style floating PiP video call overlay on the media player stage.
 * Supports manual dragging anywhere inside safe bounds, cinema auto-fade, minimize to
 * a compact glass call pill, and tap-to-reveal minimal Mic / Minimize controls.
 */
@Composable
internal fun PartyVideoCallOverlay(
    controlsVisible: Boolean,
    horizontalSafePadding: Dp,
    visible: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val partyState by PartyRepository.state.collectAsStateWithLifecycle()
    val voiceState by PartyVoice.state.collectAsStateWithLifecycle()
    val videoState by PartyVideo.state.collectAsStateWithLifecycle()

    val party = partyState.party ?: return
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
    var isDragging by remember { mutableStateOf(false) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var tileSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(callControlsOpen, controlsActivityTick) {
        if (!callControlsOpen) return@LaunchedEffect
        delay(CONTROLS_AUTO_HIDE_MS)
        callControlsOpen = false
    }

    if (!shouldDisplay) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeInsets = WindowInsets.safeContent
    val safeLeftPx = with(density) { safeInsets.getLeft(density, layoutDirection).toFloat() + horizontalSafePadding.toPx() + 10.dp.toPx() }
    val safeRightPx = with(density) { safeInsets.getRight(density, layoutDirection).toFloat() + horizontalSafePadding.toPx() + 12.dp.toPx() }
    val safeTopPx = with(density) { safeInsets.getTop(density).toFloat() + 10.dp.toPx() }
    val safeBottomPx = with(density) { safeInsets.getBottom(density).toFloat() + 12.dp.toPx() }
    val hudTopOffsetPx = with(density) {
        safeInsets.getTop(density).toFloat() + if (controlsVisible) 66.dp.toPx() else 12.dp.toPx()
    }
    val animatedDefaultTopPx by animateFloatAsState(
        targetValue = hudTopOffsetPx,
        animationSpec = tween(200),
        label = "partyCallDefaultTop",
    )

    fun clampOffset(raw: Offset): Offset {
        if (stageSize.width <= 0 || stageSize.height <= 0 || tileSize.width <= 0 || tileSize.height <= 0) {
            return raw
        }
        val minX = safeLeftPx
        val maxX = (stageSize.width - tileSize.width - safeRightPx).coerceAtLeast(minX)
        val minY = safeTopPx
        val maxY = (stageSize.height - tileSize.height - safeBottomPx).coerceAtLeast(minY)
        return Offset(
            x = raw.x.coerceIn(minX, maxX),
            y = raw.y.coerceIn(minY, maxY),
        )
    }

    LaunchedEffect(stageSize, tileSize) {
        userOffset?.let { current ->
            val clamped = clampOffset(current)
            if (clamped != current) userOffset = clamped
        }
    }

    val defaultX = if (stageSize.width > 0 && tileSize.width > 0) {
        (stageSize.width - tileSize.width - safeRightPx).coerceAtLeast(safeLeftPx)
    } else {
        0f
    }
    val currentPos = userOffset?.let(::clampOffset) ?: Offset(defaultX, animatedDefaultTopPx)

    val cinemaAlpha by animateFloatAsState(
        targetValue = if (!controlsVisible && videoState.cinemaAutoFade && !isDragging && !callControlsOpen) {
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
                    .pointerInput(party.id, stageSize, tileSize) {
                        detectDragGestures(
                            onDragStart = {
                                isDragging = true
                                if (userOffset == null) {
                                    userOffset = Offset(defaultX, animatedDefaultTopPx)
                                }
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val base = userOffset ?: Offset(defaultX, animatedDefaultTopPx)
                                userOffset = clampOffset(base + dragAmount)
                            },
                        )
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
                        onToggleControls = {
                            callControlsOpen = !callControlsOpen
                            if (callControlsOpen) controlsActivityTick += 1
                        },
                        onToggleMic = {
                            controlsActivityTick += 1
                            PartyVoice.toggleMic()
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
    onToggleControls: () -> Unit,
    onToggleMic: () -> Unit,
    onMinimize: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    val borderWidth = if (speaking) 1.8.dp else 0.85.dp
    val borderColor = if (speaking) tokens.colors.accentStrong else Color.White.copy(alpha = 0.20f)
    val shortName = if (isSelfMain) stringResource(Res.string.party_you) else member.shortDisplayName()

    Box(
        modifier = Modifier
            .width(TILE_WIDTH)
            .height(TILE_HEIGHT)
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
                    size = 42.dp,
                )
            }
        }

        // Optional WhatsApp-style self-preview corner inset inside the friend's floating tile
        if (showSelfInset && selfMember != null) {
            val insetShape = RoundedCornerShape(7.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .width(26.dp)
                    .height(34.dp)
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
                    PartyAvatar(member = selfMember, size = 20.dp)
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
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = shortName,
                    color = Color.White,
                    fontSize = 10.sp,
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
                .padding(bottom = 6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (voiceSupported) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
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
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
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
                        modifier = Modifier.size(16.dp),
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
private const val CONTROLS_AUTO_HIDE_MS = 3_000L
private const val CINEMA_DIM_ALPHA = 0.68f
