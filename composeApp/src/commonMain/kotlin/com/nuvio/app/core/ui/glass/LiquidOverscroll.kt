package com.nuvio.app.core.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Bouncy rubber-band overscroll modifier with spring return for any
 * `LazyColumn`, `LazyRow`, or `HorizontalPager`.
 *
 * Uses [LiquidTokens.Motion.overscrollSpring] and respects reduced motion.
 */
fun Modifier.liquidOverscroll(
    orientationVertical: Boolean = true,
    maxOverscrollPx: Float = 140f,
    resistance: Float = 0.52f,
    allowPositiveOverscroll: Boolean = true,
): Modifier = composed {
    val appearance = LocalAppearanceSettings.current
    if (!appearance.animationsEnabled) return@composed this

    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }

    val connection = remember(orientationVertical, maxOverscrollPx, resistance, allowPositiveOverscroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = if (orientationVertical) available.y else available.x
                val cur = offset.value
                if (cur != 0f && (delta > 0f && cur < 0f || delta < 0f && cur > 0f)) {
                    val consumed = if (abs(delta) > abs(cur)) -cur else delta
                    scope.launch { offset.snapTo(cur + consumed) }
                    return if (orientationVertical) Offset(0f, consumed) else Offset(consumed, 0f)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val delta = if (orientationVertical) available.y else available.x
                if (delta == 0f) return Offset.Zero
                val cur = offset.value
                if (!allowPositiveOverscroll && delta > 0f && cur <= 0f) {
                    return Offset.Zero
                }
                val damping = (1f - abs(cur) / maxOverscrollPx).coerceIn(0.15f, 1f)
                val next = (cur + delta * resistance * damping).coerceIn(
                    if (allowPositiveOverscroll) -maxOverscrollPx else -maxOverscrollPx,
                    if (allowPositiveOverscroll) maxOverscrollPx else 0f,
                )
                scope.launch { offset.snapTo(next) }
                return if (orientationVertical) Offset(0f, delta) else Offset(delta, 0f)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset.value != 0f) {
                    val v = if (orientationVertical) available.y else available.x
                    scope.launch {
                        offset.animateTo(
                            targetValue = 0f,
                            animationSpec = LiquidTokens.Motion.overscrollSpring(),
                            initialVelocity = v * 0.3f,
                        )
                    }
                    return if (orientationVertical) Velocity(0f, available.y) else Velocity(available.x, 0f)
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (offset.value != 0f) {
                    scope.launch {
                        offset.animateTo(
                            targetValue = 0f,
                            animationSpec = LiquidTokens.Motion.overscrollSpring(),
                        )
                    }
                }
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer {
            if (orientationVertical) {
                translationY = offset.value
            } else {
                translationX = offset.value
            }
        }
}
