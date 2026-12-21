package com.nuvio.app.features.navtune

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import kotlin.math.abs

/**
 * Persistent Liquid Glass mini-player visible across NavPlay & NavTune whenever a song is loaded
 * and not dismissed by the user. Features ColorOS 17 lock-screen style spring physics, page-flip
 * track transitions, horizontal swipe-to-skip, and live equalizer/progress indicators.
 */
@Composable
internal fun NavTuneMiniPlayer(
    modifier: Modifier = Modifier,
) {
    val playerState by NavTuneRepository.playerState.collectAsStateWithLifecycle()
    val dismissed by NavTuneRepository.miniPlayerDismissed.collectAsStateWithLifecycle()
    val fullOpen by NavTuneRepository.fullPlayerOpen.collectAsStateWithLifecycle()

    val song = playerState.currentSong
    val visible = song != null && !dismissed && !fullOpen

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
            initialOffsetY = { it },
        ) + scaleIn(
            initialScale = 0.90f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
        ) + fadeIn(animationSpec = tween(220)),
        exit = slideOutVertically(
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 380f),
            targetOffsetY = { it },
        ) + scaleOut(
            targetScale = 0.92f,
            animationSpec = tween(180),
        ) + fadeOut(animationSpec = tween(180)),
    ) {
        if (song == null) return@AnimatedVisibility
        val shape = RoundedCornerShape(22.dp)

        val accent = remember(song.id) {
            val palette = listOf(
                Color(0xFF38BDF8),
                Color(0xFFA78BFA),
                Color(0xFF22D3EE),
                Color(0xFFF472B6),
                Color(0xFF34D399),
            )
            palette[(song.id.hashCode().let { if (it < 0) -it else it }) % palette.size]
        }

        var dragOffsetX by remember { mutableFloatStateOf(0f) }
        var isPressed by remember { mutableStateOf(false) }

        val animatedDragX by animateFloatAsState(
            targetValue = dragOffsetX,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
            label = "miniDragX",
        )
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.965f else 1f,
            animationSpec = spring(dampingRatio = 0.58f, stiffness = 520f),
            label = "miniPressScale",
        )
        val artPulse by animateFloatAsState(
            targetValue = if (playerState.isPlaying) 1.03f else 0.97f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 260f),
            label = "miniArtPulse",
        )

        val progress = if (playerState.durationMs > 0L) {
            (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .graphicsLayer {
                    translationX = animatedDragX
                    rotationZ = (animatedDragX / 48f).coerceIn(-4f, 4f)
                    scaleX = pressScale
                    scaleY = pressScale
                    alpha = (1f - (abs(animatedDragX) / 600f)).coerceIn(0.65f, 1f)
                }
                .clip(shape)
                .background(Color(0xEB101420))
                .border(
                    width = 0.9.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            accent.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.12f),
                        ),
                    ),
                    shape = shape,
                )
                .pointerInput(song.id) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            tryAwaitRelease()
                            isPressed = false
                        },
                        onTap = { NavTuneRepository.openFullPlayer() },
                    )
                }
                .pointerInput(song.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragOffsetX < -110f -> NavTuneRepository.skipNext()
                                dragOffsetX > 110f -> NavTuneRepository.skipPrevious()
                            }
                            dragOffsetX = 0f
                        },
                        onDragCancel = { dragOffsetX = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-220f, 220f)
                        },
                    )
                },
        ) {
            // Subtle blurred ambient artwork tint inside the floating glass pill
            if (!song.artworkUrl.isNullOrBlank()) {
                NavTuneBlurredBackdrop(
                    artworkUrl = song.artworkUrl,
                    blurRadiusDp = 32,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = 0.30f },
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Page-type animated transition on track change
                    AnimatedContent(
                        targetState = song,
                        modifier = Modifier.weight(1f),
                        transitionSpec = {
                            (slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                                initialOffsetX = { it / 3 },
                            ) + scaleIn(initialScale = 0.94f) + fadeIn(tween(220)))
                                .togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        targetOffsetX = { -it / 3 },
                                    ) + scaleOut(targetScale = 0.94f) + fadeOut(tween(180)),
                                )
                        },
                        label = "miniPlayerPageTransition",
                    ) { current ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .graphicsLayer {
                                        scaleX = artPulse
                                        scaleY = artPulse
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NavPlayOttColors.BackgroundSecondary)
                                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!current.artworkUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = current.artworkUrl,
                                        contentDescription = current.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = NavPlayOttColors.BrandCyan,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = current.title,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (playerState.isPlaying) {
                                        MiniEqIndicator(color = accent)
                                    }
                                }
                                Text(
                                    text = current.artist,
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = { NavTuneRepository.togglePlayPause() },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Icon(
                                    imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { NavTuneRepository.skipNext() },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                        }
                        IconButton(
                            onClick = { NavTuneRepository.dismissMiniPlayer() },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss mini-player",
                                tint = NavPlayOttColors.TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                // Thin live progress hairline at bottom of the floating card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(accent.copy(alpha = 0.85f), Color.White),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniEqIndicator(color: Color) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3",
    )
    Row(
        modifier = Modifier.height(10.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color),
            )
        }
    }
}
