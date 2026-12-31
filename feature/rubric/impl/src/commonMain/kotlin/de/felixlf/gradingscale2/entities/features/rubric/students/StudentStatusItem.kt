package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus

/** One student row in the 03 / 06 look (student list and grading pickers). */
internal data class StudentStatusItem(
    val studentId: String,
    val name: String,
    /** null = unknown (GetEvaluationResultsUseCase returned null: rubric or scale missing) → no status line. */
    val status: StudentGradingStatus?,
    /** Complete only: "87.7", written with the scale of the rubric so that it never reads as another grade. */
    val percentText: String?,
    /** Listed under "No longer in 9b"; their grades count as usual (§5.5). */
    val hasLeftClass: Boolean = false,
) {
    val isNameMissing: Boolean = name.isBlank()
    val isDone: Boolean = status is StudentGradingStatus.Complete
    val isUnreadable: Boolean = status is StudentGradingStatus.Unreadable

    val gradeName: String? = (status as? StudentGradingStatus.Complete)?.grade?.namedGrade
}
