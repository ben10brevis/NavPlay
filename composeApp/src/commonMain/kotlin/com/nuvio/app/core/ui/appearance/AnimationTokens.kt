package com.nuvio.app.core.ui.appearance

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

@Immutable
data class AnimationTokens(
    val enabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val fadeTransitionsEnabled: Boolean = true,
    val slideTransitionsEnabled: Boolean = true,
    val sharedElementTransitionsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val standardEasing: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
    val emphasizeEasing: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f),
    val fastMs: Int = 150,
    val normalMs: Int = 240,
    val slowMs: Int = 360,
    val heroParallaxFactor: Float = 0.24f,
    val staggerStepMs: Int = 40,
    val shimmerCycleMs: Int = 1150,
    val pressScale: Float = 0.95f,
    val squishScaleX: Float = 1.03f,
    val squishScaleY: Float = 0.95f,
) {
    val isMotionActive: Boolean
        get() = enabled && !reducedMotion

    fun scaleMillis(baseMs: Int): Int {
        if (!isMotionActive) return 0
        val factor = speedMultiplier.coerceIn(0.5f, 2.0f)
        return (baseMs / factor).roundToInt().coerceAtLeast(40)
    }

    /**
     * Signature iOS 27 fluid spring for sheets, containers, and state morphs.
     */
    fun <T> iosSpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.78f,
                stiffness = 360f * speedMultiplier.coerceIn(0.5f, 2.0f),
                visibilityThreshold = visibilityThreshold,
            )
        }

    /**
     * Lively iOS 27 elastic bounce spring for buttons, capsules, switches, and Dynamic Island pills.
     */
    fun <T> iosBouncySpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.60f,
                stiffness = 420f * speedMultiplier.coerceIn(0.5f, 2.0f),
                visibilityThreshold = visibilityThreshold,
            )
        }

    /**
     * Crisp iOS 27 snappy spring for press states, micro-indicators, and quick dismissals.
     */
    fun <T> iosSnappySpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.86f,
                stiffness = 520f * speedMultiplier.coerceIn(0.5f, 2.0f),
                visibilityThreshold = visibilityThreshold,
            )
        }

    /**
     * Spatial depth navigation push/pop spring matching iOS 27 screen transitions.
     */
    fun <T> iosNavigationSpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (!isMotionActive || !slideTransitionsEnabled) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.90f,
                stiffness = 340f * speedMultiplier.coerceIn(0.5f, 2.0f),
                visibilityThreshold = visibilityThreshold,
            )
        }

    fun <T> pressSpring(): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.64f,
                stiffness = 460f * speedMultiplier.coerceIn(0.5f, 2.0f),
            )
        }

    fun <T> liquidSquishSpring(): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.56f,
                stiffness = 380f * speedMultiplier.coerceIn(0.5f, 2.0f),
            )
        }

    /**
     * Out-of-phase X/Y liquid wobble springs (bilalgursen/liquid-glass HOVER_X / HOVER_Y)
     * so glass surfaces swell and settle like a drop of liquid.
     */
    fun <T> liquidHoverXSpring(): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.44f,
                stiffness = 420f * speedMultiplier.coerceIn(0.5f, 2.0f),
            )
        }

    fun <T> liquidHoverYSpring(): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.36f,
                stiffness = 300f * speedMultiplier.coerceIn(0.5f, 2.0f),
            )
        }

    fun <T> liquidDropletSpring(): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.55f,
                stiffness = 360f * speedMultiplier.coerceIn(0.5f, 2.0f),
            )
        }

    fun <T> tabMorphSpring(): FiniteAnimationSpec<T> =
        if (!isMotionActive) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = 0.70f,
                stiffness = 380f * speedMultiplier.coerceIn(0.5f, 2.0f),
            )
        }

    fun <T> fadeTween(baseMs: Int = normalMs): FiniteAnimationSpec<T> =
        if (!isMotionActive || !fadeTransitionsEnabled) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = scaleMillis(baseMs), easing = standardEasing)
        }

    fun slideTween(baseMs: Int = normalMs): FiniteAnimationSpec<IntOffset> =
        if (!isMotionActive || !slideTransitionsEnabled) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = scaleMillis(baseMs), easing = emphasizeEasing)
        }

    companion object {
        val Default = AnimationTokens()

        fun from(
            settings: AppearanceSettings,
            systemReducedMotion: Boolean,
        ): AnimationTokens {
            val reduced = settings.respectReducedMotion && systemReducedMotion
            val active = settings.animationsEnabled && !reduced
            return AnimationTokens(
                enabled = settings.animationsEnabled,
                reducedMotion = reduced,
                speedMultiplier = settings.animationSpeed,
                fadeTransitionsEnabled = active && settings.fadeTransitions,
                slideTransitionsEnabled = active && settings.slideTransitions,
                sharedElementTransitionsEnabled = active && settings.sharedElementTransitions,
                hapticsEnabled = settings.hapticFeedbackEnabled,
                fastMs = if (active) (160 / settings.animationSpeed).roundToInt().coerceAtLeast(40) else 0,
                normalMs = if (active) (240 / settings.animationSpeed).roundToInt().coerceAtLeast(50) else 0,
                slowMs = if (active) (380 / settings.animationSpeed).roundToInt().coerceAtLeast(60) else 0,
                heroParallaxFactor = if (active) 0.22f else 0f,
                staggerStepMs = if (active) (45 / settings.animationSpeed).roundToInt().coerceAtLeast(10) else 0,
                shimmerCycleMs = if (active) (1250 / settings.animationSpeed).roundToInt().coerceAtLeast(400) else 0,
                pressScale = if (active) 0.965f else 1f,
                squishScaleX = if (active) 1.025f else 1f,
                squishScaleY = if (active) 0.96f else 1f,
            )
        }
    }
}

val LocalAnimationTokens = staticCompositionLocalOf { AnimationTokens.Default }

@Composable
internal fun rememberAnimationTokens(settings: AppearanceSettings): AnimationTokens {
    val systemReduced = PlatformAppearanceSupport.isSystemReducedMotionEnabled()
    return androidx.compose.runtime.remember(settings, systemReduced) {
        AnimationTokens.from(settings, systemReduced)
    }
}
