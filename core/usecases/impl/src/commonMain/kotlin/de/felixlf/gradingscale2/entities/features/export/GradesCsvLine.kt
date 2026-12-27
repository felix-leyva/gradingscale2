package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricResult
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus

/** One student of one evaluation. [result] null = not calculated: the rubric or its scale is damaged or gone. */
internal data class GradesCsvLine(
    val evaluation: Evaluation,
    val rubric: Rubric?,
    val rosterStudent: RosterStudent,
    val result: RubricResult?,
) {
    val status: StudentGradingStatus? = result?.let(StudentGradingStatus::of)
}
