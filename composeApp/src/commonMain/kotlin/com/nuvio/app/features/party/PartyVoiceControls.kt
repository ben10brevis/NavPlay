package com.nuvio.app.features.party

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.glass.colorOsFluidDragMotion
import com.nuvio.app.core.ui.nuvio
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.party_cam_off
import nuvio.composeapp.generated.resources.party_cam_on
import nuvio.composeapp.generated.resources.party_cam_permission_needed
import nuvio.composeapp.generated.resources.party_cam_turn_on
import nuvio.composeapp.generated.resources.party_cam_unavailable
import nuvio.composeapp.generated.resources.party_mic_mute
import nuvio.composeapp.generated.resources.party_mic_off
import nuvio.composeapp.generated.resources.party_mic_on
import nuvio.composeapp.generated.resources.party_mic_permission_needed
import nuvio.composeapp.generated.resources.party_mic_turn_on
import nuvio.composeapp.generated.resources.party_video_cinema_fade
import nuvio.composeapp.generated.resources.party_video_show_self
import nuvio.composeapp.generated.resources.party_voice_speaker_off
import nuvio.composeapp.generated.resources.party_voice_speaker_on
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PartyVoiceBar(
    voiceState: PartyVoiceUiState,
    selfMemberId: String?,
    modifier: Modifier = Modifier,
    videoState: PartyVideoUiState = PartyVideoUiState(),
    showVideoOptions: Boolean = false,
) {
    if (!voiceState.supported && !videoState.supported && videoState.remoteCamActiveMemberIds.isEmpty() && !showVideoOptions) return
    val tokens = MaterialTheme.nuvio
    val haptic = LocalHapticFeedback.current
    val selfSpeaking = selfMemberId != null && selfMemberId in voiceState.speakingMemberIds
    val camUnavailableLabel = stringResource(Res.string.party_cam_unavailable)

    LaunchedEffect(voiceState.permissionDenied) {
        if (voiceState.permissionDenied) {
            NuvioToastController.show(getString(Res.string.party_mic_permission_needed))
        }
    }
    LaunchedEffect(videoState.permissionDenied) {
        if (videoState.permissionDenied) {
            NuvioToastController.show(getString(Res.string.party_cam_permission_needed))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.colors.surfaceCard.copy(alpha = 0.78f))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (voiceState.supported) {
                PartyMicPillButton(
                    voiceState = voiceState,
                    speaking = selfSpeaking,
                    compact = false,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Camera toggle button alongside mic & speaker
            val camOn = videoState.camEnabled
            val camBg by animateColorAsState(
                targetValue = when {
                    camOn -> tokens.colors.accent.copy(alpha = 0.24f)
                    else -> tokens.colors.textPrimary.copy(alpha = 0.08f)
                },
                label = "partyCamBg",
            )
            val camTint by animateColorAsState(
                targetValue = when {
                    camOn -> tokens.colors.accentStrong
                    else -> tokens.colors.textPrimary
                },
                label = "partyCamTint",
            )
            val camBorder = if (camOn) tokens.colors.accentStrong.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .alpha(if (videoState.supported) 1f else 0.45f)
                    .colorOsFluidDragMotion(maxOffsetDp = 3f, pressScale = 0.90f, maxTiltDegrees = 1.5f)
                    .clip(CircleShape)
                    .background(camBg)
                    .border(0.8.dp, camBorder, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (videoState.supported) {
                            PartyVideo.toggleCamera()
                        } else {
                            NuvioToastController.show(camUnavailableLabel)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (camOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    contentDescription = stringResource(
                        if (camOn) Res.string.party_cam_off else Res.string.party_cam_turn_on,
                    ),
                    tint = camTint,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (voiceState.supported) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .colorOsFluidDragMotion(maxOffsetDp = 3f, pressScale = 0.90f, maxTiltDegrees = 1.5f)
                        .clip(CircleShape)
                        .background(
                            if (voiceState.speakerEnabled) {
                                tokens.colors.textPrimary.copy(alpha = 0.08f)
                            } else {
                                tokens.colors.danger.copy(alpha = 0.18f)
                            },
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            PartyVoice.toggleSpeaker()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (voiceState.speakerEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = stringResource(
                            if (voiceState.speakerEnabled) Res.string.party_voice_speaker_on else Res.string.party_voice_speaker_off,
                        ),
                        tint = if (voiceState.speakerEnabled) tokens.colors.textPrimary else tokens.colors.danger,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (showVideoOptions) {
            PartyVideoOptionRow(
                label = stringResource(Res.string.party_video_show_self),
                checked = videoState.showSelfOnScreen,
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    PartyVideo.setShowSelfOnScreen(checked)
                },
            )
            PartyVideoOptionRow(
                label = stringResource(Res.string.party_video_cinema_fade),
                checked = videoState.cinemaAutoFade,
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    PartyVideo.setCinemaAutoFade(checked)
                },
            )
        }
    }
}

@Composable
private fun PartyVideoOptionRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .scale(0.76f)
                .height(26.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.colors.onAccent,
                checkedTrackColor = tokens.colors.accent,
                uncheckedThumbColor = tokens.colors.textMuted,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.22f),
            ),
        )
    }
}

@Composable
internal fun PartyMicPillButton(
    voiceState: PartyVoiceUiState,
    speaking: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (!voiceState.supported) return
    val tokens = MaterialTheme.nuvio
    val anim = LocalAnimationTokens.current
    val haptic = LocalHapticFeedback.current
    val micOn = voiceState.micEnabled

    val bg by animateColorAsState(
        targetValue = when {
            micOn && speaking -> tokens.colors.accent
            micOn -> tokens.colors.accent.copy(alpha = 0.24f)
            else -> tokens.colors.textPrimary.copy(alpha = 0.08f)
        },
        animationSpec = anim.fadeTween(baseMs = 160),
        label = "partyMicBg",
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            micOn && speaking -> tokens.colors.onAccent
            micOn -> tokens.colors.accentStrong
            else -> tokens.colors.textPrimary
        },
        animationSpec = anim.fadeTween(baseMs = 160),
        label = "partyMicTint",
    )
    val borderColor = if (micOn) tokens.colors.accentStrong.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)

    if (compact) {
        val pulse = if (micOn && speaking) {
            val transition = rememberInfiniteTransition(label = "micPulseCompact")
            val scale by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1.14f,
                animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
                label = "micPulseScale",
            )
            scale
        } else {
            1f
        }
        Box(
            modifier = modifier
                .size(28.dp)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                }
                .colorOsFluidDragMotion(maxOffsetDp = 3f, pressScale = 0.88f, maxTiltDegrees = 2f)
                .clip(CircleShape)
                .background(bg)
                .border(0.8.dp, borderColor, CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    PartyVoice.toggleMic()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = stringResource(if (micOn) Res.string.party_mic_mute else Res.string.party_mic_turn_on),
                tint = contentTint,
                modifier = Modifier.size(16.dp),
            )
        }
    } else {
        Row(
            modifier = modifier
                .height(36.dp)
                .colorOsFluidDragMotion(maxOffsetDp = 3f, pressScale = 0.96f, maxTiltDegrees = 1f)
                .clip(CircleShape)
                .background(bg)
                .border(BorderStroke(0.85.dp, borderColor), CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    PartyVoice.toggleMic()
                }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = stringResource(if (micOn) Res.string.party_mic_on else Res.string.party_mic_turn_on),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
