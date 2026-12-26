package com.nuvio.app.core.ui.ott
import com.nuvio.app.core.ui.glass.liquidFieldFocusRing
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.settings.AppIconOption
import com.nuvio.app.features.settings.AppIconRepository
import com.nuvio.app.features.settings.previewResource
import androidx.compose.foundation.Image
import com.nuvio.app.core.ui.glass.LiquidGlassPhysics
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.liquidGlassInteractive
import org.jetbrains.compose.resources.painterResource

/**
 * Clean NavPlay brand emblem rendered from the active official app icon resource.
 */
@Composable
fun OttBrandLogoMark(
    size: Dp = 28.dp,
    cornerRadius: Dp = size * 0.24f,
    modifier: Modifier = Modifier,
) {
    val iconState by remember {
        AppIconRepository.ensureLoaded()
        AppIconRepository.state
    }.collectAsStateWithLifecycle()
    val res = iconState.selected.previewResource
    Image(
        painter = painterResource(res),
        contentDescription = "NavPlay",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
    )
}

/**
 * Subtle, non-distracting NavPlay brand watermark for hero banners, detail backdrops, and splash headers.
 */
@Composable
fun OttBrandWatermark(
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    iconSize: Dp = 16.dp,
    alpha: Float = 0.56f,
) {
    Row(
        modifier = modifier
            .alpha(alpha)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.34f))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        OttBrandLogoMark(size = iconSize, cornerRadius = 4.dp)
        if (showLabel) {
            Text(
                text = "NavPlay",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 0.3.sp,
                maxLines = 1,
            )
        }
    }
}

/**
 * Cosmic dark indigo-navy radial header wash inspired by the reference My Space screen,
 * fading seamlessly into the deep #08090D OTT canvas.
 */
@Composable
fun OttCosmicHeaderWash(
    height: Dp = 280.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        // Base deep cosmic wash
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF131D47),
                    0.35f to Color(0xFF0E132B),
                    0.75f to Color(0xFF090B12),
                    1.0f to Color.Transparent,
                ),
            ),
        )
        // Subtle blue & violet atmospheric glows
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NavPlayOttColors.BrandBlue.copy(alpha = 0.22f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.25f, size.height * 0.15f),
                radius = size.width * 0.72f,
            ),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NavPlayOttColors.BrandViolet.copy(alpha = 0.20f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.20f),
                radius = size.width * 0.60f,
            ),
        )
        // Micro starfield sparkles matching cosmic OTT mood
        val stars = listOf(
            0.09f to 0.14f, 0.22f to 0.08f, 0.38f to 0.22f, 0.51f to 0.11f,
            0.66f to 0.19f, 0.78f to 0.07f, 0.90f to 0.16f, 0.16f to 0.34f,
            0.44f to 0.39f, 0.72f to 0.33f, 0.88f to 0.38f, 0.31f to 0.49f,
        )
        stars.forEachIndexed { idx, (fx, fy) ->
            drawCircle(
                color = Color.White.copy(alpha = if (idx % 3 == 0) 0.28f else 0.14f),
                radius = if (idx % 4 == 0) 1.8f else 1.2f,
                center = Offset(size.width * fx, size.height * fy),
            )
        }
    }
}

/**
 * Signature curved glowing bottom navigation backdrop.
 * Draws the dark arched top lip with a luminous NavPlay sapphire-cyan radial glow halo
 * that smoothly tracks beneath the active tab index.
 */
@Composable
fun OttBottomNavCurveBackdrop(
    activeFraction: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val archDrop = 10.dp.toPx().coerceAtMost(h * 0.20f)
        val clampedFraction = activeFraction.coerceIn(0.06f, 0.94f)
        val glowCenterX = w * clampedFraction

        // Solid dark arched body
        val curvePath = Path().apply {
            moveTo(0f, archDrop)
            quadraticTo(w * 0.5f, 0f, w, archDrop)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(path = curvePath, color = NavPlayOttColors.NavBarBackground)

        // Subtle upward ambient haze beneath the active tab
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NavPlayOttColors.BrandBlue.copy(alpha = 0.26f),
                    NavPlayOttColors.BrandCyan.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(glowCenterX, archDrop * 0.5f + 6.dp.toPx()),
                radius = (w * 0.24f).coerceAtLeast(60f),
            ),
            center = Offset(glowCenterX, archDrop * 0.5f + 6.dp.toPx()),
            radius = (w * 0.24f).coerceAtLeast(60f),
        )

        // Faint full-width curved top border
        val edgeStrokePath = Path().apply {
            moveTo(0f, archDrop)
            quadraticTo(w * 0.5f, 0f, w, archDrop)
        }
        drawPath(
            path = edgeStrokePath,
            color = Color.White.copy(alpha = 0.09f),
            style = Stroke(width = 1.dp.toPx()),
        )

        // Luminous sapphire-cyan highlight arc concentrated beneath the active tab
        val highlightBrush = Brush.horizontalGradient(
            colorStops = arrayOf(
                (clampedFraction - 0.30f).coerceIn(0f, 1f) to Color.Transparent,
                (clampedFraction - 0.14f).coerceIn(0f, 1f) to NavPlayOttColors.BrandBlue.copy(alpha = 0.72f),
                clampedFraction to NavPlayOttColors.BrandCyan,
                (clampedFraction + 0.14f).coerceIn(0f, 1f) to NavPlayOttColors.BrandViolet.copy(alpha = 0.72f),
                (clampedFraction + 0.30f).coerceIn(0f, 1f) to Color.Transparent,
            ),
            startX = 0f,
            endX = w,
        )
        drawPath(
            path = edgeStrokePath,
            brush = highlightBrush,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/**
 * JioHotstar-style section header: bold white 18-19sp title with optional right chevron.
 */
@Composable
fun OttSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onSeeAllClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onSeeAllClick != null) {
                    Modifier.liquidTouch(role = Role.Button, onClick = onSeeAllClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            color = NavPlayOttColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingContent != null) {
            trailingContent()
        } else if (onSeeAllClick != null) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "See all",
                tint = NavPlayOttColors.TextSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * JioHotstar-style rounded rectangle filter chip (matches Top 10 language chips & Search chips).
 */
@Composable
fun OttFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val glassStyle = LocalGlassStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 1.04f else 1f,
        animationSpec = LiquidGlassPhysics.Springs.Press.toFloatSpec(intensity = glassStyle.animationIntensity),
        label = "ottChipScale",
    )
    val bgBrush = if (selected) {
        Brush.radialGradient(
            listOf(
                Color.White.copy(alpha = 0.34f),
                NavPlayOttColors.BrandCyan.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.12f),
            ),
        )
    } else {
        val alpha = if (glassStyle.enabled) 0.08f else 0.14f
        Brush.verticalGradient(listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = alpha * 0.7f)))
    }
    val borderBrush = if (selected) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.72f),
                NavPlayOttColors.BrandCyan.copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.24f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = (0.34f * glassStyle.borderIntensity).coerceIn(0.10f, 0.42f)),
                Color.White.copy(alpha = (0.08f * glassStyle.borderIntensity).coerceIn(0.03f, 0.16f)),
            ),
        )
    }
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else NavPlayOttColors.TextSecondary,
        animationSpec = tween(160),
        label = "ottChipText",
    )
    val shape = RoundedCornerShape(NavPlayOttDimens.ChipCornerRadius)

    Row(
        modifier = modifier
            .liquidGlassInteractive(maxOffsetDp = 4f, pressScale = 1.03f, maxTiltDegrees = 2f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(if (selected) 0.9.dp else 0.7.dp, borderBrush), shape)
            .liquidTouch(enabled = enabled, role = Role.Button, onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                })
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Sleek high-contrast OTT primary button (solid crisp white or NavPlay sapphire blue).
 */
@Composable
fun OttPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    useBrandAccent: Boolean = false,
    height: Dp = NavPlayOttDimens.ButtonHeight,
) {
    val haptics = LocalHapticFeedback.current
    val glassStyle = LocalGlassStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 1.03f else 1f,
        animationSpec = LiquidGlassPhysics.Springs.Press.toFloatSpec(intensity = glassStyle.animationIntensity),
        label = "ottPrimaryBtnScale",
    )
    val shape = CircleShape
    val contentColor = if (useBrandAccent) Color.White else Color(0xFF0A0C12)
    val bgModifier = if (useBrandAccent) {
        Modifier
            .background(
                Brush.linearGradient(
                    listOf(
                        NavPlayOttColors.BrandBlue.copy(alpha = 0.86f),
                        NavPlayOttColors.BrandViolet.copy(alpha = 0.82f),
                    ),
                ),
            )
            .border(
                BorderStroke(
                    0.85.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.56f),
                            NavPlayOttColors.BrandCyan.copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.14f),
                        ),
                    ),
                ),
                shape,
            )
    } else {
        Modifier
            .background(Color.White.copy(alpha = 0.94f))
            .border(BorderStroke(0.75.dp, Color.White), shape)
    }

    Row(
        modifier = modifier
            .height(height)
            .liquidGlassInteractive(maxOffsetDp = 5f, pressScale = 1.02f, maxTiltDegrees = 2f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .then(bgModifier)
            .liquidTouch(enabled = enabled, role = Role.Button, onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                })
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Subtle dark elevated secondary OTT button.
 */
@Composable
fun OttSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = NavPlayOttDimens.CompactButtonHeight,
) {
    val haptics = LocalHapticFeedback.current
    val glassStyle = LocalGlassStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 1.035f else 1f,
        animationSpec = LiquidGlassPhysics.Springs.Press.toFloatSpec(intensity = glassStyle.animationIntensity),
        label = "ottSecondaryBtnScale",
    )
    val shape = CircleShape
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = (0.42f * glassStyle.borderIntensity).coerceIn(0.14f, 0.50f)),
            NavPlayOttColors.BrandCyan.copy(alpha = (0.14f * glassStyle.borderIntensity).coerceIn(0.04f, 0.22f)),
            Color.White.copy(alpha = (0.16f * glassStyle.borderIntensity).coerceIn(0.05f, 0.24f)),
        ),
    )

    Row(
        modifier = modifier
            .height(height)
            .liquidGlassInteractive(maxOffsetDp = 5f, pressScale = 1.02f, maxTiltDegrees = 2f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(Color.White.copy(alpha = if (glassStyle.enabled) 0.10f else 0.16f))
            .border(BorderStroke(0.75.dp, borderBrush), shape)
            .liquidTouch(enabled = enabled, role = Role.Button, onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                })
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NavPlayOttColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = NavPlayOttColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Clean modern dark OTT toggle switch (NavPlay blue-violet active track, slate off track).
 */
@Composable
fun OttToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val glassStyle = LocalGlassStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(
            stiffness = 380f + 220f * glassStyle.animationIntensity,
            dampingRatio = (0.76f - (glassStyle.bounceStrength - 0.5f) * 0.28f).coerceIn(0.42f, 0.96f),
        ),
        label = "ottToggleOffset",
    )
    // Knob swells into a clear glass lens while pressed OR crossing track (Switch.tsx 1.55x physics)
    val thumbScaleX by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f + 0.42f * glassStyle.deformationStrength else 1f,
        animationSpec = LiquidGlassPhysics.Springs.HoverX.toFloatSpec(
            intensity = glassStyle.animationIntensity,
            bounce = glassStyle.bounceStrength,
        ),
        label = "ottToggleThumbScaleX",
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f + 0.18f * glassStyle.deformationStrength else 1f,
        animationSpec = LiquidGlassPhysics.Springs.HoverY.toFloatSpec(
            intensity = glassStyle.animationIntensity,
            bounce = glassStyle.bounceStrength,
        ),
        label = "ottToggleThumbScaleY",
    )
    val trackAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(160),
        label = "ottToggleFill",
    )
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = (0.38f * glassStyle.borderIntensity).coerceIn(0.12f, 0.48f)),
            Color.White.copy(alpha = (0.12f * glassStyle.borderIntensity).coerceIn(0.04f, 0.20f)),
        ),
    )

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 28.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(BorderStroke(0.75.dp, rimBrush), CircleShape)
            .liquidTouch(enabled = enabled, role = Role.Switch, onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (trackAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = trackAlpha }
                    .background(NavPlayOttColors.AccentGradient),
            )
        }
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .graphicsLayer {
                    scaleX = thumbScaleX
                    scaleY = thumbScaleY
                }
                .clip(CircleShape)
                .background(if (pressed) Color.White.copy(alpha = 0.82f) else Color.White)
                .border(BorderStroke(0.75.dp, Color.White.copy(alpha = 0.72f)), CircleShape),
        )
    }
}

/**
 * Rounded dark OTT search input matching JioHotstar's Search screen (`#20232C`, 12dp corners).
 */
@Composable
fun OttSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    onSubmit: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val resolvedFocusRequester = focusRequester ?: remember { FocusRequester() }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val glassStyle = LocalGlassStyle.current
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) NavPlayOttColors.BrandCyan.copy(alpha = 0.80f) else Color.White.copy(alpha = (0.28f * glassStyle.borderIntensity).coerceIn(0.10f, 0.36f)),
        animationSpec = tween(160),
        label = "ottSearchBorder",
    )
    val shape = CircleShape

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
            color = NavPlayOttColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
        ),
        cursorBrush = SolidColor(NavPlayOttColors.BrandCyan),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit?.invoke() }),
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .focusRequester(resolvedFocusRequester)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) {
                    keyboardController?.show()
                }
                onFocusChanged?.invoke(state.isFocused)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                resolvedFocusRequester.requestFocus()
                keyboardController?.show()
            },
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(Color.White.copy(alpha = if (glassStyle.enabled) 0.11f else 0.14f))
                    .border(BorderStroke(if (isFocused) 1.1.dp else 0.75.dp, borderColor), shape)
                    .liquidFieldFocusRing(focused = isFocused)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (isFocused) NavPlayOttColors.TextPrimary else NavPlayOttColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = NavPlayOttColors.TextMuted,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .liquidTouch(onClick = { onValueChange("") }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = NavPlayOttColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else if (trailingContent != null) {
                    trailingContent()
                }
            }
        },
    )
}

/**
 * Clean full-width JioHotstar Help & Settings row:
 * monochrome white outline icon + bold white title + muted subtitle + right chevron + hairline divider.
 */
@Composable
fun OttSettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueText: String? = null,
    icon: ImageVector? = null,
    badgeText: String? = null,
    showChevron: Boolean = true,
    showDivider: Boolean = true,
    expanded: Boolean? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded == true) 180f else 0f,
        animationSpec = tween(200),
        label = "ottSettingsChevron",
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = NavPlayOttDimens.SettingsRowMinHeight)
                .then(
                    if (onClick != null) {
                        Modifier.liquidTouch(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NavPlayOttColors.TextPrimary.copy(alpha = 0.90f),
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NavPlayOttColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue.copy(alpha = 0.18f))
                                .border(
                                    0.75.dp,
                                    com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue.copy(alpha = 0.48f),
                                    CircleShape,
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentCyan,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        color = NavPlayOttColors.TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!valueText.isNullOrBlank()) {
                Text(
                    text = valueText,
                    fontSize = 13.sp,
                    color = NavPlayOttColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingContent != null) {
                trailingContent()
            } else if (showChevron) {
                Icon(
                    imageVector = if (expanded != null) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = NavPlayOttColors.TextMuted,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            rotationZ = if (expanded != null) chevronRotation else 0f
                        },
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                thickness = 0.6.dp,
                color = NavPlayOttColors.Divider,
            )
        }
    }
}

/**
 * Clean JioHotstar expandable Settings section matching Downloads⌄ / Parental Controls⌄.
 */
@Composable
fun OttSettingsExpandableSection(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OttSettingsRow(
            title = title,
            subtitle = subtitle,
            icon = icon,
            expanded = expanded,
            showDivider = !expanded,
            onClick = onToggle,
        )
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavPlayOttColors.BackgroundSecondary)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                content = content,
            )
        }
        if (expanded) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                thickness = 0.6.dp,
                color = NavPlayOttColors.Divider,
            )
        }
    }
}

/**
 * Clean compact pill badge (LIVE red dot, NEW gradient, muted quality/language label).
 */
@Composable
fun OttBadge(
    text: String,
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
    isAccent: Boolean = false,
) {
    val shape = RoundedCornerShape(5.dp)
    val bgModifier = when {
        isLive -> Modifier.background(Color.Black.copy(alpha = 0.72f))
        isAccent -> Modifier.background(NavPlayOttColors.AccentGradient)
        else -> Modifier.background(Color.Black.copy(alpha = 0.68f))
    }
    Row(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (isLive) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(NavPlayOttColors.LiveRed),
            )
        }
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 0.4.sp,
            maxLines = 1,
        )
    }
}

/**
 * Reusable empty state block for NavPlay OTT screens.
 */
@Composable
fun OttEmptyState(
    title: String,
    message: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NavPlayOttDimens.CardCornerRadius))
            .background(NavPlayOttColors.Card)
            .border(0.6.dp, NavPlayOttColors.BorderSubtle, RoundedCornerShape(NavPlayOttDimens.CardCornerRadius))
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(NavPlayOttColors.Elevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NavPlayOttColors.BrandCyan,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = NavPlayOttColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Text(
                text = message,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = NavPlayOttColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            OttPrimaryButton(
                text = actionLabel,
                onClick = onAction,
                useBrandAccent = true,
                height = 42.dp,
            )
        }
    }
}

/**
 * Giant silver-white stylized numeral used for Top 10 ranked poster carousels.
 */
@Composable
fun OttTop10Numeral(
    rank: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = rank.toString(),
        style = TextStyle(
            fontSize = if (rank >= 10) 56.sp else 64.sp,
            lineHeight = 60.sp,
            fontWeight = FontWeight.Black,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFFC2C8D6),
                    Color(0xFF7D8596),
                ),
            ),
            letterSpacing = (-2.5).sp,
        ),
        maxLines = 1,
        modifier = modifier,
    )
}
