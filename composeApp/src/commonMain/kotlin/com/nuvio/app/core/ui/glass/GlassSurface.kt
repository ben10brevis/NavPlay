package com.nuvio.app.core.ui.glass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.nuvio
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    style: GlassStyle = LocalGlassStyle.current,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    shape: Shape = RoundedCornerShape(style.cornerRadius),
    tintColor: Color = style.backgroundTint,
    tintAlpha: Float = style.tintOpacity,
    elevation: Dp = style.shadowElevation,
    useBackdropBlur: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val canBlur = useBackdropBlur &&
        style.enabled &&
        !style.reduceTransparency &&
        hazeState != null &&
        style.blurRadius > 0.dp
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val effectiveAlpha = if (canBlur) {
        (tintAlpha * 0.78f).coerceIn(0.18f, 0.85f)
    } else {
        tintAlpha
    }

    val surfaceBrush = remember(tintColor, effectiveAlpha, isDark, style.specularLighting) {
        val topTint = if (style.specularLighting) {
            tintColor.copy(alpha = effectiveAlpha)
        } else {
            tintColor.copy(alpha = effectiveAlpha)
        }
        val bottomTint = tintColor.copy(alpha = (effectiveAlpha + 0.08f).coerceAtMost(0.96f))
        Brush.verticalGradient(listOf(topTint, bottomTint))
    }

    val blurModifier = if (canBlur) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = tintColor,
                tints = listOf(HazeTint(tintColor.copy(alpha = effectiveAlpha * 0.55f))),
                blurRadius = style.blurRadius,
                noiseFactor = if (style.subtleNoiseTexture) 0.035f else 0f,
            ),
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.55f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .then(blurModifier)
            .background(surfaceBrush)
            .drawWithCache {
                val specularBrush = Brush.verticalGradient(
                    colors = listOf(
                        style.innerHighlight,
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.42f,
                )
                onDrawBehind {
                    if (style.specularLighting && !style.reduceTransparency) {
                        drawRect(brush = specularBrush)
                    }
                    if (style.subtleNoiseTexture && !canBlur) {
                        // Lightweight deterministic micro-stipple sheen when Haze is inactive
                        val step = 18.dp.toPx().coerceAtLeast(12f)
                        var x = step * 0.5f
                        while (x < size.width) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.015f),
                                radius = 1f,
                                center = Offset(x, (x * 0.37f) % size.height.coerceAtLeast(1f)),
                            )
                            x += step
                        }
                    }
                }
            }
            .then(
                if (style.borderWidth > 0.dp) {
                    Modifier.border(
                        BorderStroke(style.borderWidth, style.borderGradient),
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            )
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    style: GlassStyle = LocalGlassStyle.current,
    hazeState: HazeState? = null,
    shape: Shape = RoundedCornerShape(style.cornerRadius),
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val anim = LocalAnimationTokens.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) anim.pressScale else 1f,
        animationSpec = anim.pressSpring(),
        label = "glassCardScale",
    )

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (anim.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        )
    } else {
        Modifier
    }

    GlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(clickModifier),
        style = style,
        hazeState = hazeState,
        useBackdropBlur = hazeState != null,
        shape = shape,
        elevation = if (hazeState != null) style.shadowElevation else 4.dp,
        contentPadding = contentPadding,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
fun GlassSettingsGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    style: GlassStyle = LocalGlassStyle.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.colors.accentStrong,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = style,
            hazeState = null,
            useBackdropBlur = false,
            elevation = 4.dp,
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}
