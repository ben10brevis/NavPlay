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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import nuvio.composeapp.generated.resources.party_mic_mute
import nuvio.composeapp.generated.resources.party_mic_off
import nuvio.composeapp.generated.resources.party_mic_on
import nuvio.composeapp.generated.resources.party_mic_permission_needed
import nuvio.composeapp.generated.resources.party_mic_turn_on
import nuvio.composeapp.generated.resources.party_voice_speaker_off
import nuvio.composeapp.generated.resources.party_voice_speaker_on
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PartyVoiceBar(
    voiceState: PartyVoiceUiState,
    selfMemberId: String?,
    modifier: Modifier = Modifier,
) {
    if (!voiceState.supported) return
    val tokens = MaterialTheme.nuvio
    val haptic = LocalHapticFeedback.current
    val selfSpeaking = selfMemberId != null && selfMemberId in voiceState.speakingMemberIds

    LaunchedEffect(voiceState.permissionDenied) {
        if (voiceState.permissionDenied) {
            NuvioToastController.show(getString(Res.string.party_mic_permission_needed))
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.colors.surfaceCard.copy(alpha = 0.78f))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartyMicPillButton(
            voiceState = voiceState,
            speaking = selfSpeaking,
            compact = false,
            modifier = Modifier.weight(1f),
        )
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
