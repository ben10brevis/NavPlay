package com.nuvio.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.OttBrandLogoMark
import com.nuvio.app.features.profiles.NuvioProfile
import com.nuvio.app.features.profiles.ProfileBackgroundBackdrop
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.app_brand_name
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LaunchScreen(
    profile: NuvioProfile?,
    backdropVisible: Boolean,
    showProfiles: Boolean,
    onLoadingShown: () -> Unit,
    modifier: Modifier = Modifier,
    profiles: @Composable () -> Unit,
) {
    val contentTransition = updateTransition(showProfiles, label = "launch_screen")
    val currentOnLoadingShown by rememberUpdatedState(onLoadingShown)
    LaunchedEffect(contentTransition.currentState, contentTransition.isRunning) {
        if (!contentTransition.currentState && !contentTransition.isRunning) {
            withFrameNanos { }
            currentOnLoadingShown()
        }
    }
    Box(modifier = modifier.background(NavPlayOttColors.Background)) {
        AnimatedVisibility(
            visible = backdropVisible,
            enter = fadeIn(tween(NuvioTokens.Motion.cinematicMillis)),
            exit = fadeOut(tween(NuvioTokens.Motion.slowMillis)),
            modifier = Modifier.fillMaxSize(),
        ) {
            ProfileBackgroundBackdrop(
                profile = profile,
                modifier = Modifier.fillMaxSize(),
            )
        }
        contentTransition.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                fadeIn(tween(NuvioTokens.Motion.slowMillis))
                    .togetherWith(fadeOut(tween(NuvioTokens.Motion.fastMillis)))
            },
        ) { profilesVisible ->
            if (profilesVisible) {
                profiles()
            } else {
                LoadingContent()
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    val anim = LocalAnimationTokens.current
    val indicatorState = remember { MutableTransitionState(false).apply { targetState = true } }
    val logoScale = remember { Animatable(if (anim.isMotionActive) 0.86f else 1f) }
    val logoAlpha = remember { Animatable(if (anim.isMotionActive) 0f else 1f) }
    LaunchedEffect(anim.isMotionActive) {
        if (!anim.isMotionActive) {
            logoScale.snapTo(1f)
            logoAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        logoAlpha.animateTo(1f, anim.fadeTween(baseMs = 260))
    }
    LaunchedEffect(anim.isMotionActive) {
        if (!anim.isMotionActive) return@LaunchedEffect
        logoScale.animateTo(1f, anim.iosBouncySpring())
    }
    // JioHotstar-inspired cinematic gradient splash using NavPlay's sapphire-indigo-violet identity
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF0A4DFF),
                        0.45f to Color(0xFF2837D8),
                        0.82f to Color(0xFF4F24B8),
                        1.0f to Color(0xFF190F3B),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NavPlayOttColors.BrandCyan.copy(alpha = 0.34f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                    radius = size.minDimension * 0.62f,
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF7C3AED).copy(alpha = 0.32f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.72f),
                    radius = size.minDimension * 0.75f,
                ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.graphicsLayer {
                scaleX = logoScale.value
                scaleY = logoScale.value
                alpha = logoAlpha.value
            },
        ) {
            OttBrandLogoMark(
                size = 96.dp,
                cornerRadius = 24.dp,
            )
            val brandName = stringResource(Res.string.app_brand_name)
            if (brandName == "NavPlay") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Nav",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = (-1.0).sp,
                    )
                    Text(
                        text = "Play",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NavPlayOttColors.BrandCyan,
                        letterSpacing = (-1.0).sp,
                    )
                }
            } else {
                Text(
                    text = brandName,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-1.0).sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            AnimatedVisibility(
                visibleState = indicatorState,
                enter = fadeIn(
                    tween(
                        durationMillis = anim.scaleMillis(240),
                        delayMillis = anim.scaleMillis(120),
                    ),
                ) + scaleIn(anim.iosSpring(), initialScale = 0.84f),
            ) {
                NuvioLoadingIndicator(
                    color = Color.White,
                    size = 28.dp,
                )
            }
        }
    }
}
