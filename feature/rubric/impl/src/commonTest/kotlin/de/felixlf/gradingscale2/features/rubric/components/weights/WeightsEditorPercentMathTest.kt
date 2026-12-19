package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeightsEditorPercentMathTest {
    @Test
    fun fractionToWholePercent_handlesBoundariesAndThirds() {
        assertEquals(0, WeightsEditorPercentMath.fractionToWholePercent(0.0))
        assertEquals(0, WeightsEditorPercentMath.fractionToWholePercent(-0.0))
        assertEquals(100, WeightsEditorPercentMath.fractionToWholePercent(1.0))
        assertEquals(33, WeightsEditorPercentMath.fractionToWholePercent(1.0 / 3.0))
        assertEquals(30, WeightsEditorPercentMath.fractionToWholePercent(0.295))
        assertEquals(29, WeightsEditorPercentMath.fractionToWholePercent(0.294))
        assertEquals(100, WeightsEditorPercentMath.fractionToWholePercent(1.2))
        assertEquals(0, WeightsEditorPercentMath.fractionToWholePercent(-0.2))
    }

    @Test
    fun wholePercentToFraction_clampsBounds() {
        assertEquals(0.0, WeightsEditorPercentMath.wholePercentToFraction(0))
        assertEquals(0.75, WeightsEditorPercentMath.wholePercentToFraction(75))
        assertEquals(1.0, WeightsEditorPercentMath.wholePercentToFraction(100))
        assertEquals(0.0, WeightsEditorPercentMath.wholePercentToFraction(-5))
        assertEquals(1.0, WeightsEditorPercentMath.wholePercentToFraction(150))
    }

    @Test
    fun maxPercentFor_guardsIeee754UnderflowAndDistractors() {
        val underflowWeights = persistentListOf(0.50, 0.29, 0.21)
        val underflowLocks = persistentListOf(false, true, false)
        val underflowMax = WeightsEditorPercentMath.maxPercentFor(underflowWeights, underflowLocks, index = 2)
        assertEquals(71, underflowMax)
        assertEquals(29, WeightsEditorPercentMath.lockedPercentFor(underflowMax))

        val quarterWeights = persistentListOf(0.10, 0.25, 0.40, 0.25)
        val quarterLocks = persistentListOf(false, true, false, false)
        val quarterMax = WeightsEditorPercentMath.maxPercentFor(quarterWeights, quarterLocks, index = 2)
        assertEquals(75, quarterMax)
        assertEquals(25, WeightsEditorPercentMath.lockedPercentFor(quarterMax))
        assertEquals(100, quarterMax + WeightsEditorPercentMath.lockedPercentFor(quarterMax))

        val thirds = persistentListOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0)
        val thirdLocks = persistentListOf(true, false, false)
        assertEquals(33, WeightsEditorPercentMath.fractionToWholePercent(thirds[0]))
        val thirdMax = WeightsEditorPercentMath.maxPercentFor(thirds, thirdLocks, index = 1)
        val thirdLocked = WeightsEditorPercentMath.lockedPercentFor(thirdMax)
        assertEquals(66, thirdMax)
        assertEquals(34, thirdLocked)
        assertEquals(100, thirdMax + thirdLocked)

        val zeroAvailableWeights = persistentListOf(0.40, 0.60, 0.0)
        val zeroAvailableLocks = persistentListOf(true, true, false)
        val zeroMax = WeightsEditorPercentMath.maxPercentFor(zeroAvailableWeights, zeroAvailableLocks, index = 2)
        assertEquals(0, zeroMax)
        assertEquals(100, WeightsEditorPercentMath.lockedPercentFor(zeroMax))

        val allOthersLocked = persistentListOf(0.30, 0.20, 0.50)
        val allOthersLocks = persistentListOf(true, true, false)
        assertEquals(50, WeightsEditorPercentMath.maxPercentFor(allOthersLocked, allOthersLocks, index = 2))
    }

    @Test
    fun validateWholePercentInput_distinguishesErrorsAndBoundaries() {
        assertEquals(
            WeightsEditorFieldValidation.Valid(0),
            WeightsEditorPercentMath.validateWholePercentInput("0", maxPercent = 75, lockedPercent = 25),
        )
        assertEquals(
            WeightsEditorFieldValidation.Valid(75),
            WeightsEditorPercentMath.validateWholePercentInput("75", maxPercent = 75, lockedPercent = 25),
        )
        assertEquals(
            WeightsEditorFieldValidation.Valid(50),
            WeightsEditorPercentMath.validateWholePercentInput(" 50 ", maxPercent = 75, lockedPercent = 25),
        )
        assertEquals(
            WeightsEditorFieldValidation.Valid(5),
            WeightsEditorPercentMath.validateWholePercentInput("05", maxPercent = 75, lockedPercent = 25),
        )
        assertEquals(
            WeightsEditorFieldValidation.Invalid(WeightsEditorFieldError.MaxExceeded(maxPercent = 75, lockedPercent = 25)),
            WeightsEditorPercentMath.validateWholePercentInput("76", maxPercent = 75, lockedPercent = 25),
        )
        assertEquals(
            WeightsEditorFieldValidation.Invalid(WeightsEditorFieldError.MaxExceeded(maxPercent = 75, lockedPercent = 25)),
            WeightsEditorPercentMath.validateWholePercentInput("101", maxPercent = 75, lockedPercent = 25),
        )
        assertEquals(
            WeightsEditorFieldValidation.Invalid(WeightsEditorFieldError.Max100Exceeded),
            WeightsEditorPercentMath.validateWholePercentInput("101", maxPercent = 100, lockedPercent = 0),
        )
        assertEquals(
            WeightsEditorFieldValidation.Valid(0),
            WeightsEditorPercentMath.validateWholePercentInput("0", maxPercent = 0, lockedPercent = 100),
        )
        assertEquals(
            WeightsEditorFieldValidation.Invalid(WeightsEditorFieldError.MaxExceeded(maxPercent = 0, lockedPercent = 100)),
            WeightsEditorPercentMath.validateWholePercentInput("1", maxPercent = 0, lockedPercent = 100),
        )

        val invalidFormatInputs = listOf(
            "",
            "   ",
            "-1",
            "+50",
            "12.5",
            "12,5",
            "abc",
            "1000",
            "999999999999999999999",
        )
        invalidFormatInputs.forEach { raw ->
            assertEquals(
                WeightsEditorFieldValidation.Invalid(WeightsEditorFieldError.InvalidWholeNumber(maxPercent = 75)),
                WeightsEditorPercentMath.validateWholePercentInput(raw, maxPercent = 75, lockedPercent = 25),
                message = "Expected InvalidWholeNumber for '$raw'",
            )
        }
    }

    @Test
    fun rebalancePair_changesOnlyNeighboursAndPreservesSum() {
        val weights = persistentListOf(0.15, 0.20, 0.35, 0.30)
        val locks = persistentListOf(false, false, false, false)

        val rebalanced = WeightsEditorPercentMath.rebalancePair(
            weights = weights,
            locks = locks,
            leftIndex = 1,
            rightIndex = 2,
            leftWeight = 0.40,
        )
        assertEquals(weights[0], rebalanced[0])
        assertEquals(weights[3], rebalanced[3])
        assertTrue(abs(rebalanced[1] - 0.40) <= WeightMath.EPSILON)
        assertTrue(abs(rebalanced[2] - 0.15) <= WeightMath.EPSILON)
        assertTrue(WeightMath.sumsToTotal(rebalanced))

        val clampedLow = WeightsEditorPercentMath.rebalancePair(weights, locks, 1, 2, -0.5)
        assertEquals(0.0, clampedLow[1])
        assertTrue(abs(clampedLow[2] - 0.55) <= WeightMath.EPSILON)
        assertEquals(weights[0], clampedLow[0])
        assertEquals(weights[3], clampedLow[3])

        val clampedHigh = WeightsEditorPercentMath.rebalancePair(weights, locks, 1, 2, 0.99)
        assertTrue(abs(clampedHigh[1] - 0.55) <= WeightMath.EPSILON)
        assertEquals(0.0, clampedHigh[2])
        assertEquals(weights[0], clampedHigh[0])
        assertEquals(weights[3], clampedHigh[3])

        val zeroPair = persistentListOf(0.40, 0.0, 0.0, 0.60)
        val unchangedZero = WeightsEditorPercentMath.rebalancePair(zeroPair, locks, 1, 2, 0.25)
        assertEquals(zeroPair, unchangedZero)
        assertTrue(unchangedZero.all { weight -> !weight.isNaN() })

        val lockedLeft = persistentListOf(false, true, false, false)
        assertEquals(weights, WeightsEditorPercentMath.rebalancePair(weights, lockedLeft, 1, 2, 0.40))
    }
}
