package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutHandle
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutSlice
import kotlinx.collections.immutable.ImmutableList

private const val FULL_CIRCLE_DEGREES = 360.0

/**
 * Handles touch/mouse slice tap-to-focus and unlocked boundary handle dragging on a stable
 * `pointerInput(Unit)` block so mid-drag state recompositions never cancel active drags.
 */
@Composable
internal fun Modifier.weightsDonutGestures(
    slices: ImmutableList<DonutSlice>,
    handles: ImmutableList<DonutHandle>,
    focusedStrokeWidth: Dp,
    handleHitSlop: Dp,
    onFocusSlice: (Int) -> Unit,
    onDragBoundary: (leftIndex: Int, newLeftFraction: Double) -> Unit,
): Modifier {
    val density = LocalDensity.current
    val latestSlices by rememberUpdatedState(slices)
    val latestHandles by rememberUpdatedState(handles)
    val latestOnFocusSlice by rememberUpdatedState(onFocusSlice)
    val latestOnDragBoundary by rememberUpdatedState(onDragBoundary)

    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val center = Offset(size.width / 2f, size.height / 2f)
            val focusedStrokePx = with(density) { focusedStrokeWidth.toPx() }
            val ringRadius = minOf(size.width, size.height) * DONUT_RING_RADIUS_RATIO
            val innerRadius = (ringRadius - focusedStrokePx / 2f).coerceAtLeast(0f)
            val outerRadius = ringRadius + focusedStrokePx / 2f
            val hitSlopPx = with(density) { handleHitSlop.toPx() }

            val hitHandleIndex = WeightsDonutGeometry.findHitHandleIndex(
                handles = latestHandles,
                pointer = down.position,
                center = center,
                ringRadiusPx = ringRadius,
                hitSlopPx = hitSlopPx,
            )
            if (hitHandleIndex != null) {
                val handle = latestHandles.getOrNull(hitHandleIndex) ?: return@awaitEachGesture
                val leftSlice = latestSlices.getOrNull(handle.leftIndex) ?: return@awaitEachGesture
                val rightSlice = latestSlices.getOrNull(handle.rightIndex) ?: return@awaitEachGesture
                val leftStartDegrees = leftSlice.startAngleDegrees
                val pairTotalFraction = (
                    (leftSlice.sweepAngleDegrees + rightSlice.sweepAngleDegrees) /
                        FULL_CIRCLE_DEGREES
                    ).coerceIn(0.0, 1.0)
                down.consume()
                latestOnFocusSlice(handle.leftIndex)
                drag(down.id) { change ->
                    val angle = WeightsDonutGeometry.pointerAngleDegrees(center, change.position)
                    val newLeftFraction = WeightsDonutGeometry.computeDraggedLeftFraction(
                        pointerAngleDegrees = angle,
                        leftSliceStartDegrees = leftStartDegrees,
                        pairTotalFraction = pairTotalFraction,
                    )
                    latestOnDragBoundary(handle.leftIndex, newLeftFraction)
                    change.consume()
                }
            } else {
                val up = waitForUpOrCancellation()
                if (up != null) {
                    WeightsDonutGeometry.findHitSliceIndex(
                        slices = latestSlices,
                        pointer = up.position,
                        center = center,
                        innerRadiusPx = innerRadius,
                        outerRadiusPx = outerRadius,
                    )?.let { sliceIndex ->
                        up.consume()
                        latestOnFocusSlice(sliceIndex)
                    }
                }
            }
        }
    }
}
