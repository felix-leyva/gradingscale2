package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeightsDonutHitTesterTest {
    private val geometry = WeightsDonutGeometry.forSize(sizePx = 240f, isCompact = false)

    @Test
    fun circleFraction_mapsCardinalsAndNegativeTinyAngles() {
        assertEquals(0.0, WeightsDonutHitTester.circleFraction(0f, -10f), absoluteTolerance = 1e-6)
        assertEquals(0.25, WeightsDonutHitTester.circleFraction(10f, 0f), absoluteTolerance = 1e-6)
        assertEquals(0.5, WeightsDonutHitTester.circleFraction(0f, 10f), absoluteTolerance = 1e-6)
        assertEquals(0.75, WeightsDonutHitTester.circleFraction(-10f, 0f), absoluteTolerance = 1e-6)
        val tinyLeft = WeightsDonutHitTester.circleFraction(-1e-6f, -10f)
        assertTrue(tinyLeft > 0.9999 && tinyLeft < 1.0, "Expected tiny negative turn < 1.0, got $tinyLeft")
    }

    @Test
    fun unlockedHandles_linearBoundariesSkipLockedNeighbours() {
        assertTrue(WeightsDonutHitTester.unlockedHandles(persistentListOf(), persistentListOf()).isEmpty())
        assertTrue(WeightsDonutHitTester.unlockedHandles(persistentListOf(1.0), persistentListOf(false)).isEmpty())

        val twoUnlocked = WeightsDonutHitTester.unlockedHandles(
            weights = persistentListOf(0.30, 0.70),
            locks = persistentListOf(false, false),
        )
        assertEquals(1, twoUnlocked.size)
        assertEquals(0, twoUnlocked[0].leftIndex)
        assertEquals(1, twoUnlocked[0].rightIndex)
        assertEquals(0.30, twoUnlocked[0].boundaryFraction, absoluteTolerance = 1e-9)

        val distractorLockedFirst = WeightsDonutHitTester.unlockedHandles(
            weights = persistentListOf(0.20, 0.30, 0.50),
            locks = persistentListOf(true, false, false),
        )
        assertEquals(1, distractorLockedFirst.size)
        assertEquals(1, distractorLockedFirst[0].leftIndex)
        assertEquals(2, distractorLockedFirst[0].rightIndex)
        assertEquals(0.50, distractorLockedFirst[0].boundaryFraction, absoluteTolerance = 1e-9)

        assertTrue(
            WeightsDonutHitTester.unlockedHandles(
                weights = persistentListOf(0.30, 0.40, 0.30),
                locks = persistentListOf(true, true, true),
            ).isEmpty(),
        )
        assertTrue(
            WeightsDonutHitTester.unlockedHandles(
                weights = persistentListOf(0.30, 0.40, 0.30),
                locks = persistentListOf(false, true, false),
            ).isEmpty(),
        )
    }

    @Test
    fun rebalanceFromAngle_pairOnlyLinearClampAndSingleHandle() {
        val weights = persistentListOf(0.15, 0.25, 0.35, 0.25)
        val locks = persistentListOf(true, false, false, false)
        val handle = WeightsDonutHandle(leftIndex = 1, rightIndex = 2, boundaryFraction = 0.99)

        val dragged = WeightsDonutHitTester.rebalanceFromAngle(weights, locks, handle, targetFraction = 0.55)
        assertEquals(weights[0], dragged[0])
        assertEquals(weights[3], dragged[3])
        assertTrue(abs(dragged[1] - 0.40) <= WeightMath.EPSILON)
        assertTrue(abs(dragged[2] - 0.20) <= WeightMath.EPSILON)
        assertTrue(WeightMath.sumsToTotal(dragged))

        val clampedLow = WeightsDonutHitTester.rebalanceFromAngle(weights, locks, handle, targetFraction = 0.05)
        assertEquals(0.0, clampedLow[1])
        assertTrue(abs(clampedLow[2] - 0.60) <= WeightMath.EPSILON)

        val clampedHigh = WeightsDonutHitTester.rebalanceFromAngle(weights, locks, handle, targetFraction = 0.95)
        assertTrue(abs(clampedHigh[1] - 0.60) <= WeightMath.EPSILON)
        assertEquals(0.0, clampedHigh[2])

        val twoItems = persistentListOf(0.30, 0.70)
        val twoLocks = persistentListOf(false, false)
        val singleHandle = WeightsDonutHandle(leftIndex = 0, rightIndex = 1, boundaryFraction = 0.30)
        val movedTwo = WeightsDonutHitTester.rebalanceFromAngle(twoItems, twoLocks, singleHandle, targetFraction = 0.65)
        assertTrue(abs(movedTwo[0] - 0.65) <= WeightMath.EPSILON)
        assertTrue(abs(movedTwo[1] - 0.35) <= WeightMath.EPSILON)

        val zeroPair = persistentListOf(0.50, 0.0, 0.0, 0.50)
        val unchanged = WeightsDonutHitTester.rebalanceFromAngle(zeroPair, locks, handle, targetFraction = 0.60)
        assertEquals(zeroPair, unchanged)
    }

    @Test
    fun handleAt_respectsRingSlopAndChoosesNearestHandle() {
        val distractor = WeightsDonutHandle(leftIndex = 0, rightIndex = 1, boundaryFraction = 0.75)
        val target = WeightsDonutHandle(leftIndex = 1, rightIndex = 2, boundaryFraction = 0.25)
        val handles = persistentListOf(distractor, target)
        val slop = 10f

        assertNull(WeightsDonutHitTester.handleAt(handles, geometry, dx = 0f, dy = 0f, touchSlopPx = slop))
        assertNull(
            WeightsDonutHitTester.handleAt(
                handles = handles,
                geometry = geometry,
                dx = geometry.outerRadius + slop + 1f,
                dy = 0f,
                touchSlopPx = slop,
            ),
        )

        val exactBoundary = geometry.handleRadius + slop
        val hitExact = WeightsDonutHitTester.handleAt(
            handles = handles,
            geometry = geometry,
            dx = geometry.ringRadius,
            dy = exactBoundary,
            touchSlopPx = slop,
        )
        assertNotNull(hitExact)
        assertEquals(target, hitExact)
    }

    @Test
    fun sliceAt_handlesZeroWeightAndLastSliceEpsilon() {
        val weights = persistentListOf(0.0, 0.25, 0.75)
        val midRadius = geometry.ringRadius

        assertNull(WeightsDonutHitTester.sliceAt(weights, geometry, dx = 0f, dy = -(geometry.holeRadius - 1f)))
        assertNull(WeightsDonutHitTester.sliceAt(weights, geometry, dx = 0f, dy = -(geometry.outerRadius + 1f)))
        assertEquals(1, WeightsDonutHitTester.sliceAt(weights, geometry, dx = 0f, dy = -midRadius))
        val nearTopLeftFraction = WeightsDonutHitTester.circleFraction(dx = -1e-7f, dy = -midRadius)
        assertTrue(nearTopLeftFraction >= 1.0 - WeightsDonutHitTester.ANGULAR_EPSILON)
        assertEquals(2, WeightsDonutHitTester.sliceAt(weights, geometry, dx = -1e-7f, dy = -midRadius))
    }
}
