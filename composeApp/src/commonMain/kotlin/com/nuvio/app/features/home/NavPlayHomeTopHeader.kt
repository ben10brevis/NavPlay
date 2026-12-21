package com.nuvio.app.features.home
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.OttBrandLogoMark
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileAvatarContent
import com.nuvio.app.features.profiles.ProfileRepository
import kotlin.math.abs

/**
 * Wide / Tablet Home header featuring NavPlay brand emblem, search pill, and swipeable profile switcher.
 */
@Composable
internal fun NavPlayHomeTopHeader(
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
    navTuneSelected: Boolean = false,
    onModeSelected: ((Boolean) -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OttBrandLogoMark(size = 32.dp, cornerRadius = 8.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Nav",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = "Play",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NavPlayOttColors.BrandCyan,
                    letterSpacing = (-0.5).sp,
                )
            }
            if (onModeSelected != null) {
                Spacer(modifier = Modifier.size(6.dp))
                val chipShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), chipShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(false to "Movies", true to "NavTune").forEach { (isTune, label) ->
                        val active = navTuneSelected == isTune
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) Color.Black else Color.White.copy(alpha = 0.8f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) Color.White else Color.Transparent)
                                .liquidTouch { onModeSelected(isTune) }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onSearchClick != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(NavPlayOttColors.Elevated.copy(alpha = 0.85f))
                        .border(0.75.dp, NavPlayOttColors.BorderSubtle, CircleShape)
                        .liquidTouch(onClick = onSearchClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            NavPlayHomeProfilePill()
        }
    }
}

@Composable
private fun NavPlayHomeProfilePill(
    modifier: Modifier = Modifier,
) {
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

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xCC171A24))
            .border(0.8.dp, NavPlayOttColors.BorderSubtle, CircleShape)
            .liquidTouch(enabled = profiles.size > 1, role = Role.Button, onClick = { switchByDelta(1) })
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
            .padding(start = if (profiles.size > 1) 7.dp else 3.dp, end = 3.dp, top = 3.dp, bottom = 3.dp)
            .semantics {
                contentDescription = if (profiles.size > 1) {
                    "Active profile ${activeProfile.name}. Swipe up or down to switch profiles."
                } else {
                    "Active profile ${activeProfile.name}"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (profiles.size > 1) {
            Icon(
                imageVector = Icons.Rounded.UnfoldMore,
                contentDescription = null,
                tint = NavPlayOttColors.TextSecondary,
                modifier = Modifier.size(15.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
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
                        .size(30.dp)
                        .clip(CircleShape),
                )
            }
        }
    }
}

/**
 * JioHotstar-inspired twin-pill mobile Home header using authentic NavPlay branding.
 * Left pill: NavPlay brand tab (active sapphire-violet rim).
 * Right pill: Quick access to Live/Search (real NavPlay destination).
 */
@Composable
internal fun NavPlayMobileHomeHeader(
    modifier: Modifier = Modifier,
    floatingOverHero: Boolean = false,
    scrolled: Boolean = false,
    navTuneSelected: Boolean = false,
    showSubHeader: Boolean = true,
    onModeSelected: ((Boolean) -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onLiveClick: (() -> Unit)? = null,
) {
    val headerBg = if (scrolled) {
        Brush.verticalGradient(
            listOf(
                NavPlayOttColors.Background.copy(alpha = 0.96f),
                NavPlayOttColors.Background.copy(alpha = 0.80f),
                Color.Transparent,
            ),
        )
    } else if (floatingOverHero) {
        Brush.verticalGradient(
            listOf(
                Color(0xBB090D1E),
                Color(0x44090D1E),
                Color.Transparent,
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFF101836),
                NavPlayOttColors.Background,
            ),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(headerBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Twin top pills: NavPlay (Movies/TV) | NavTune (Music)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val pillShape = RoundedCornerShape(14.dp)
            val navPlayBg by animateColorAsState(
                targetValue = if (!navTuneSelected) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f),
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                label = "navplay_pill_bg",
            )
            val navPlayBorder by animateColorAsState(
                targetValue = if (!navTuneSelected) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.12f),
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                label = "navplay_pill_border",
            )
            val navTuneBg by animateColorAsState(
                targetValue = if (navTuneSelected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                label = "navtune_pill_bg",
            )
            val navTuneBorder by animateColorAsState(
                targetValue = if (navTuneSelected) NavPlayOttColors.BrandCyan.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                label = "navtune_pill_border",
            )

            // Left NavPlay brand pill
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(pillShape)
                    .background(navPlayBg)
                    .border(BorderStroke(0.95.dp, navPlayBorder), pillShape)
                    .liquidTouch(enabled = onModeSelected != null) {
                        onModeSelected?.invoke(false)
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OttBrandLogoMark(size = 24.dp, cornerRadius = 6.dp)
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Nav",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.3).sp,
                )
                Text(
                    text = "Play",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NavPlayOttColors.BrandCyan,
                    letterSpacing = (-0.3).sp,
                )
            }

            // Right NavTune pill (replaces LIVE & SPORTS while preserving bottom Live tab)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(pillShape)
                    .background(navTuneBg)
                    .border(BorderStroke(0.95.dp, navTuneBorder), pillShape)
                    .liquidTouch(enabled = onModeSelected != null || (onLiveClick ?: onSearchClick) != null) {
                        if (onModeSelected != null) {
                            onModeSelected(true)
                        } else {
                            (onLiveClick ?: onSearchClick)?.invoke()
                        }
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "NavTune Music",
                    tint = NavPlayOttColors.BrandCyan,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(7.dp))
                Text(
                    text = "NavTune",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.2.sp,
                )
            }
        }

        // "For You" sub-header row matching t_19s.png
        if (!scrolled && showSubHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "For You",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = (-0.2).sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onSearchClick != null) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .liquidTouch(onClick = onSearchClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    NavPlayHomeProfilePill()
                }
            }
        }
    }
}
