package de.felixlf.gradingscale2.entities.rubric

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeightMathWorkflowTest {

    @Test
    fun mixedOperationSequencesPreserveInvariants() {
        val random = Random(10_006)
        repeat(200) {
            var weights = listOf(1.0)
            var locks = listOf(false)

            repeat(25) {
                when (random.nextInt(5)) {
                    0 -> {
                        weights = WeightMath.makeRoom(weights)
                        locks = locks + false
                    }
                    1 -> {
                        if (weights.size > 1) {
                            val removeIdx = random.nextInt(weights.size)
                            weights = WeightMath.fill(weights.filterIndexed { i, _ -> i != removeIdx })
                            locks = locks.filterIndexed { i, _ -> i != removeIdx }
                        }
                    }
                    2 -> {
                        val toggleIdx = random.nextInt(locks.size)
                        locks = locks.mapIndexed { i, locked -> if (i == toggleIdx) !locked else locked }
                    }
                    3 -> {
                        val index = random.nextInt(weights.size)
                        val requested = random.nextDouble(-0.2, 1.2)
                        val before = weights
                        val maxAllowed = WeightMath.maxFor(weights, locks, index)
                        val changeable = WeightMath.canChange(locks, index)
                        weights = WeightMath.rebalance(weights, locks, index, requested)
                        for (i in weights.indices) {
                            if (locks[i]) assertEquals(before[i], weights[i])
                        }
                        if (!changeable) {
                            assertWeightsClose(before, weights)
                        } else {
                            assertClose(requested.coerceIn(0.0, maxAllowed), weights[index])
                        }
                    }
                    else -> {
                        val before = weights
                        weights = WeightMath.splitEvenly(weights, locks)
                        for (i in weights.indices) {
                            if (locks[i]) assertEquals(before[i], weights[i])
                        }
                    }
                }

                assertEquals(weights.size, locks.size)
                assertClose(WeightMath.TOTAL, weights.sum())
                // Every rebalanced split must also satisfy the domain's sum invariant (Criterion/Rubric init).
                assertTrue(WeightMath.sumsToTotal(weights))
                assertTrue(weights.all { it.isFinite() && it >= 0.0 })
            }
        }
    }

    @Test
    fun sumsToTotalAcceptsThirdsAndRejectsBeyondEpsilon() {
        val third = 1.0 / 3.0
        assertTrue(WeightMath.sumsToTotal(listOf(third, third, third)))
        assertTrue(WeightMath.sumsToTotal(listOf(0.5, 0.5)))
        assertTrue(WeightMath.sumsToTotal(listOf(1.0)))
        assertTrue(WeightMath.sumsToTotal(listOf(0.0, 1.0)))
        assertTrue(WeightMath.sumsToTotal(listOf(1.0 + 0.5e-9)))
        assertFalse(WeightMath.sumsToTotal(listOf(1.0 + 2e-9)))
        assertTrue(WeightMath.sumsToTotal(listOf(1.0 - 0.5e-9)))
        assertFalse(WeightMath.sumsToTotal(listOf(1.0 - 2e-9)))
        assertFalse(WeightMath.sumsToTotal(listOf(0.3, 0.3, 0.3)))
        // An empty split sums to 0.0, so it is not a complete split.
        assertFalse(WeightMath.sumsToTotal(emptyList()))
    }

    private fun assertWeightsClose(expected: List<Double>, actual: List<Double>) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertClose(expected[i], actual[i])
        }
    }

    private fun assertClose(expected: Double, actual: Double, tolerance: Double = WeightMath.EPSILON) {
        assertTrue(
            abs(expected - actual) <= tolerance,
            "Expected $expected ± $tolerance, got $actual",
        )
    }
}
