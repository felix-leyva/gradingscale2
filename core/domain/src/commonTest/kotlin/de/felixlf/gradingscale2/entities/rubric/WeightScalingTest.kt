package de.felixlf.gradingscale2.entities.rubric

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WeightScalingTest {

    @Test
    fun mainCriteriaFillAndMakeRoomExamples() {
        assertWeightsClose(listOf(0.5, 0.5), WeightMath.fill(listOf(0.3, 0.3)))
        assertWeightsClose(listOf(3.0 / 7.0, 4.0 / 7.0), WeightMath.fill(listOf(0.3, 0.4)))
        assertWeightsClose(listOf(1.0 / 3.0, 2.0 / 3.0), WeightMath.fill(listOf(0.25, 0.50)))

        assertEquals(listOf(1.0), WeightMath.makeRoom(emptyList()))
        assertWeightsClose(listOf(0.5, 0.5), WeightMath.makeRoom(listOf(1.0)))

        val thirds = WeightMath.makeRoom(listOf(0.5, 0.5))
        assertWeightsClose(listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0), thirds)
        assertEquals(thirds[0], thirds[1])
        assertClose(thirds[1], thirds[2], tolerance = 1e-15)

        assertWeightsClose(
            listOf(0.4, 4.0 / 15.0, 1.0 / 3.0),
            WeightMath.makeRoom(listOf(0.6, 0.4)),
        )
        assertWeightsClose(
            listOf(0.225, 0.3, 0.225, 0.25),
            WeightMath.makeRoom(listOf(0.3, 0.4, 0.3)),
        )
    }

    @Test
    fun emptyAndSingleItemScaling() {
        assertEquals(emptyList(), WeightMath.scaledTo(emptyList(), 1.0))
        assertEquals(emptyList(), WeightMath.scaledTo(emptyList(), 0.0))
        assertEquals(emptyList(), WeightMath.fill(emptyList()))

        assertEquals(listOf(1.0), WeightMath.fill(listOf(0.42)))
        assertEquals(listOf(1.0), WeightMath.fill(listOf(0.0)))
        assertEquals(listOf(0.0), WeightMath.scaledTo(listOf(0.42), target = 0.0))
    }

    @Test
    fun allZeroTargetZeroAndLargeCriterionCount() {
        assertEquals(listOf(0.0, 0.0, 0.0), WeightMath.scaledTo(listOf(0.3, 0.4, 0.3), target = 0.0))
        assertEquals(listOf(0.0, 0.0), WeightMath.scaledTo(listOf(0.0, 0.0), target = 0.0))
        assertEquals(listOf(0.5, 0.5), WeightMath.scaledTo(listOf(0.0, 0.0), target = 1.0))

        val zeroThirds = WeightMath.scaledTo(listOf(0.0, 0.0, 0.0), target = 1.0)
        assertWeightsClose(listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0), zeroThirds)
        assertEquals(zeroThirds[0], zeroThirds[1])
        assertEquals(zeroThirds[1], zeroThirds[2])

        assertWeightsClose(listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0), WeightMath.fill(listOf(0.0, 0.0, 0.0)))
        assertWeightsClose(listOf(0.25, 0.25, 0.25, 0.25), WeightMath.makeRoom(listOf(0.0, 0.0, 0.0)))

        val twoHundredOne = WeightMath.makeRoom(List(200) { 0.0 })
        assertEquals(201, twoHundredOne.size)
        assertClose(1.0 / 201.0, twoHundredOne.last())
        assertClose(1.0, twoHundredOne.sum())
    }

    @Test
    fun extremeOverflowAndNegativeZeroHandling() {
        assertEquals(listOf(1.0), WeightMath.fill(listOf(Double.MAX_VALUE)))
        assertEquals(
            listOf(0.5 * Double.MAX_VALUE, 0.5 * Double.MAX_VALUE),
            WeightMath.scaledTo(listOf(0.5, 0.5), target = Double.MAX_VALUE),
        )
        assertWeightsClose(
            listOf(0.5, 0.5),
            WeightMath.scaledTo(listOf(Double.MAX_VALUE, Double.MAX_VALUE), target = 1.0),
        )
        assertWeightsClose(
            listOf(0.75, 0.25),
            WeightMath.fill(listOf(Double.MAX_VALUE, Double.MAX_VALUE / 3.0)),
        )
        assertWeightsClose(
            listOf(0.5, 0.5, 0.0),
            WeightMath.fill(listOf(Double.MAX_VALUE, Double.MAX_VALUE, 1.0)),
        )
        assertWeightsClose(
            listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0),
            WeightMath.makeRoom(listOf(1e308, 1e308)),
        )

        assertEquals(listOf(0.0, 1.0), WeightMath.scaledTo(listOf(-0.0, 0.5), target = 1.0))
        assertEquals(listOf(0.0, 0.0), WeightMath.scaledTo(listOf(0.5, 0.5), target = -0.0))
        assertEquals(listOf(0.0, 0.0), WeightMath.scaledTo(listOf(0.0, 0.0), target = -0.0))
    }

    @Test
    fun preconditionsValidateFiniteNonNegativeInputs() {
        assertEquals(listOf(0.0, 1.0), WeightMath.scaledTo(listOf(0.0, 0.5), target = 1.0))
        assertEquals(listOf(0.0, 1.0), WeightMath.fill(listOf(0.0, 0.5)))
        assertWeightsClose(listOf(0.0, 2.0 / 3.0, 1.0 / 3.0), WeightMath.makeRoom(listOf(0.0, 1.0)))

        assertFailsWith<IllegalArgumentException> { WeightMath.scaledTo(listOf(0.5, 0.5), target = -0.01) }
        assertFailsWith<IllegalArgumentException> { WeightMath.scaledTo(listOf(0.5, 0.5), target = Double.NaN) }
        assertFailsWith<IllegalArgumentException> {
            WeightMath.scaledTo(listOf(0.5, 0.5), target = Double.POSITIVE_INFINITY)
        }
        assertFailsWith<IllegalArgumentException> {
            WeightMath.scaledTo(listOf(0.5, 0.5), target = Double.NEGATIVE_INFINITY)
        }

        for (bad in listOf(-0.01, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> { WeightMath.scaledTo(listOf(bad, 0.5), target = 1.0) }
            assertFailsWith<IllegalArgumentException> { WeightMath.fill(listOf(bad, 0.5)) }
            assertFailsWith<IllegalArgumentException> { WeightMath.makeRoom(listOf(bad, 0.5)) }
        }
    }

    @Test
    fun scaledToPropertyTests() {
        val random = Random(10_001)
        repeat(500) {
            val size = random.nextInt(1, 16)
            val weights = List(size) { random.nextDouble(0.0, 2.0) }
            val target = random.nextDouble(0.0, 3.0)

            val result = WeightMath.scaledTo(weights, target)
            assertEquals(size, result.size)
            assertClose(target, result.sum())
            assertTrue(result.all { it.isFinite() && it >= 0.0 })

            val total = weights.sum()
            if (total > 0.0) {
                for (i in weights.indices) {
                    assertClose((weights[i] / total) * target, result[i])
                }
            }
        }
    }

    @Test
    fun fillPropertyTests() {
        val random = Random(10_002)
        repeat(500) {
            val size = random.nextInt(1, 16)
            val weights = List(size) { random.nextDouble(0.0, 1.0) }

            val result = WeightMath.fill(weights)
            assertEquals(size, result.size)
            assertClose(WeightMath.TOTAL, result.sum())
            assertTrue(result.all { it.isFinite() && it >= 0.0 })
        }
    }

    @Test
    fun makeRoomPropertyTests() {
        val random = Random(10_003)
        repeat(500) {
            val size = random.nextInt(0, 20)
            val weights = if (size == 0) {
                emptyList()
            } else {
                WeightMath.scaledTo(List(size) { random.nextDouble(0.0, 1.0) }, WeightMath.TOTAL)
            }

            val result = WeightMath.makeRoom(weights)
            assertEquals(size + 1, result.size)
            assertClose(WeightMath.TOTAL, result.sum())
            assertTrue(result.all { it.isFinite() && it >= 0.0 })
            assertClose(WeightMath.TOTAL / (size + 1), result.last())
        }

        var current = emptyList<Double>()
        repeat(20) { step ->
            current = WeightMath.makeRoom(current)
            assertEquals(step + 1, current.size)
            assertClose(WeightMath.TOTAL, current.sum())
            assertTrue(current.all { it.isFinite() && it >= 0.0 })
            val expectedEqual = WeightMath.TOTAL / (step + 1)
            for (w in current) {
                assertClose(expectedEqual, w)
            }
        }
    }

    @Test
    fun toIntegerPercentagesHandlesExactRemaindersWrapAroundAndPreconditions() {
        assertEquals(emptyList(), WeightMath.toIntegerPercentages(emptyList()))
        assertEquals(emptyList(), WeightMath.toIntegerPercentages(emptyList(), total = 0))
        assertEquals(listOf(100), WeightMath.toIntegerPercentages(listOf(1.0)))
        assertEquals(listOf(40, 60), WeightMath.toIntegerPercentages(listOf(0.4, 0.6)))
        assertEquals(listOf(0, 0), WeightMath.toIntegerPercentages(listOf(0.5, 0.5), total = 0))
        assertEquals(listOf(34, 33, 33), WeightMath.toIntegerPercentages(listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0)))
        assertEquals(listOf(33, 34, 33), WeightMath.toIntegerPercentages(listOf(0.334, 0.336, 0.330)))
        assertEquals(listOf(23, 30, 22, 25), WeightMath.toIntegerPercentages(listOf(0.225, 0.3, 0.225, 0.25)))
        assertEquals(listOf(26, 26, 24, 24), WeightMath.toIntegerPercentages(listOf(0.255, 0.255, 0.245, 0.245)))

        // Multi-pass positive remainder wrap-around (full rounds + unsorted fractional extra)
        assertEquals(listOf(50, 50), WeightMath.toIntegerPercentages(listOf(0.0, 0.0)))
        assertEquals(listOf(50, 50), WeightMath.toIntegerPercentages(listOf(0.1, 0.1)))
        assertEquals(listOf(33, 34, 33), WeightMath.toIntegerPercentages(listOf(0.251, 0.259, 0.250)))

        // Negative remainder (sum > 1.0) removes from smallest fractional parts first, skipping zeros
        assertEquals(listOf(50, 50), WeightMath.toIntegerPercentages(listOf(0.511, 0.509)))
        assertEquals(listOf(51, 49), WeightMath.toIntegerPercentages(listOf(0.519, 0.501)))
        assertEquals(listOf(0, 100), WeightMath.toIntegerPercentages(listOf(0.0, 1.02)))
        assertEquals(listOf(0, 100), WeightMath.toIntegerPercentages(listOf(0.02, 1.08)))
        assertEquals(listOf(0, 51, 49), WeightMath.toIntegerPercentages(listOf(0.01, 0.529, 0.511)))
        assertEquals(listOf(50, 50), WeightMath.toIntegerPercentages(listOf(0.6, 0.6)))

        // Exact capacity boundary accepted; overflow / multi-element capacity boundary rejected
        assertEquals(listOf(1), WeightMath.toIntegerPercentages(listOf(Int.MAX_VALUE.toDouble()), total = 1))

        // Preconditions
        assertFailsWith<IllegalArgumentException> { WeightMath.toIntegerPercentages(emptyList(), total = -1) }
        assertFailsWith<IllegalArgumentException> { WeightMath.toIntegerPercentages(listOf(0.5, 0.5), total = -1) }
        assertFailsWith<IllegalArgumentException> { WeightMath.toIntegerPercentages(listOf(1e308, 0.0), total = 100) }
        assertFailsWith<IllegalArgumentException> { WeightMath.toIntegerPercentages(listOf(1.5e7, 0.0), total = 100) }
        for (bad in listOf(-0.01, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1e20)) {
            assertFailsWith<IllegalArgumentException> { WeightMath.toIntegerPercentages(listOf(bad, 0.5)) }
        }

        // Randomized invariant check
        val random = Random(14_001)
        repeat(500) {
            val count = random.nextInt(1, 12)
            val raw = List(count) { random.nextDouble(0.0, 100.0) }
            val sum = raw.sum().takeIf { it > 0.0 } ?: 1.0
            val normalized = raw.map { it / sum }
            val ints = WeightMath.toIntegerPercentages(normalized)
            assertEquals(count, ints.size)
            assertEquals(100, ints.sum())
            assertTrue(ints.all { it in 0..100 })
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
