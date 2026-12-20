package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.utils.PercentRounding
import de.felixlf.gradingscale2.utils.fractionToPercentText

/**
 * Every result percentage of the grading screens and every typed exact value (#21's rule, OQ-1): the value the grade
 * is looked up with ([RubricCalculator.gradedPercentage]), cut to at most two decimals, zeros trimmed. The text then
 * never shows a threshold its grade has not reached (0.80999 → "80.99" next to grade 3), and a parsed "91.99"
 * (0.9198999999999999) reads "91.99" again, where a plain cut would show "91.98". Same expression as
 * StudentStatusItem.percentText.
 */
internal fun Double.gradedPercentText(): String =
    RubricCalculator.gradedPercentage(this).fractionToPercentText(rounding = PercentRounding.Truncate)

/** Calculation-sheet points ("= 27.6"): half up, because no grade is attached to them (OQ-13). */
internal fun Double.pointsText(): String = fractionToPercentText()
