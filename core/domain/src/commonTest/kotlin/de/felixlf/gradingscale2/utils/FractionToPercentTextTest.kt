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
}
