package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.utils.PercentRounding
import de.felixlf.gradingscale2.utils.fractionToPercentText

/** One student row in the 03 / 06 look (student list and grading pickers). */
internal data class StudentStatusItem(
    val studentId: String,
    val name: String,
    /** null = unknown (GetEvaluationResultsUseCase returned null: rubric or scale missing) → no status line. */
    val status: StudentGradingStatus?,
    /** Listed under "No longer in 9b"; their grades count as usual (§5.5). */
    val hasLeftClass: Boolean = false,
) {
    val isNameMissing: Boolean = name.isBlank()
    val isDone: Boolean = status is StudentGradingStatus.Complete
    val isUnreadable: Boolean = status is StudentGradingStatus.Unreadable

    /**
     * Up to two decimals, cut and never rounded, zeros trimmed (0.8 → "80", 0.877 → "87.7"), of the same value the
     * grade is looked up with ([RubricCalculator.gradedPercentage]): 0.80999 reads "80.99" next to the grade below
     * 81 %, never "81", and a float sum that is 81 % in real arithmetic (0.8099999999999999) reads "81" next to the
     * 81 % grade. A cut that leaves only zeros reads as exact (0.80001 → "80").
     */
    val percentText: String? = (status as? StudentGradingStatus.Complete)
        ?.percentage
        ?.let(RubricCalculator::gradedPercentage)
        ?.fractionToPercentText(rounding = PercentRounding.Truncate)
    val gradeName: String? = (status as? StudentGradingStatus.Complete)?.grade?.namedGrade
}
