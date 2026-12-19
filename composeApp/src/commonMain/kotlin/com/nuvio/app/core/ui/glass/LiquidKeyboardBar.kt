package com.nuvio.app.core.ui.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Accent blue caret and selection handles matching iOS 27 Liquid Glass.
 */
val LiquidTextSelectionColors: TextSelectionColors = TextSelectionColors(
    handleColor = LiquidTokens.Colors.AccentBlue,
    backgroundColor = LiquidTokens.Colors.AccentBlue.copy(alpha = 0.28f),
)

/**
 * Returns true when the software keyboard (IME) is currently visible.
 */
@Composable
fun rememberIsKeyboardOpen(): Boolean {
    val density = LocalDensity.current
    return WindowInsets.ime.getBottom(density) > 0
}

/**
 * Floating glass keyboard accessory bar with Clear and Done buttons that rides
 * frame-by-frame on top of `WindowInsets.ime`.
 */
@Composable
fun LiquidKeyboardAccessoryBar(
    visible: Boolean,
    showClear: Boolean,
    onClear: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    clearLabel: String = "Clear",
    doneLabel: String = "Done",
) {
    val shape = RoundedCornerShape(LiquidTokens.Radii.ButtonPill)
    val blurModifier = if (hazeState != null) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = LiquidTokens.Colors.NavPillFill,
                tints = listOf(HazeTint(LiquidTokens.Colors.NavPillFill.copy(alpha = 0.60f))),
                blurRadius = 20.dp,
            ),
        )
    } else {
        Modifier
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.ime)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(180)),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(150)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = 0.4f))
                .clip(shape)
                .then(blurModifier)
                .background(LiquidTokens.Colors.NavPillFill)
                .border(1.dp, LiquidTokens.Colors.DarkGlassRim, shape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (showClear) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .liquidTouch(
                            accent = LiquidTokens.Colors.AccentPink,
                            secondaryAccent = LiquidTokens.Colors.AccentViolet,
                            contentDescription = clearLabel,
                            onClick = onClear,
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = clearLabel,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(LiquidTokens.Colors.AccentBlue.copy(alpha = 0.22f))
                    .border(
                        1.dp,
                        LiquidTokens.Colors.AccentBlue.copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp),
                    )
                    .liquidTouch(
                        accent = LiquidTokens.Colors.AccentBlue,
                        secondaryAccent = LiquidTokens.Colors.AccentCyan,
                        contentDescription = doneLabel,
                        onClick = onDone,
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = doneLabel,
                    color = LiquidTokens.Colors.AccentBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * Modifier adding the iOS 27.3 cyan-to-violet focus glow ring around any text field capsule.
 */
@Composable
fun Modifier.liquidFieldFocusRing(
    focused: Boolean,
    cornerRadiusDp: Int = LiquidTokens.Radii.SearchCapsule.value.toInt(),
): Modifier {
    val glow by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = LiquidTokens.Motion.keyboardSpring(),
        label = "fieldFocusRing",
    )
    if (glow <= 0.01f) return this
    return this.border(
        width = (1.25f + 0.75f * glow).dp,
        brush = Brush.horizontalGradient(
            listOf(
                LiquidTokens.Colors.AccentCyan.copy(alpha = 0.85f * glow),
                LiquidTokens.Colors.AccentViolet.copy(alpha = 0.75f * glow),
            ),
        ),
        shape = RoundedCornerShape(cornerRadiusDp.dp),
    )
}
