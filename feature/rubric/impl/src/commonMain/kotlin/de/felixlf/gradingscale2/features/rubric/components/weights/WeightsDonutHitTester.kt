package de.felixlf.gradingscale2.features.rubric.components.weights

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure geometry helper keeping touch hit-testing and linear angle-to-weight projection unit-testable
 * without a Compose runtime. Slice `0` is anchored at 12 o'clock (`-90°`), with no wrap-around handle.
 */
internal object WeightsDonutHitTester {
    /** Epsilon matching `GradeShareHitTester` to avoid dead gaps from IEEE-754 cumulative sums. */
    const val ANGULAR_EPSILON: Double = 1e-9

    private const val FULL_TURN_RADIANS = 2.0 * PI

    /** Returns `0.0..<1.0` clockwise turns from 12 o'clock for screen-space vector ([dx], [dy]). */
    fun circleFraction(
        dx: Float,
        dy: Float,
    ): Double {
        val turns = atan2(dx.toDouble(), -dy.toDouble()) / FULL_TURN_RADIANS
        // Shifting into 0.0..2.0 before remainder keeps tiny negative turns from rounding up to 1.0.
        return (turns % 1.0 + 1.0) % 1.0
    }

    /** Returns handles only between adjacent unlocked siblings `i` and `i + 1` (`0 until size - 1`). */
    fun unlockedHandles(
        weights: ImmutableList<Double>,
        locks: ImmutableList<Boolean>,
    ): ImmutableList<WeightsDonutHandle> {
        if (weights.size < 2 || locks.size != weights.size) return persistentListOf()
        val cumulativeEnds = weights.runningFold(0.0) { total, weight -> total + weight }
        return (0 until weights.size - 1)
            .filter { leftIndex -> !locks[leftIndex] && !locks[leftIndex + 1] }
            .map { leftIndex ->
                WeightsDonutHandle(
                    leftIndex = leftIndex,
                    rightIndex = leftIndex + 1,
                    boundaryFraction = cumulativeEnds[leftIndex + 1].coerceIn(0.0, 1.0 - ANGULAR_EPSILON),
                )
            }
            .toImmutableList()
    }

    /** Returns the closest handle within [touchSlopPx], or `null` if outside ring/slop bounds. */
    fun handleAt(
        handles: ImmutableList<WeightsDonutHandle>,
        geometry: WeightsDonutGeometry,
        dx: Float,
        dy: Float,
        touchSlopPx: Float,
    ): WeightsDonutHandle? {
        val radialDistance = hypot(dx, dy)
        if (radialDistance < geometry.holeRadius || radialDistance > geometry.outerRadius + touchSlopPx) {
            return null
        }
        val maxHitDistance = geometry.handleRadius + touchSlopPx
        return handles
            .map { handle -> HandleCandidate(handle = handle, distance = distanceToHandle(handle, geometry, dx, dy)) }
            .filter { candidate -> candidate.distance <= maxHitDistance }
            .minByOrNull { candidate -> candidate.distance }
            ?.handle
    }

    /** Returns the slice index under ([dx], [dy]) inside the donut ring, or `null` in hole/outside. */
    fun sliceAt(
        weights: ImmutableList<Double>,
        geometry: WeightsDonutGeometry,
        dx: Float,
        dy: Float,
    ): Int? {
        val distance = hypot(dx, dy)
        if (distance < geometry.holeRadius || distance > geometry.outerRadius) return null
        val fraction = circleFraction(dx, dy)
        val spans = buildWeightedSpans(weights)
        return spans
            .firstOrNull { span -> fraction >= span.start - ANGULAR_EPSILON && fraction < span.end - ANGULAR_EPSILON }
            ?.index
            ?: spans.lastOrNull()?.takeIf { span -> fraction >= span.start - ANGULAR_EPSILON }?.index
    }

    /**
     * Projects dragged [targetFraction] onto [handle]'s adjacent pair sum using current [weights]
     * (never stale `handle.boundaryFraction`), keeping all non-neighbour slices bit-identical.
     */
    fun rebalanceFromAngle(
        weights: ImmutableList<Double>,
        locks: ImmutableList<Boolean>,
        handle: WeightsDonutHandle,
        targetFraction: Double,
    ): ImmutableList<Double> {
        val leftIndex = handle.leftIndex
        val rightIndex = handle.rightIndex
        if (leftIndex !in weights.indices || rightIndex !in weights.indices || rightIndex != leftIndex + 1) {
            return weights
        }
        if (locks[leftIndex] || locks[rightIndex]) return weights
        val startFraction = weights.take(leftIndex).sum()
        val pairSum = weights[leftIndex] + weights[rightIndex]
        if (pairSum <= 0.0) return weights
        val leftWeight = (targetFraction - startFraction).coerceIn(0.0, pairSum)
        return WeightsEditorPercentMath.rebalancePair(
            weights = weights,
            locks = locks,
            leftIndex = leftIndex,
            rightIndex = rightIndex,
            leftWeight = leftWeight,
        )
    }

    private fun distanceToHandle(
        handle: WeightsDonutHandle,
        geometry: WeightsDonutGeometry,
        dx: Float,
        dy: Float,
    ): Float {
        val angleRadians = handle.boundaryFraction * FULL_TURN_RADIANS
        val handleX = (sin(angleRadians) * geometry.ringRadius).toFloat()
        val handleY = (-cos(angleRadians) * geometry.ringRadius).toFloat()
        return hypot(dx - handleX, dy - handleY)
    }

    private fun buildWeightedSpans(weights: ImmutableList<Double>): List<SliceSpan> {
        val cumulativeStarts = weights.runningFold(0.0) { total, weight -> total + weight }
        return weights.mapIndexedNotNull { index, weight ->
            if (weight > 0.0) {
                SliceSpan(index = index, start = cumulativeStarts[index], end = cumulativeStarts[index + 1])
            } else {
                null
            }
        }
    }

    private data class HandleCandidate(
        val handle: WeightsDonutHandle,
        val distance: Float,
    )

    private data class SliceSpan(
        val index: Int,
        val start: Double,
        val end: Double,
    )
}
