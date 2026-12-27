package de.felixlf.gradingscale2.utils

import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/**
 * Formats a `0.0..1.0` fraction as a percent number with up to two decimals (by default) and trailing zeros
 * trimmed (`1/3` → `"33.33"`, `0.125` → `"12.5"`, `0.5` → `"50"`), without the `%` sign so string
 * resources keep control of placement.
 *
 * Rounds (or cuts) the fraction's own shortest decimal form to `decimals + 2` places and then shifts the decimal
 * point, instead of multiplying by 100 first: `0.999995 * 100` is `99.99949999999999` in IEEE-754, which
 * would round down to `"99.99"` although the stored fraction reads as `0.999995` (→ `"100"`); likewise
 * `0.29 * 100` is `28.999999999999996`, which a cut would show as `"28.99"` instead of `"29.00"`.
 * Non-finite values and negative zero format as `"0"`, matching [stringWithDecimals].
 *
 * [decimals] is the number of percent decimals; [keepTrailingZeros] keeps them all (`0.9` → `"90.00"`).
 * [rounding] = [PercentRounding.Truncate] cuts toward zero: student results use it (see [gradedPercentText])
 * because `GradeScale.gradeByPercentageOrNull` compares that same value with `>=`, so a cut text never reaches a
 * threshold (with at most two percent decimals) that the grade has not, where rounding would (`0.80999` → `"81"` next to
 * the grade below 81 %). With trimmed zeros a cut that leaves only zeros reads as exact (`0.80001` → `"80"`).
 * The defaults keep the weight and share texts unchanged.
 */
fun Double.fractionToPercentText(
    decimals: Int = 2,
    keepTrailingZeros: Boolean = false,
    rounding: PercentRounding = PercentRounding.HalfUp,
): String {
    // The percent decimals plus the two places consumed by the ×100 shift.
    val percentShift = 2
    val fractionDecimals = decimals + percentShift
    val fractionText = when (rounding) {
        PercentRounding.HalfUp -> stringWithDecimals(decimals = fractionDecimals)
        PercentRounding.Truncate -> truncatedFractionText(fractionDecimals)
    }
    val sign = if (fractionText.startsWith('-')) "-" else ""
    val unsignedText = fractionText.removePrefix("-")
    val fractionDigits = unsignedText.substringAfter('.', missingDelimiterValue = "")
        .padEnd(fractionDecimals, '0')
    val percentInteger = (unsignedText.substringBefore('.') + fractionDigits.take(percentShift))
        .trimStart('0')
        .ifEmpty { "0" }
    val shiftedDecimals = fractionDigits.drop(percentShift)
    val percentDecimals = if (keepTrailingZeros) shiftedDecimals else shiftedDecimals.trimEnd('0')
    return if (percentDecimals.isEmpty()) "$sign$percentInteger" else "$sign$percentInteger.$percentDecimals"
}

/**
 * The fraction's shortest decimal form cut (not rounded) to [fractionDecimals] places. A shortest form has at most
 * 17 significant digits, so formatting at [EXACT_DECIMALS] places only pads it; any rounding there could only touch
 * values far below the cut, which become zero anyway. A cut that leaves only zeros drops the sign (no `"-0"`).
 */
private fun Double.truncatedFractionText(fractionDecimals: Int): String {
    val exactText = stringWithDecimals(decimals = EXACT_DECIMALS)
    val sign = if (exactText.startsWith('-')) "-" else ""
    val unsignedText = exactText.removePrefix("-")
    val integerPart = unsignedText.substringBefore('.')
    val cutDecimals = unsignedText.substringAfter('.', missingDelimiterValue = "").take(fractionDecimals)
    val isZero = integerPart.all { it == '0' } && cutDecimals.all { it == '0' }
    return "${if (isZero) "" else sign}$integerPart.$cutDecimals"
}

private const val EXACT_DECIMALS = 30
