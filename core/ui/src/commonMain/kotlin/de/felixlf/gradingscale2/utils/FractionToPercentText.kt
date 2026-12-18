package de.felixlf.gradingscale2.utils

import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/**
 * Formats a `0.0..1.0` fraction as a percent number with up to two decimals and trailing zeros
 * trimmed (`1/3` → `"33.33"`, `0.125` → `"12.5"`, `0.5` → `"50"`), without the `%` sign so string
 * resources keep control of placement.
 *
 * Rounds the fraction's own shortest decimal form to four places and then shifts the decimal point,
 * instead of multiplying by 100 first: `0.999995 * 100` is `99.99949999999999` in IEEE-754, which
 * would round down to `"99.99"` although the stored fraction reads as `0.999995` (→ `"100"`).
 * Non-finite values and negative zero format as `"0"`, matching [stringWithDecimals].
 */
fun Double.fractionToPercentText(): String {
    // Two percent decimals plus the two places consumed by the ×100 shift.
    val fractionDecimals = 4
    val percentShift = 2
    val fractionText = stringWithDecimals(decimals = fractionDecimals)
    val sign = if (fractionText.startsWith('-')) "-" else ""
    val unsignedText = fractionText.removePrefix("-")
    val fractionDigits = unsignedText.substringAfter('.', missingDelimiterValue = "")
        .padEnd(fractionDecimals, '0')
    val percentInteger = (unsignedText.substringBefore('.') + fractionDigits.take(percentShift))
        .trimStart('0')
        .ifEmpty { "0" }
    val percentDecimals = fractionDigits.drop(percentShift).trimEnd('0')
    return if (percentDecimals.isEmpty()) "$sign$percentInteger" else "$sign$percentInteger.$percentDecimals"
}
