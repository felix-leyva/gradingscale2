package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.RubricResult
import kotlinx.collections.immutable.ImmutableList

/**
 * Computed evaluation result for a single [student] within an evaluation.
 */
data class StudentEvaluationResult(
    val student: Student,
    val grades: ImmutableList<CriterionGrade>,
    val result: RubricResult,
)
