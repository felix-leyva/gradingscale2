package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/**
 * A number without the noise of the product it comes from: 1.905 of 2 points comes back as 1.9049999999999998, which would
 * round down. It works on the decimal text, because the digits of a large total do not fit a scaled `Long`.
 */
internal class CleanDecimal(number: Double) {
    private val text: String = number.stringWithDecimals(CLEAN_DECIMALS)
    private val integerPart: String = text.substringBefore('.')
    private val fraction: String = text.substringAfter('.', missingDelimiterValue = "")

    val value: Double = text.toDouble()

    fun halfUp(decimals: Int): String = value.stringWithDecimals(decimals)

    fun cut(decimals: Int): String = keptWith(decimals, nextDigit = '0')

    /** The next number with [decimals], or this one if it has no more than those. */
    fun raised(decimals: Int): String = keptWith(decimals, nextDigit = if (fraction.length > decimals) '5' else '0')

    /** Rounding half up decides by [nextDigit] alone what becomes of the kept digits. */
    private fun keptWith(decimals: Int, nextDigit: Char): String =
        "$integerPart.${fraction.take(decimals).padEnd(decimals, '0')}$nextDigit".toDouble().stringWithDecimals(decimals)

    private companion object {
        const val CLEAN_DECIMALS = 9
    }
}
