package com.nuvio.app.features.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.glass.GlassMaterialMode
import com.nuvio.app.core.ui.glass.LocalNavPlayHazeState
import com.nuvio.app.core.ui.glass.TrueLiquidGlassSurface
import com.nuvio.app.core.ui.glass.colorOsFluidDragMotion
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileAvatarContent
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.settings.AppBrandWordmark
import kotlin.math.abs

/**
 * Top Home bar displaying the startup-style NavPlay logo + wordmark on the left
 * and a translucent depth-effect pill with the active profile avatar on the right.
 * Swiping up or down on the profile pill cycles through profiles.
 */
@Composable
internal fun NavPlayHomeTopHeader(
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppBrandWordmark(
            modifier = Modifier.height(34.dp),
            contentDescription = "NavPlay",
        )

        NavPlayHomeProfilePill()
    }
}

@Composable
private fun NavPlayHomeProfilePill(
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val profileState by ProfileRepository.state.collectAsStateWithLifecycle()
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    val activeProfile = profileState.activeProfile ?: profileState.profiles.firstOrNull() ?: return
    val profiles = profileState.profiles
    val haptic = LocalHapticFeedback.current
    var lastDirection by remember { mutableIntStateOf(1) }

    fun switchByDelta(delta: Int) {
        if (profiles.size <= 1) return
        val currentIdx = profiles.indexOfFirst { it.profileIndex == activeProfile.profileIndex }
            .takeIf { it >= 0 } ?: 0
        val nextIdx = (currentIdx + delta + profiles.size) % profiles.size
        val nextProfile = profiles[nextIdx]
        if (nextProfile.profileIndex != activeProfile.profileIndex) {
            lastDirection = if (delta >= 0) 1 else -1
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            ProfileRepository.selectProfile(nextProfile.profileIndex)
        }
    }

    val pillShape = RoundedCornerShape(50)
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && !appearance.reduceTransparency
    val hazeState = LocalNavPlayHazeState.current
    val glassBrush = remember(tokens.colors.surfaceElevated, tokens.colors.surface) {
        Brush.verticalGradient(
            colors = listOf(
                tokens.colors.surfaceElevated.copy(alpha = 0.72f),
                tokens.colors.surface.copy(alpha = 0.42f),
            ),
        )
    }
    val rimBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.38f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .graphicsLayer {
                shadowElevation = 14f
                shape = pillShape
                clip = false
            }
            .colorOsFluidDragMotion(maxOffsetDp = 5f, pressScale = 0.94f, maxTiltDegrees = 2f)
            .clip(pillShape)
            .then(
                if (!useGlass) {
                    Modifier
                        .background(glassBrush)
                        .border(width = 1.dp, brush = rimBrush, shape = pillShape)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = profiles.size > 1,
                role = Role.Button,
                onClick = { switchByDelta(1) },
            )
            .pointerInput(profiles, activeProfile.profileIndex) {
                var totalDrag = 0f
                var switchedInGesture = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDrag = 0f
                        switchedInGesture = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                        if (!switchedInGesture && abs(totalDrag) >= 24f) {
                            switchedInGesture = true
                            switchByDelta(if (totalDrag < 0f) 1 else -1)
                        }
                    },
                )
            }
            .semantics {
                contentDescription = if (profiles.size > 1) {
                    "Active profile ${activeProfile.name}. Swipe up or down to switch profiles."
                } else {
                    "Active profile ${activeProfile.name}"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (useGlass) {
            TrueLiquidGlassSurface(
                modifier = Modifier.matchParentSize(),
                shape = pillShape,
                hazeState = hazeState,
                tintAlpha = 0.42f,
                glowStrength = 1.0f,
                material = GlassMaterialMode.CLEAR,
            )
        }
        Row(
            modifier = Modifier
                .padding(start = if (profiles.size > 1) 8.dp else 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (profiles.size > 1) {
                Icon(
                    imageVector = Icons.Rounded.UnfoldMore,
                    contentDescription = null,
                    tint = tokens.colors.textSecondary.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = activeProfile,
                    transitionSpec = {
                        (slideInVertically(tween(220)) { height -> lastDirection * height } + fadeIn(tween(180)))
                            .togetherWith(
                                slideOutVertically(tween(220)) { height -> -lastDirection * height } + fadeOut(tween(160)),
                            )
                    },
                    label = "HomeHeaderProfileSwipe",
                ) { targetProfile ->
                    ProfileAvatarContent(
                        profile = targetProfile,
                        avatars = avatars,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape),
                    )
                }
            }
        }
    }
}


/**
 * Compact NavPlay-only mobile header matching the stacked-poster home layout.
 * It intentionally contains one brand mark only; profile switching remains
 * available from the existing Profile destination.
 */
@Composable
internal fun NavPlayMobileHomeHeader(
    modifier: Modifier = Modifier,
    floatingOverHero: Boolean = false,
    scrolled: Boolean = false,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val headerModifier = if (floatingOverHero) {
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = if (scrolled) {
                        listOf(
                            bgColor.copy(alpha = 0.92f),
                            bgColor.copy(alpha = 0.72f),
                            Color.Transparent,
                        )
                    } else {
                        listOf(
                            bgColor.copy(alpha = 0.56f),
                            bgColor.copy(alpha = 0.22f),
                            Color.Transparent,
                        )
                    },
                ),
            )
    } else {
        modifier.fillMaxWidth()
    }
    androidx.compose.foundation.layout.Column(
        modifier = headerModifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 20.dp, vertical = if (floatingOverHero) 8.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (floatingOverHero) 0.dp else 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppBrandWordmark(
                modifier = Modifier.height(34.dp),
                contentDescription = "NavPlay",
            )
            NavPlayHomeProfilePill()
        }
        if (!floatingOverHero) {
            Text(
                text = "For You",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
        }
    }
}
