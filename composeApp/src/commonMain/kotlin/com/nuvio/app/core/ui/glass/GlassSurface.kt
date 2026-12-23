package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.Alignment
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
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.isDesktopPlatform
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
    useBackdropBlur: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val appearance = com.nuvio.app.core.ui.appearance.LocalAppearanceSettings.current
    val liveBlurEverywhere = appearance.liveBlurEverywhereEnabled
    val canBlur = !isDesktopPlatform &&
        (useBackdropBlur || liveBlurEverywhere) &&
        style.enabled &&
        !style.reduceTransparency &&
        hazeState != null &&
        style.blurRadius > 0.dp
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val effectiveAlpha = when {
        !style.enabled || style.reduceTransparency -> if (isDark) 0.92f else 0.96f
        canBlur -> (tintAlpha * 0.68f).coerceIn(0.06f, 0.62f)
        !isDark -> tintAlpha.coerceIn(0.18f, 0.78f)
        else -> tintAlpha.coerceIn(0.06f, 0.62f)
    }

    val surfaceBrush = remember(tintColor, effectiveAlpha, style.enabled, style.glassStrength) {
        if (!style.enabled) {
            Brush.verticalGradient(listOf(tintColor.copy(alpha = effectiveAlpha), tintColor.copy(alpha = effectiveAlpha)))
        } else {
            val topTint = tintColor.copy(alpha = (effectiveAlpha * 0.92f).coerceAtLeast(0.05f))
            val bottomShift = (0.04f + 0.06f * style.glassStrength).coerceAtMost(0.12f)
            val bottomTint = tintColor.copy(alpha = (effectiveAlpha + bottomShift).coerceAtMost(0.92f))
            Brush.verticalGradient(listOf(topTint, bottomTint))
        }
    }

    val blurModifier = if ((useBackdropBlur || liveBlurEverywhere) && canBlur) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = tintColor,
                tints = listOf(HazeTint(tintColor.copy(alpha = (effectiveAlpha * 0.45f).coerceIn(0f, 0.4f)))),
                blurRadius = style.blurRadius.coerceAtMost(22.dp),
                noiseFactor = if (style.subtleNoiseTexture) 0.04f else 0f,
            ),
        )
    } else {
        Modifier
    }

    val tokens = MaterialTheme.nuvio
    val borderBrush = if (style.enabled) {
        style.borderGradient
    } else {
        Brush.verticalGradient(listOf(tokens.colors.borderSubtle, tokens.colors.borderSubtle))
    }

    // Use the Android optical renderer for surfaces that explicitly opt into a
    // backdrop. Optical refraction is independent from blur: a 0.dp blur still
    // keeps the source crisp while the AGSL lens applies distortion and rim light.
    val useOpticalGlass = !isDesktopPlatform &&
        useBackdropBlur &&
        style.enabled &&
        !style.reduceTransparency &&
        style.settings.dynamicEffectsEnabled &&
        tintColor == style.backgroundTint &&
        hazeState != null

    val resolvedElevation = if (style.enabled && !style.reduceTransparency) elevation else 0.dp
    Box(
        modifier = modifier
            .then(
                if (resolvedElevation > 0.dp) {
                    Modifier.shadow(elevation = resolvedElevation, shape = shape, clip = false)
                } else {
                    Modifier
                },
            )
            .clip(shape),
        contentAlignment = contentAlignment,
    ) {
        if (useOpticalGlass) {
            TrueLiquidGlassSurface(
                modifier = Modifier.matchParentSize(),
                shape = shape,
                hazeState = hazeState,
                tintAlpha = effectiveAlpha,
                // GlassBarSurface applies the configured edgeGlow internally; pass 1f
                // here to avoid unintentionally squaring the user's glow setting.
                glowStrength = 1f,
                cornerRadius = style.cornerRadius,
                material = GlassMaterialMode.CLEAR,
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(blurModifier)
                    .background(surfaceBrush)
                    .drawWithCache {
                        val topSheenAlpha = if (style.enabled && style.specularLighting) {
                            (style.innerHighlight.alpha * (0.45f + 0.55f * style.reflectionIntensity) * (0.65f + 0.45f * style.refraction)).coerceIn(0f, 0.42f)
                        } else {
                            0f
                        }
                        val specularBrush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = topSheenAlpha),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = size.height * (0.28f + 0.16f * style.glassStrength),
                        )
                        // Subtle reflection only when specularLighting is explicitly enabled.
                        val causticAlpha = if (style.enabled && style.specularLighting && style.refraction > 0.05f) {
                            (0.08f * style.refraction * style.glassStrength * (0.35f + 0.65f * style.reflectionIntensity)).coerceIn(0f, 0.12f)
                        } else {
                            0f
                        }
                        val causticBrush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = causticAlpha),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.24f, size.height * 0.92f),
                            radius = (size.maxDimension * 0.65f).coerceAtLeast(1f),
                        )
                        onDrawBehind {
                            if (topSheenAlpha > 0f) drawRect(brush = specularBrush)
                            if (causticAlpha > 0f) drawRect(brush = causticBrush)
                        }
                    }
                    .then(
                        if (style.borderWidth > 0.dp) {
                            Modifier.border(
                                BorderStroke(style.borderWidth, borderBrush),
                                shape = shape,
                            )
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        Box(
            modifier = Modifier.padding(contentPadding),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    style: GlassStyle = LocalGlassStyle.current,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    shape: Shape = RoundedCornerShape(style.cornerRadius),
    useBackdropBlur: Boolean = true,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val anim = LocalAnimationTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val motionScale = 1f - ((1f - anim.pressScale) * (0.35f + 0.65f * style.animationIntensity))
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) motionScale else 1f,
        animationSpec = anim.pressSpring(),
        label = "glassCardScale",
    )

    val clickModifier = if (onClick != null) {
        Modifier.liquidTouch(
            enabled = enabled,
            accent = LiquidTokens.Colors.AccentCyan,
            secondaryAccent = LiquidTokens.Colors.AccentViolet,
            interactionSource = interactionSource,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    // Backdrop sampling is needed for optical refraction even when the user's
    // blur radius is 0.dp. The blur preference only controls actual blur amount.
    val effectiveHaze = if (isDesktopPlatform || !useBackdropBlur) null else hazeState
    GlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(clickModifier),
        style = style,
        hazeState = effectiveHaze,
        useBackdropBlur = useBackdropBlur && effectiveHaze != null,
        shape = shape,
        elevation = 0.dp,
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
        // Settings groups use the same clear optical glass path by default;
        // liveBlurEverywhereEnabled remains a blur preference, not a refraction switch.
        val glassHaze = if (style.enabled && style.settings.dynamicEffectsEnabled) {
            LocalNavPlayHazeState.current
        } else {
            null
        }
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = style,
            hazeState = glassHaze,
            useBackdropBlur = glassHaze != null,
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
