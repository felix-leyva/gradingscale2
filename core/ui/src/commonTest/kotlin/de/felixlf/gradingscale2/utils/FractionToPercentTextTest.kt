package de.felixlf.gradingscale2.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class FractionToPercentTextTest {

    @Test
    fun wholePercentagesHaveNoDecimals() {
        assertEquals("0", 0.0.fractionToPercentText())
        assertEquals("50", 0.5.fractionToPercentText())
        assertEquals("100", 1.0.fractionToPercentText())
        assertEquals("7", 0.07.fractionToPercentText())
        assertEquals("29", 0.29.fractionToPercentText())
    }

    @Test
    fun trailingZerosAreTrimmed() {
        assertEquals("12.5", 0.125.fractionToPercentText())
        assertEquals("40.1", 0.401.fractionToPercentText())
        assertEquals("0.5", 0.005.fractionToPercentText())
        assertEquals("0.01", 0.0001.fractionToPercentText())
    }

    @Test
    fun thirdsAndRebalancedSplitsShowTwoDecimals() {
        assertEquals("33.33", (1.0 / 3.0).fractionToPercentText())
        assertEquals("66.67", (2.0 / 3.0).fractionToPercentText())
        assertEquals("26.67", (4.0 / 15.0).fractionToPercentText())
        assertEquals("14.29", (1.0 / 7.0).fractionToPercentText())
    }

    @Test
    fun roundsHalfUpOnTheThirdPercentDecimal() {
        assertEquals("33.33", 0.333349.fractionToPercentText())
        assertEquals("33.34", 0.33335.fractionToPercentText())
        assertEquals("99.99", 0.999949.fractionToPercentText())
        assertEquals("100", 0.999995.fractionToPercentText())
        assertEquals("0", 0.000049.fractionToPercentText())
        assertEquals("0.01", 0.00005.fractionToPercentText())
    }

    @Test
    fun floatingPointSumNoiseFormatsAsTheIntendedTotal() {
        assertEquals("100", (1.0 / 3.0 + 1.0 / 3.0 + 1.0 / 3.0).fractionToPercentText())
        assertEquals("100", (1.0 - 1e-12).fractionToPercentText())
        assertEquals("100", (1.0 + 1e-12).fractionToPercentText())
        assertEquals("60", (0.1 + 0.2 + 0.3).fractionToPercentText())
    }

    @Test
    fun negativeZeroNonFiniteAndNegativeValues() {
        assertEquals("0", (-0.0).fractionToPercentText())
        assertEquals("0", (-0.00001).fractionToPercentText())
        assertEquals("0", Double.NaN.fractionToPercentText())
        assertEquals("0", Double.POSITIVE_INFINITY.fractionToPercentText())
        assertEquals("-12.5", (-0.125).fractionToPercentText())
        assertEquals("150", 1.5.fractionToPercentText())
    }

    @Test
    fun fractionToPercentText_oneDecimalKeepsZeros() {
        assertEquals("87.7", 0.877.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        assertEquals("90.0", 0.9.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        assertEquals("74.2", 0.742.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        // 0.8765 * 100 is 87.64999999999999: rounding the fraction first keeps the half-up result.
        assertEquals("87.7", 0.8765.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        assertEquals("87.6", 0.87649.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        assertEquals("0.0", 0.0.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        assertEquals("100.0", 1.0.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        assertEquals("100.0", 0.9995.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
        assertEquals("12.3", 0.12345.fractionToPercentText(decimals = 1, keepTrailingZeros = true))
    }

    @Test
    fun fractionToPercentText_decimalsWithoutKeptZeros() {
        assertEquals("90", 0.9.fractionToPercentText(decimals = 1))
        assertEquals("87.7", 0.877.fractionToPercentText(decimals = 1))
        assertEquals("88", 0.877.fractionToPercentText(decimals = 0))
        assertEquals("88", 0.877.fractionToPercentText(decimals = 0, keepTrailingZeros = true))
        assertEquals("12.50", 0.125.fractionToPercentText(keepTrailingZeros = true))
        assertEquals("33.33", (1.0 / 3.0).fractionToPercentText(decimals = 2, keepTrailingZeros = false))
    }

    private fun Double.cut() = fractionToPercentText(rounding = PercentRounding.Truncate)

    @Test
    fun truncate_cutsToTwoDecimals_trimsZeros_andNeverRoundsUp() {
        // Distractor first: the default rounds the same value up.
        assertEquals("81", 0.80999.fractionToPercentText())
        assertEquals("80.99", 0.80999.cut())
        assertEquals("80.99", 0.80999999999.cut())
        assertEquals("87.7", 0.877.cut())
        assertEquals("87.65", 0.8765.cut())
        assertEquals("80.5", 0.805.cut())
        assertEquals("80", 0.8.cut())
        assertEquals("90", 0.9.cut())
        assertEquals("100", 1.0.cut())
        assertEquals("0", 0.0.cut())
        assertEquals("99.99", 0.99999.cut())
        assertEquals("66.66", (2.0 / 3.0).cut())
        // Known edge of the rule: a cut can leave only zeros, which read as exact.
        assertEquals("80", 0.80001.cut())
    }

    @Test
    fun truncate_cutsTheFractionNotItsTimesHundredNoise() {
        // x * 100 lands just below the integer for these fractions; cutting it would lose a whole cent.
        assertEquals(28.999999999999996, 0.29 * 100)
        assertEquals("29", 0.29.cut())
        assertEquals("57", 0.57.cut())
        assertEquals("58", 0.58.cut())
        assertEquals("60", (0.1 + 0.2 + 0.3).cut())
        assertEquals("99.99", (1.0 - 1e-12).cut())
        assertEquals("100", (1.0 + 1e-12).cut())
    }

    @Test
    fun truncate_exactBoundaries_andOptions() {
        assertEquals("79.99", 0.79999.cut())
        assertEquals("0.01", 0.0001.cut())
        assertEquals("0", 0.000099999.cut())
        assertEquals("0", 1e-20.cut())
        assertEquals("12.34", 0.123456789.cut())
        assertEquals("12.3", 0.12399.fractionToPercentText(decimals = 1, rounding = PercentRounding.Truncate))
        assertEquals("90.00", 0.9.fractionToPercentText(keepTrailingZeros = true, rounding = PercentRounding.Truncate))
        assertEquals("80.99", 0.80999.fractionToPercentText(keepTrailingZeros = true, rounding = PercentRounding.Truncate))
    }

    @Test
    fun truncate_negativeZeroNonFiniteAndNegativeValues() {
        assertEquals("0", (-0.0).cut())
        assertEquals("0", (-0.00001).cut())
        assertEquals("0", Double.NaN.cut())
        assertEquals("0", Double.NEGATIVE_INFINITY.cut())
        assertEquals("-12.34", (-0.123456).cut())
        assertEquals("150", 1.5.cut())
    }
}
