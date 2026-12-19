package com.nuvio.app.core.ui.jelly

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

internal class JellySpring(
    var value: Double,
    private var stiffness: Double,
    private var dampingRatio: Double,
) {
    var velocity = 0.0

    fun updateParams(stiffness: Double, dampingRatio: Double) {
        this.stiffness = stiffness.coerceAtLeast(10.0)
        this.dampingRatio = dampingRatio.coerceIn(0.2, 1.5)
    }

    fun isAtRest(target: Double): Boolean = abs(value - target) < 0.0001 && abs(velocity) < 0.0001

    fun snapTo(target: Double) {
        value = target
        velocity = 0.0
    }

    fun advance(target: Double, seconds: Double) {
        if (isAtRest(target)) {
            snapTo(target)
            return
        }

        // Keep the simulation stable after a long/stalled frame and reject negative time.
        val dt = seconds.coerceIn(0.0, 0.064)
        val zeta = dampingRatio.coerceIn(0.2, 1.5)
        val displacement = value - target
        val frequency = sqrt(stiffness)

        when {
            // Critical damping (within a small tolerance to avoid a near-zero denominator).
            abs(zeta - 1.0) < 1e-6 -> {
                val decay = exp(-frequency * dt)
                val coefficient = velocity + frequency * displacement
                value = target + (displacement + coefficient * dt) * decay
                velocity = (velocity - frequency * coefficient * dt) * decay
            }

            // Underdamped spring: decaying oscillation.
            zeta < 1.0 -> {
                val damping = zeta * frequency
                val damped = frequency * sqrt(1.0 - zeta * zeta)
                val decay = exp(-damping * dt)
                val cosine = cos(damped * dt)
                val sine = sin(damped * dt)
                val positionCoefficient = (velocity + damping * displacement) / damped
                val velocityCoefficient = (damping * velocity + stiffness * displacement) / damped
                value = target + decay * (displacement * cosine + positionCoefficient * sine)
                velocity = decay * (velocity * cosine - velocityCoefficient * sine)
            }

            // Overdamped spring: two real decaying roots. The previous implementation
            // incorrectly used sqrt(1 - zeta²) here, producing NaN for zeta > 1.
            else -> {
                val root = sqrt(zeta * zeta - 1.0)
                val r1 = -frequency * (zeta - root)
                val r2 = -frequency * (zeta + root)
                val denominator = r1 - r2
                val c1 = (velocity - r2 * displacement) / denominator
                val c2 = displacement - c1
                val e1 = exp(r1 * dt)
                val e2 = exp(r2 * dt)
                value = target + c1 * e1 + c2 * e2
                velocity = c1 * r1 * e1 + c2 * r2 * e2
            }
        }
    }
}

internal fun jellyRubberBand(distance: Double, dimension: Double): Double {
    if (distance == 0.0 || dimension <= 0.0) return 0.0
    val damped = (1 - 1 / (abs(distance) * 0.14 / dimension + 1)) * dimension
    return if (distance < 0) -damped else damped
}

internal fun jellyPanelOffset(rawOffset: Double, width: Double): Float {
    if (width <= 0 || rawOffset == 0.0) return 0f
    val fraction = (rawOffset / width).coerceIn(-1.0, 1.0)
    val x = abs(fraction)
    var low = 0.0
    var high = 1.0
    var parameter = x
    repeat(10) {
        val bezierX = parameter * parameter * (3 * (1 - parameter) * 0.58 + parameter)
        if (bezierX < x) low = parameter else high = parameter
        parameter = (low + high) / 2
    }
    val eased = parameter * parameter * (3 * (1 - parameter) + parameter)
    return ((if (fraction < 0) -4 else 4) * eased).toFloat()
}
