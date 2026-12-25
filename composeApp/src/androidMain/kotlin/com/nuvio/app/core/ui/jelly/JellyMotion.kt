package com.nuvio.app.core.ui.jelly

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

internal data class JellyFrame(
    val position: Float,
    val pillScaleX: Float = 1f,
    val pillScaleY: Float = 1f,
    val contentScale: Float = 1f,
    val panelOffset: Float = 0f,
    val trackScale: Float = 1f,
    val trackScaleX: Float = 1f,
    val trackOffsetY: Float = 0f,
    val originX: Float = 0f,
    val glowY: Float = 0f,
    val glowOpacity: Float = 0f,
    val travelSpeed: Float = 0f,
    val lensLift: Float = 0f,
)

@Stable
internal class JellyMotion(initialIndex: Int, count: Int) {
    private val position = JellySpring(initialIndex.coerceAtLeast(0).toDouble(), 720.0, 0.88)
    private val velocity = JellySpring(0.0, 300.0, 0.55)
    private val press = JellySpring(0.0, 900.0, 0.92)
    private val scaleX = JellySpring(1.0, 260.0, 0.65)
    private val scaleY = JellySpring(1.0, 260.0, 0.72)
    private val lift = JellySpring(0.0, 320.0, 0.72)
    private val panel = JellySpring(0.0, 300.0, 1.0)
    private val distortionDamping = 18.0 / (2 * sqrt(240.0 * 0.9))
    private val trackY = JellySpring(0.0, 240.0 / 0.9, distortionDamping)
    private val trackX = JellySpring(1.0, 240.0 / 0.9, distortionDamping)
    private val trackPress = JellySpring(1.0, 240.0 / 0.9, distortionDamping)
    private val glow = JellySpring(0.0, 240.0 / 0.9, distortionDamping)
    private var target = position.value
    private var pressTarget = 0.0
    private var shapeTarget = 1.0
    private var liftTarget = 0.0
    private var releasePending = false
    private var downX = 0.0
    private var downY = 0.0
    private var dragStartTarget = target
    private var dragStartPanel = 0.0
    private var dragStartY = 0.0
    private var movedDistance = 0.0
    private var originX = 0.0
    private var width = 0.0
    private var height = 64.0
    private var tabCount = count
    private var motionIntensity = 0.70
    private var detachedGapDp = 0.0
    private var detachedWidthDp = 0.0
    private var splitIsRtl = false
    private val maxIndex get() = (tabCount - 1).coerceAtLeast(0)
    private val tabWidth get() = ((width - 8) / tabCount.coerceAtLeast(1)).coerceAtLeast(0.0)

    fun configureSplit(detachedGapDp: Float, detachedWidthDp: Float, isRtl: Boolean) {
        this.detachedGapDp = detachedGapDp.coerceAtLeast(0f).toDouble()
        this.detachedWidthDp = detachedWidthDp.coerceAtLeast(0f).toDouble()
        this.splitIsRtl = isRtl
    }

    var dragging = false
        private set
    var running by mutableStateOf(false)
        private set
    var frame by mutableStateOf(JellyFrame(position.value.toFloat()))
        private set

    fun configureMotion(
        lensAnimationSpeed: Float,
        lensMovementSmoothness: Float,
        animationIntensity: Float,
    ) {
        val speed = lensAnimationSpeed.coerceIn(0f, 1f).toDouble()
        val smoothness = lensMovementSmoothness.coerceIn(0f, 1f).toDouble()
        val intensity = animationIntensity.coerceIn(0f, 1f).toDouble()
        motionIntensity = intensity

        // Higher speed => higher stiffness (280..1380)
        val posStiffness = 280.0 + speed * 1100.0
        // Higher smoothness => smoother settling (0.64..0.98)
        val posDamping = 0.64 + smoothness * 0.34
        position.updateParams(posStiffness, posDamping)

        val scaleStiffness = 210.0 + speed * 380.0
        val scaleDamping = 0.56 + smoothness * 0.34
        scaleX.updateParams(scaleStiffness, scaleDamping)
        scaleY.updateParams(scaleStiffness, (scaleDamping + 0.06).coerceAtMost(0.98))

        val liftStiffness = 240.0 + speed * 360.0
        val liftDamping = (0.60 + smoothness * 0.34).coerceIn(0.58, 0.96)
        lift.updateParams(liftStiffness, liftDamping)
    }

    fun resize(width: Float, height: Float, count: Int) {
        this.width = width.toDouble()
        this.height = height.toDouble()
        tabCount = count
        target = target.coerceIn(0.0, maxIndex.toDouble())
        if (!dragging) originX = this.width / 2
        publish()
    }

    fun select(index: Int) {
        dragging = false
        val nextTarget = if (index >= 0) index.coerceAtMost(maxIndex).toDouble() else target
        val distance = abs(nextTarget - position.value)
        if (index >= 0) target = nextTarget
        releasePending = true
        pressTarget = 0.0
        // Fluid iOS 27 optical lens swell & lift when jumping across tabs (peaks during travel, settles back cleanly)
        val travelFraction = (distance.coerceIn(0.5, 2.0) / 1.5).coerceIn(0.45, 1.0)
        if (distance > 0.15 && motionIntensity > 0.05) {
            shapeTarget = 1.0 + (0.26 * motionIntensity * travelFraction)
            liftTarget = (0.95 * motionIntensity * travelFraction).coerceIn(0.0, 1.0)
        } else {
            shapeTarget = 1.0
            liftTarget = 0.0
        }
        running = true
    }

    fun begin(x: Float, y: Float) {
        downX = x.toDouble()
        downY = y.toDouble().coerceIn(0.0, height)
        originX = downX.coerceIn(0.0, width)
        dragStartY = trackY.value
        movedDistance = 0.0
        if (tabWidth > 0) target = indexAt(downX).toDouble()
        dragStartTarget = target
        dragStartPanel = panel.value
        dragging = true
        releasePending = false
        pressTarget = 1.0
        shapeTarget = 1.0 + 0.28 * motionIntensity
        liftTarget = 1.0 * motionIntensity
        panel.velocity = 0.0
        running = true
    }

    fun drag(x: Float, y: Float) {
        if (!dragging || tabWidth <= 0) return
        val dx = x.toDouble()
        val dy = y.toDouble()
        target = targetAt(downX + dx, dx)
        panel.snapTo(dragStartPanel + dx)
        trackY.snapTo(dragStartY + jellyRubberBand(dy, height) * 0.25 * motionIntensity)
        trackX.snapTo(1 - (abs(dy) / 700).coerceAtMost(1.0) * 0.08 * motionIntensity)
        originX = (downX + dx).coerceIn(0.0, width)
        movedDistance = max(movedDistance, max(abs(dx), abs(dy)))
        publish()
    }

    fun finish(): Int {
        val index = if (movedDistance < 4 && tabWidth > 0) indexAt(downX)
        else floor(target + 0.5).toInt().coerceIn(0, maxIndex)
        dragging = false
        panel.velocity = 0.0
        target = index.toDouble()
        releasePending = true
        running = true
        return index
    }

    fun cancel(selectedIndex: Int) {
        dragging = false
        panel.velocity = 0.0
        select(selectedIndex)
    }

    fun advance(seconds: Double) {
        val delta = seconds.coerceIn(0.0, 0.064)
        target = target.coerceIn(0.0, maxIndex.toDouble())
        position.advance(target, delta)
        val activeVel = if (maxIndex > 0) position.velocity / maxIndex else 0.0
        velocity.advance(activeVel, delta)
        if (!dragging) panel.advance(0.0, delta)
        if (releasePending && abs(position.value - target) < max(1, maxIndex) * 0.04) {
            releasePending = false
            pressTarget = 0.0
            shapeTarget = 1.0
            liftTarget = 0.0
        }
        press.advance(pressTarget, delta)
        scaleX.advance(shapeTarget, delta)
        scaleY.advance(shapeTarget, delta)
        lift.advance(liftTarget, delta)
        trackPress.advance(if (dragging) 1.0 + 0.025 * motionIntensity else 1.0, delta)
        glow.advance(if (dragging) 1.0 else 0.0, delta)
        if (!dragging) {
            trackY.advance(0.0, delta)
            trackX.advance(1.0, delta)
            if (trackX.isAtRest(1.0)) originX = width / 2
        }
        publish()
        running = dragging || releasePending || !position.isAtRest(target) || !velocity.isAtRest(0.0) ||
            !press.isAtRest(0.0) || !scaleX.isAtRest(1.0) || !scaleY.isAtRest(1.0) || !lift.isAtRest(0.0) ||
            !panel.isAtRest(0.0) || !trackY.isAtRest(0.0) || !trackX.isAtRest(1.0) ||
            !trackPress.isAtRest(1.0) || !glow.isAtRest(0.0)
    }

    private fun targetAt(pointerX: Double, dx: Double): Double {
        if (detachedWidthDp > 1.0 && tabCount >= 2 && width > detachedWidthDp + detachedGapDp + 8.0) {
            val mainCount = tabCount - 1
            val mainW = (width - detachedWidthDp - detachedGapDp).coerceAtLeast(1.0)
            val mainTabW = ((mainW - 8.0) / mainCount).coerceAtLeast(1.0)
            val px = pointerX.coerceIn(0.0, width)
            if (!splitIsRtl) {
                val orbStart = width - detachedWidthDp
                if (px >= orbStart - detachedGapDp * 0.5) {
                    val gapT = ((px - (mainW - mainTabW * 0.5)) / (orbStart + detachedWidthDp * 0.5 - (mainW - mainTabW * 0.5))).coerceIn(0.0, 1.0)
                    return ((mainCount - 1) + gapT).coerceIn(0.0, maxIndex.toDouble())
                }
                return ((px - 4.0) / mainTabW - 0.5).coerceIn(0.0, (mainCount - 1).toDouble())
            } else {
                val mainStart = detachedWidthDp + detachedGapDp
                if (px <= mainStart - detachedGapDp * 0.5) {
                    val gapT = ((px - detachedWidthDp * 0.5) / (mainStart + mainTabW * 0.5 - detachedWidthDp * 0.5)).coerceIn(0.0, 1.0)
                    return gapT.coerceIn(0.0, maxIndex.toDouble())
                }
                return (1.0 + ((px - mainStart - 4.0) / mainTabW - 0.5).coerceIn(0.0, (mainCount - 1).toDouble())).coerceIn(0.0, maxIndex.toDouble())
            }
        }
        return (dragStartTarget + dx / tabWidth).coerceIn(0.0, maxIndex.toDouble())
    }

    private fun indexAt(x: Double): Int {
        if (detachedWidthDp > 1.0 && tabCount >= 2 && width > detachedWidthDp + detachedGapDp + 8.0) {
            val mainCount = tabCount - 1
            val mainW = (width - detachedWidthDp - detachedGapDp).coerceAtLeast(1.0)
            val mainTabW = ((mainW - 8.0) / mainCount).coerceAtLeast(1.0)
            if (!splitIsRtl) {
                if (x >= width - detachedWidthDp - detachedGapDp * 0.5) return maxIndex
                return floor((x - 4.0) / mainTabW).toInt().coerceIn(0, mainCount - 1)
            } else {
                if (x <= detachedWidthDp + detachedGapDp * 0.5) return 0
                val mainStart = detachedWidthDp + detachedGapDp
                return (1 + floor((x - mainStart - 4.0) / mainTabW).toInt().coerceIn(0, mainCount - 1)).coerceIn(1, maxIndex)
            }
        }
        return floor((x - 4) / tabWidth).toInt().coerceIn(0, maxIndex)
    }

    private fun publish() {
        val speed = (velocity.value / 10.0) * (0.35 + 0.65 * motionIntensity)
        val travelMagnitude = abs(position.velocity).coerceIn(0.0, 12.0) / 12.0
        val travelStretch = travelMagnitude * 0.14 * motionIntensity
        val activeLift = (lift.value + travelMagnitude * 0.24 * motionIntensity).coerceIn(0.0, 1.25).toFloat()
        frame = JellyFrame(
            position = position.value.toFloat(),
            pillScaleX = (scaleX.value * (1.0 + travelStretch) / (1 - (speed * 0.55).coerceIn(-0.18, 0.18))).toFloat(),
            pillScaleY = (scaleY.value * (1.0 + travelStretch * 0.35) * (1 - (speed * 0.18).coerceIn(-0.14, 0.14))).toFloat(),
            contentScale = (1 + (0.16 * motionIntensity) * press.value + (0.08 * motionIntensity) * activeLift.coerceIn(0f, 1f)).toFloat(),
            panelOffset = jellyPanelOffset(panel.value, width) * motionIntensity.toFloat(),
            trackScale = trackPress.value.toFloat(),
            trackScaleX = trackX.value.toFloat(),
            trackOffsetY = trackY.value.toFloat(),
            originX = originX.toFloat(),
            glowY = downY.toFloat(),
            glowOpacity = glow.value.toFloat().coerceIn(0f, 1f),
            travelSpeed = (position.velocity / 12.0).toFloat().coerceIn(-1f, 1f),
            lensLift = activeLift,
        )
    }
}
