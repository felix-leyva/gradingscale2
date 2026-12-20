package de.felixlf.gradingscale2.entities.rubric

/**
 * What the teacher typed into "Or enter an exact percentage". Empty and Invalid are separate because the sheet shows
 * different hints ("Counts exactly instead of the middle of a grade" vs the red "Enter a number from 0 to 100").
 */
sealed interface ExactPercentInput {
    data object Empty : ExactPercentInput

    data object Invalid : ExactPercentInput

    /** [fraction] is 0.0..1.0, the unit of CriterionGrade.exactPercent, so it can be stored without conversion. */
    data class Valid(val fraction: Double) : ExactPercentInput
}
