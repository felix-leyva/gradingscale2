package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.ui.geometry.Offset
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutHandle
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutSlice
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure geometry helpers isolated from Compose drawing for deterministic unit and mutation testing
 * across all four quadrants, 12-o'clock wrap-around, and locked-boundary exclusion.
 */
internal object WeightsDonutGeometry {
    private const val FULL_CIRCLE_DEGREES = 360f
    private const val TWELVE_OCLOCK_OFFSET_DEGREES = 90.0
    private const val FULL_CIRCLE_COVERAGE_TOLERANCE = 359.99
    private const val BOUNDARY_EPSILON_PX = 1e-3f

    /** Normalizes any finite degree angle into `[0, 360)`. */
    fun normalizeAngleDegrees(degrees: Float): Float {
        if (!degrees.isFinite()) return 0f
        val wrapped = ((degrees % FULL_CIRCLE_DEGREES) + FULL_CIRCLE_DEGREES) % FULL_CIRCLE_DEGREES
        return if (wrapped >= FULL_CIRCLE_DEGREES) 0f else wrapped
    }

    /** Converts pointer coordinates relative to donut center into clockwise degrees from 12 o'clock `[0, 360)`. */
    fun pointerAngleDegrees(
        center: Offset,
        pointer: Offset,
    ): Float {
        val dx = (pointer.x - center.x).toDouble()
        val dy = (pointer.y - center.y).toDouble()
        val rawDegrees = atan2(dy, dx) * (180.0 / PI) + TWELVE_OCLOCK_OFFSET_DEGREES
        return normalizeAngleDegrees(rawDegrees.toFloat())
    }

    /** Computes the ring position on [center] + [ringRadiusPx] for a clockwise [angleDegrees] from 12 o'clock. */
    fun handlePosition(
        center: Offset,
        ringRadiusPx: Float,
        angleDegrees: Float,
    ): Offset {
        val radians = (angleDegrees - TWELVE_OCLOCK_OFFSET_DEGREES) * (PI / 180.0)
        return Offset(
            x = center.x + (ringRadiusPx * cos(radians)).toFloat(),
            y = center.y + (ringRadiusPx * sin(radians)).toFloat(),
        )
    }

    /** Returns the index of the closest draggable handle within hit radius, or null if none match. */
    fun findHitHandleIndex(
        handles: ImmutableList<DonutHandle>,
        pointer: Offset,
        center: Offset,
        ringRadiusPx: Float,
        hitSlopPx: Float,
    ): Int? {
        if (handles.isEmpty() || ringRadiusPx <= 0f || hitSlopPx < 0f) return null
        val effectiveSlop = hitSlopPx + BOUNDARY_EPSILON_PX
        val maxDistanceSq = effectiveSlop * effectiveSlop
        return handles
            .mapIndexedNotNull { index, handle ->
                val handlePos = handlePosition(center, ringRadiusPx, handle.angleDegrees)
                val dx = pointer.x - handlePos.x
                val dy = pointer.y - handlePos.y
                val distanceSq = dx * dx + dy * dy
                if (distanceSq <= maxDistanceSq) {
                    IndexedDistance(index = index, distanceSq = distanceSq)
                } else {
                    null
                }
            }
            .minByOrNull { it.distanceSq }
            ?.index
    }

    /** Returns the slice index containing the tapped point on the ring, or null outside the ring. */
    fun findHitSliceIndex(
        slices: ImmutableList<DonutSlice>,
        pointer: Offset,
        center: Offset,
        innerRadiusPx: Float,
        outerRadiusPx: Float,
    ): Int? {
        if (slices.isEmpty() || outerRadiusPx <= 0f || outerRadiusPx < innerRadiusPx) return null
        val distance = hypot(pointer.x - center.x, pointer.y - center.y)
        if (distance < innerRadiusPx - BOUNDARY_EPSILON_PX || distance > outerRadiusPx + BOUNDARY_EPSILON_PX) {
            return null
        }

        val nonZeroSlices = slices.filter { it.sweepAngleDegrees > 0f }
        if (nonZeroSlices.isEmpty()) return null

        val angle = pointerAngleDegrees(center, pointer)
        val matched = nonZeroSlices.firstOrNull { slice ->
            normalizeAngleDegrees(angle - slice.startAngleDegrees) < slice.sweepAngleDegrees
        }?.index
        if (matched != null) return matched

        val totalSweep = nonZeroSlices.sumOf { it.sweepAngleDegrees.toDouble() }
        return if (totalSweep >= FULL_CIRCLE_COVERAGE_TOLERANCE) {
            nonZeroSlices.last().index
        } else {
            null
        }
    }

    /** Computes the clamped fraction `[0.0, pairTotal]` for the left slice of a dragged boundary. */
    fun computeDraggedLeftFraction(
        pointerAngleDegrees: Float,
        leftSliceStartDegrees: Float,
        pairTotalFraction: Double,
    ): Double {
        if (!pairTotalFraction.isFinite() || pairTotalFraction <= 0.0) return 0.0
        val clampedTotal = pairTotalFraction.coerceIn(0.0, 1.0)
        val pairSweepDegrees = (clampedTotal * FULL_CIRCLE_DEGREES).toFloat()
        val delta = normalizeAngleDegrees(pointerAngleDegrees - leftSliceStartDegrees)
        if (delta <= pairSweepDegrees) {
            return (delta / FULL_CIRCLE_DEGREES.toDouble()).coerceIn(0.0, clampedTotal)
        }
        val midOutside = pairSweepDegrees + (FULL_CIRCLE_DEGREES - pairSweepDegrees) / 2f
        return if (delta <= midOutside) clampedTotal else 0.0
    }

    private data class IndexedDistance(
        val index: Int,
        val distanceSq: Float,
    )
}
