package de.felixlf.gradingscale2.entities.rubric

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeightRebalancerTest {

    @Test
    fun grammarExampleWithAccentsLocked() {
        val weights = listOf(0.25, 0.50, 0.25)
        val locks = listOf(true, false, false)

        val toSixty = WeightMath.rebalance(weights, locks, index = 1, value = 0.60)
        assertWeightsClose(listOf(0.25, 0.60, 0.15), toSixty)
        assertEquals(0.25, toSixty[0])

        assertWeightsClose(listOf(0.25, 0.75, 0.0), WeightMath.rebalance(weights, locks, index = 1, value = 0.95))
        assertWeightsClose(listOf(0.25, 0.0, 0.75), WeightMath.rebalance(weights, locks, index = 1, value = -0.10))

        assertClose(1.0, WeightMath.maxFor(weights, locks, index = 0))
        assertClose(0.75, WeightMath.maxFor(weights, locks, index = 1))
        assertClose(0.75, WeightMath.maxFor(weights, locks, index = 2))

        assertFalse(WeightMath.canChange(locks, index = 0))
        assertTrue(WeightMath.canChange(locks, index = 1))
        assertTrue(WeightMath.canChange(locks, index = 2))

        assertWeightsClose(listOf(0.25, 0.375, 0.375), WeightMath.splitEvenly(weights, locks))
    }

    @Test
    fun exactThirdsAndFloatingPointSumPrecision() {
        val splitThirds = WeightMath.splitEvenly(listOf(0.3, 0.4, 0.3))
        assertWeightsClose(listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0), splitThirds)
        assertEquals(splitThirds[0], splitThirds[1])
        assertEquals(splitThirds[1], splitThirds[2])

        val third = 1.0 / 3.0
        val rebalancedThirds = WeightMath.rebalance(
            listOf(third, third, third),
            listOf(true, false, false),
            index = 1,
            value = 0.5,
        )
        assertEquals(third, rebalancedThirds[0])
        assertWeightsClose(listOf(third, 0.5, 1.0 / 6.0), rebalancedThirds)

        val allLockedThirds = listOf(third, third, third)
        assertEquals(allLockedThirds, WeightMath.splitEvenly(allLockedThirds, listOf(true, true, true)))
        assertEquals(
            allLockedThirds,
            WeightMath.rebalance(allLockedThirds, listOf(true, true, true), index = 0, value = 0.8),
        )

        // 0.1 + 0.1 + 0.1 + 0.7 == 1.0000000000000002 in IEEE-754 binary64
        val ieeeOverOne = listOf(0.1, 0.1, 0.1, 0.7, 0.0)
        val fourLocked = listOf(true, true, true, true, false)
        assertEquals(listOf(0.1, 0.1, 0.1, 0.7, 0.0), WeightMath.splitEvenly(ieeeOverOne, fourLocked))
        assertEquals(
            listOf(0.1, 0.1, 0.1, 0.7, 0.0),
            WeightMath.rebalance(ieeeOverOne, fourLocked, index = 0, value = 0.5),
        )
        assertEquals(
            listOf(0.1, 0.1, 0.1, 0.7, 0.0),
            WeightMath.rebalance(ieeeOverOne, fourLocked, index = 4, value = 0.5),
        )
    }

    @Test
    fun grammarExampleWithOnlyOneUnlocked() {
        val weights = listOf(0.25, 0.50, 0.25)
        val locks = listOf(true, false, true)

        assertFalse(WeightMath.canChange(locks, index = 0))
        assertFalse(WeightMath.canChange(locks, index = 1))
        assertFalse(WeightMath.canChange(locks, index = 2))

        assertClose(0.50, WeightMath.maxFor(weights, locks, index = 1))
        assertWeightsClose(listOf(0.25, 0.50, 0.25), WeightMath.rebalance(weights, locks, index = 1, value = 0.70))
        assertWeightsClose(
            listOf(0.25, 0.50, 0.25),
            WeightMath.rebalance(listOf(0.25, 0.40, 0.25), locks, index = 1, value = 0.70),
        )
    }

    @Test
    fun splitEvenlyDefaultAndEdgeCases() {
        assertEquals(emptyList(), WeightMath.splitEvenly(emptyList()))
        assertEquals(listOf(1.0), WeightMath.splitEvenly(listOf(0.42)))
        assertEquals(listOf(1.0), WeightMath.splitEvenly(listOf(1.0), listOf(true)))
        assertEquals(listOf(0.6, 0.4), WeightMath.splitEvenly(listOf(0.6, 0.4), listOf(true, true)))
        assertWeightsClose(
            listOf(0.6, 0.4, 0.0),
            WeightMath.splitEvenly(listOf(0.6, 0.4, 0.1), listOf(true, true, false)),
        )
    }

    @Test
    fun rebalanceSingleUnlockedAndAllZeroOthers() {
        assertFalse(WeightMath.canChange(listOf(false), index = 0))
        assertFalse(WeightMath.canChange(listOf(true), index = 0))
        assertTrue(WeightMath.canChange(listOf(false, false), index = 0))
        assertClose(1.0, WeightMath.maxFor(listOf(1.0), listOf(false), index = 0))
        assertEquals(listOf(1.0), WeightMath.rebalance(listOf(1.0), listOf(false), index = 0, value = 0.20))
        assertWeightsClose(
            listOf(0.20, 0.60, 0.20),
            WeightMath.rebalance(listOf(0.0, 1.0, 0.0), listOf(false, false, false), index = 1, value = 0.60),
        )
    }

    @Test
    fun rebalanceOnLockedIndexAndBoundarySums() {
        val weights = listOf(0.25, 0.50, 0.25)
        val locks = listOf(true, false, false)

        assertWeightsClose(weights, WeightMath.rebalance(weights, locks, index = 0, value = 0.80))
        assertWeightsClose(
            listOf(0.25, 0.75 * (0.40 / 0.65), 0.75 * (0.25 / 0.65)),
            WeightMath.rebalance(listOf(0.25, 0.40, 0.25), locks, index = 0, value = 0.80),
        )
        assertEquals(
            listOf(0.6, 0.4),
            WeightMath.rebalance(listOf(0.6, 0.4), listOf(true, true), index = 0, value = 0.1),
        )
        assertEquals(
            listOf(1.0, 0.0),
            WeightMath.rebalance(listOf(1.0, 0.2), listOf(true, false), index = 0, value = 0.1),
        )
        assertEquals(
            listOf(1.0, 0.0),
            WeightMath.rebalance(listOf(1.0, 0.2), listOf(true, false), index = 1, value = 0.5),
        )
        assertEquals(0.0, WeightMath.maxFor(listOf(1.0, 0.0), listOf(true, false), index = 1))
        assertEquals(0.0, WeightMath.maxFor(listOf(1.2, 0.0), listOf(true, false), index = 1))
    }

    @Test
    fun extremeValuesNegativeZeroAndEpsilonBoundaries() {
        assertWeightsClose(
            listOf(1.0, 0.0),
            WeightMath.rebalance(listOf(0.5, 0.5), listOf(false, false), index = 0, value = Double.MAX_VALUE),
        )
        assertWeightsClose(
            listOf(0.5, 0.25, 0.25),
            WeightMath.rebalance(listOf(0.5, 1e308, 1e308), listOf(true, false, false), index = 0, value = 0.5),
        )

        assertEquals(
            listOf(0.0, 1.0),
            WeightMath.rebalance(listOf(0.5, 0.5), listOf(false, false), index = 0, value = -0.0),
        )
        assertEquals(
            listOf(-0.0, 1.0),
            WeightMath.rebalance(listOf(-0.0, 0.5), listOf(true, false), index = 0, value = 0.2),
        )
        assertEquals(
            listOf(-0.0, 0.5, 0.5),
            WeightMath.splitEvenly(listOf(-0.0, 0.4, 0.6), listOf(true, false, false)),
        )

        val validSlightlyOver = listOf(1.0 + 5e-10, 0.0)
        assertEquals(validSlightlyOver, WeightMath.splitEvenly(validSlightlyOver, listOf(true, true)))
        assertEquals(validSlightlyOver, WeightMath.splitEvenly(validSlightlyOver, listOf(true, false)))
        assertEquals(
            validSlightlyOver,
            WeightMath.rebalance(validSlightlyOver, listOf(true, false), index = 0, value = 0.5),
        )
        assertEquals(
            validSlightlyOver,
            WeightMath.rebalance(validSlightlyOver, listOf(true, false), index = 1, value = 0.5),
        )

        val validSlightlyUnder = listOf(1.0 - 5e-10)
        assertEquals(validSlightlyUnder, WeightMath.splitEvenly(validSlightlyUnder, listOf(true)))
        assertEquals(
            validSlightlyUnder,
            WeightMath.rebalance(validSlightlyUnder, listOf(true), index = 0, value = 0.5),
        )

        val overEpsilon = listOf(WeightMath.TOTAL + WeightMath.EPSILON, 0.0)
        for (attempt in listOf(
            { WeightMath.splitEvenly(overEpsilon, listOf(true, true)) },
            { WeightMath.splitEvenly(overEpsilon, listOf(true, false)) },
            { WeightMath.rebalance(overEpsilon, listOf(true, false), index = 0, value = 0.5) },
            { WeightMath.rebalance(overEpsilon, listOf(true, false), index = 1, value = 0.0) },
        )) {
            val ex = assertFailsWith<IllegalArgumentException> { attempt() }
            assertTrue(ex.message?.contains("locked weights sum") == true)
        }

        val underEpsilon = listOf(1.0 - 2e-9)
        for (attempt in listOf(
            { WeightMath.splitEvenly(underEpsilon, listOf(true)) },
            { WeightMath.rebalance(underEpsilon, listOf(true), index = 0, value = 0.5) },
        )) {
            val ex = assertFailsWith<IllegalArgumentException> { attempt() }
            assertTrue(ex.message?.contains("locked weights sum") == true)
        }
    }

    @Test
    fun preconditionsValidateLocksIndicesAndBounds() {
        assertEquals(
            listOf(0.0, 1.0),
            WeightMath.rebalance(listOf(0.0, 1.0), listOf(true, false), index = 1, value = 1.0),
        )
        assertEquals(listOf(0.5, 0.5), WeightMath.splitEvenly(listOf(0.0, 0.0), listOf(false, false)))
        assertClose(1.0, WeightMath.maxFor(listOf(0.0, 1.0), listOf(true, false), index = 1))

        assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(0.5, 0.5), listOf(false), index = 0, value = 0.4)
        }
        assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(0.5, 0.5), listOf(false, false), index = 2, value = 0.4)
        }
        assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(0.5, 0.5), listOf(false, false), index = -1, value = 0.4)
        }

        for (bad in listOf(-0.01, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> {
                WeightMath.rebalance(listOf(bad, 0.5), listOf(false, false), index = 1, value = 0.4)
            }
            assertFailsWith<IllegalArgumentException> {
                WeightMath.splitEvenly(listOf(bad, 0.5), listOf(false, false))
            }
            assertFailsWith<IllegalArgumentException> {
                WeightMath.maxFor(listOf(bad, 0.5), listOf(false, false), index = 0)
            }
        }

        for (badValue in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> {
                WeightMath.rebalance(listOf(0.5, 0.5), listOf(false, false), index = 0, value = badValue)
            }
        }

        val lockedRebalanceEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(0.6, 0.6), listOf(true, true), index = 1, value = 0.4)
        }
        assertTrue(lockedRebalanceEx.message?.contains("locked weights sum") == true)

        val lockedUnderSumRebalanceEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(0.4, 0.4), listOf(true, true), index = 0, value = 0.5)
        }
        assertTrue(lockedUnderSumRebalanceEx.message?.contains("locked weights sum") == true)

        val nearOneUnderSumEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(1.0 - 1e-5), listOf(true), index = 0, value = 1.0)
        }
        assertTrue(nearOneUnderSumEx.message?.contains("locked weights sum") == true)

        val singleLockedZeroEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(0.0), listOf(true), index = 0, value = 1.0)
        }
        assertTrue(singleLockedZeroEx.message?.contains("locked weights sum") == true)

        val lockedIndexEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(1.01, 0.0), listOf(true, false), index = 0, value = 0.1)
        }
        assertTrue(lockedIndexEx.message?.contains("locked weights sum") == true)

        val lockedOthersEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.rebalance(listOf(1.01, 0.0), listOf(true, false), index = 1, value = 0.1)
        }
        assertTrue(lockedOthersEx.message?.contains("locked weights sum") == true)

        assertFailsWith<IllegalArgumentException> {
            WeightMath.splitEvenly(listOf(0.5, 0.5), listOf(false))
        }
        val splitEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.splitEvenly(listOf(0.6, 0.5), listOf(true, true))
        }
        assertTrue(splitEx.message?.contains("locked weights sum") == true)

        val splitUnderSumEx = assertFailsWith<IllegalArgumentException> {
            WeightMath.splitEvenly(listOf(0.4, 0.4), listOf(true, true))
        }
        assertTrue(splitUnderSumEx.message?.contains("locked weights sum") == true)

        assertFailsWith<IllegalArgumentException> {
            WeightMath.maxFor(listOf(0.5, 0.5), listOf(false), index = 0)
        }
        assertFailsWith<IllegalArgumentException> {
            WeightMath.maxFor(listOf(0.5, 0.5), listOf(false, false), index = 2)
        }
        assertFailsWith<IllegalArgumentException> {
            WeightMath.canChange(listOf(false, false), index = -1)
        }
        assertFailsWith<IllegalArgumentException> {
            WeightMath.canChange(listOf(false, false), index = 2)
        }
    }

    @Test
    fun rebalancePropertyTests() {
        val random = Random(10_004)
        repeat(1000) {
            val size = random.nextInt(1, 12)
            val weights = WeightMath.scaledTo(List(size) { random.nextDouble(0.0, 1.0) }, WeightMath.TOTAL)
            val locks = List(size) { random.nextBoolean() }
            val index = random.nextInt(size)
            val requested = random.nextDouble(-0.5, 1.5)

            val result = WeightMath.rebalance(weights, locks, index, requested)
            assertEquals(size, result.size)
            assertClose(WeightMath.TOTAL, result.sum())
            assertTrue(result.all { it.isFinite() && it >= 0.0 })

            for (i in weights.indices) {
                if (locks[i]) {
                    assertEquals(weights[i], result[i])
                }
            }

            if (!WeightMath.canChange(locks, index)) {
                assertWeightsClose(weights, result)
            } else {
                val maxAllowed = WeightMath.maxFor(weights, locks, index)
                assertClose(requested.coerceIn(0.0, maxAllowed), result[index])
            }
        }
    }

    @Test
    fun splitEvenlyPropertyTests() {
        val random = Random(10_005)
        repeat(500) {
            val size = random.nextInt(1, 12)
            val weights = WeightMath.scaledTo(List(size) { random.nextDouble(0.0, 1.0) }, WeightMath.TOTAL)
            val locks = List(size) { random.nextBoolean() }

            val result = WeightMath.splitEvenly(weights, locks)
            assertEquals(size, result.size)
            assertClose(WeightMath.TOTAL, result.sum())
            assertTrue(result.all { it.isFinite() && it >= 0.0 })

            for (i in weights.indices) {
                if (locks[i]) {
                    assertEquals(weights[i], result[i])
                }
            }

            val unlockedValues = result.filterIndexed { i, _ -> !locks[i] }
            if (unlockedValues.isNotEmpty()) {
                val first = unlockedValues.first()
                for (v in unlockedValues) {
                    assertClose(first, v, tolerance = 1e-12)
                }
            }
        }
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
