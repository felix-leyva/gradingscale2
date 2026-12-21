package de.felixlf.gradingscale2.utils

import de.felixlf.gradingscale2.entities.rubric.RubricCalculator

/**
 * Every percentage shown next to a grade (#21's rule): the value the grade is looked up with
 * ([RubricCalculator.gradedPercentage]), cut to at most two decimals, zeros trimmed. The text then never shows a
 * threshold its grade has not reached (0.80999 → "80.99" next to the grade below 81 %), and a parsed "91.99"
 * (0.9198999999999999) reads "91.99" again, where a plain cut would show "91.98". One shared formatter, so no feature
 * can drift from another.
 */
fun Double.gradedPercentText(): String =
    RubricCalculator.gradedPercentage(this).fractionToPercentText(rounding = PercentRounding.Truncate)
