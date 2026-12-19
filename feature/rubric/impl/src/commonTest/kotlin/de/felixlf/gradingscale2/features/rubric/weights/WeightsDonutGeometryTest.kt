package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.ui.geometry.Offset
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutHandle
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutSlice
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WeightsDonutGeometryTest {

    private val center = Offset(100f, 100f)

    @Test
    fun pointerAngleDegreesCoversAllFourQuadrantsAndTwelveOClockBoundaries() {
        assertEquals(0f, WeightsDonutGeometry.pointerAngleDegrees(center, Offset(100f, 50f)), 0.01f)
        assertEquals(90f, WeightsDonutGeometry.pointerAngleDegrees(center, Offset(150f, 100f)), 0.01f)
        assertEquals(180f, WeightsDonutGeometry.pointerAngleDegrees(center, Offset(100f, 150f)), 0.01f)
        assertEquals(270f, WeightsDonutGeometry.pointerAngleDegrees(center, Offset(50f, 100f)), 0.01f)

        val oneDegOffset = pointAt(center, radius = 100f, angleDegrees = 1f)
        val threeFiftyNineOffset = pointAt(center, radius = 100f, angleDegrees = 359f)
        assertEquals(1f, WeightsDonutGeometry.pointerAngleDegrees(center, oneDegOffset), 0.05f)
        assertEquals(359f, WeightsDonutGeometry.pointerAngleDegrees(center, threeFiftyNineOffset), 0.05f)

        assertEquals(0f, WeightsDonutGeometry.normalizeAngleDegrees(360f), 0.001f)
        assertEquals(359f, WeightsDonutGeometry.normalizeAngleDegrees(-1f), 0.001f)
        assertEquals(0f, WeightsDonutGeometry.normalizeAngleDegrees(Float.NaN), 0.001f)
    }

    @Test
    fun findHitHandleIndexDistinguishesDistractorsBoundariesAndCoincidentZeroHandles() {
        val ringRadius = 80f
        val hitSlop = 20f
        val handles = persistentListOf(
            DonutHandle(leftIndex = 0, rightIndex = 1, angleDegrees = 90f),
            DonutHandle(leftIndex = 1, rightIndex = 2, angleDegrees = 180f),
        )

        // Distractor handle at 90° sits before target handle at 180°
        val exactTargetPos = pointAt(center, ringRadius, 180f)
        assertEquals(
            1,
            WeightsDonutGeometry.findHitHandleIndex(handles, exactTargetPos, center, ringRadius, hitSlop),
        )

        // Exact hitSlop boundary hits; just outside misses
        val onBoundary = Offset(exactTargetPos.x + hitSlop, exactTargetPos.y)
        val outsideBoundary = Offset(exactTargetPos.x + hitSlop + 0.1f, exactTargetPos.y)
        assertEquals(
            1,
            WeightsDonutGeometry.findHitHandleIndex(handles, onBoundary, center, ringRadius, hitSlop),
        )
        assertNull(
            WeightsDonutGeometry.findHitHandleIndex(handles, outsideBoundary, center, ringRadius, hitSlop),
        )

        // Coincident 0% handles pick closest matching handle safely
        val coincidentHandles = persistentListOf(
            DonutHandle(leftIndex = 0, rightIndex = 1, angleDegrees = 90f),
            DonutHandle(leftIndex = 1, rightIndex = 2, angleDegrees = 180f),
            DonutHandle(leftIndex = 2, rightIndex = 3, angleDegrees = 180f),
        )
        assertEquals(
            1,
            WeightsDonutGeometry.findHitHandleIndex(coincidentHandles, exactTargetPos, center, ringRadius, hitSlop),
        )

        assertNull(
            WeightsDonutGeometry.findHitHandleIndex(persistentListOf(), exactTargetPos, center, ringRadius, hitSlop),
        )
        assertNull(
            WeightsDonutGeometry.findHitHandleIndex(handles, exactTargetPos, center, ringRadiusPx = 0f, hitSlop),
        )
        assertNull(
            WeightsDonutGeometry.findHitHandleIndex(handles, exactTargetPos, center, ringRadius, hitSlopPx = -1f),
        )
    }

    @Test
    fun findHitSliceIndexRespectsInnerOuterRadiusBoundariesAndTwelveOClockWrap() {
        val innerRadius = 50f
        val outerRadius = 90f
        val slices = persistentListOf(
            DonutSlice(0, "zero-distractor", 0f, 0f, 0, isFocused = false, isLocked = false),
            DonutSlice(1, "vocab", 0f, 108f, 30, isFocused = false, isLocked = false),
            DonutSlice(2, "grammar", 108f, 144f, 40, isFocused = true, isLocked = false),
            DonutSlice(3, "exec", 252f, 108f, 30, isFocused = false, isLocked = false),
        )

        // Radius boundaries
        assertNull(
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, innerRadius - 0.1f, 50f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
        assertNull(
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, outerRadius + 0.1f, 50f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
        assertEquals(
            1,
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, innerRadius, 50f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
        assertEquals(
            1,
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, outerRadius, 50f),
                center,
                innerRadius,
                outerRadius,
            ),
        )

        // Zero-sweep distractor at 0° does not steal taps from slice 1; target slice 3 at 300° hits cleanly
        assertEquals(
            1,
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, 70f, 0f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
        assertEquals(
            2,
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, 70f, 180f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
        assertEquals(
            3,
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, 70f, 359f),
                center,
                innerRadius,
                outerRadius,
            ),
        )

        // Partial slices missing coverage at 270° return null
        val partialSlices = persistentListOf(
            DonutSlice(0, "half", 0f, 180f, 50, isFocused = true, isLocked = false),
        )
        assertNull(
            WeightsDonutGeometry.findHitSliceIndex(
                partialSlices,
                pointAt(center, 70f, 270f),
                center,
                innerRadius,
                outerRadius,
            ),
        )

        // Empty slices, all-zero sweeps, and inverted radii return null
        assertNull(
            WeightsDonutGeometry.findHitSliceIndex(
                persistentListOf(),
                pointAt(center, 70f, 90f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
        assertNull(
            WeightsDonutGeometry.findHitSliceIndex(
                persistentListOf(DonutSlice(0, "z", 0f, 0f, 0, isFocused = true, isLocked = false)),
                pointAt(center, 70f, 90f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
        assertNull(
            WeightsDonutGeometry.findHitSliceIndex(
                slices,
                pointAt(center, 70f, 90f),
                center,
                innerRadiusPx = 90f,
                outerRadiusPx = 50f,
            ),
        )

        // Float rounding seam (sweeps sum to 359.995f >= 359.99f) falls back to last non-zero slice
        val seamSlices = persistentListOf(
            DonutSlice(0, "first", 0f, 180f, 50, isFocused = false, isLocked = false),
            DonutSlice(1, "last", 180f, 179.995f, 50, isFocused = true, isLocked = false),
        )
        assertEquals(
            1,
            WeightsDonutGeometry.findHitSliceIndex(
                seamSlices,
                pointAt(center, 70f, 359.997f),
                center,
                innerRadius,
                outerRadius,
            ),
        )
    }

    @Test
    fun computeDraggedLeftFractionHandlesBoundsAndTwelveOClockWrap() {
        // Pair wraps across 12 o'clock: [300°, 390°] == [300°, 30°]
        val wrapped = WeightsDonutGeometry.computeDraggedLeftFraction(
            pointerAngleDegrees = 15f,
            leftSliceStartDegrees = 300f,
            pairTotalFraction = 0.25,
        )
        assertEquals(75.0 / 360.0, wrapped, 1e-6)

        // Dragging backwards past leftStart across 12 o'clock clamps to 0.0 (does not jump to pairTotal)
        assertEquals(
            0.0,
            WeightsDonutGeometry.computeDraggedLeftFraction(
                pointerAngleDegrees = 355f,
                leftSliceStartDegrees = 10f,
                pairTotalFraction = 0.30,
            ),
            1e-9,
        )

        // Dragging forward past pair end clamps to pairTotalFraction
        assertEquals(
            0.30,
            WeightsDonutGeometry.computeDraggedLeftFraction(
                pointerAngleDegrees = 130f,
                leftSliceStartDegrees = 10f,
                pairTotalFraction = 0.30,
            ),
            1e-9,
        )

        // Degenerate inputs clamp cleanly
        assertEquals(0.0, WeightsDonutGeometry.computeDraggedLeftFraction(45f, 0f, 0.0), 1e-9)
        assertEquals(0.0, WeightsDonutGeometry.computeDraggedLeftFraction(45f, 0f, Double.NaN), 1e-9)
    }

    private fun pointAt(
        origin: Offset,
        radius: Float,
        angleDegrees: Float,
    ): Offset {
        val rad = (angleDegrees - 90.0) * (PI / 180.0)
        return Offset(
            x = origin.x + (radius * cos(rad)).toFloat(),
            y = origin.y + (radius * sin(rad)).toFloat(),
        )
    }
}
