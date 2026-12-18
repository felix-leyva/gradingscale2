package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade

/**
 * Checks references that SQLite foreign keys cannot express: grades and descriptors may only target
 * *leaf* criteria of the owning rubric, and grades only students enrolled in their evaluation.
 *
 * Callers run these inside the write transaction so the checked rows cannot change before the write.
 */
internal class RubricSqlReferenceValidator(
    private val rubricQueries: RubricQueries,
) {
    suspend fun isLeafCriterionOfRubric(
        rubricId: String,
        criterionId: String,
    ): Boolean =
        rubricQueries.leafCriterionExistsInRubric(
            id = criterionId,
            rubric_id = rubricId,
        ).awaitAsOneOrNull() != null

    suspend fun isValidGradeTarget(grade: CriterionGrade): Boolean {
        val rubricId = rubricQueries.selectRubricIdForEvaluation(grade.evaluationId)
            .awaitAsOneOrNull()
            ?: return false
        return isStudentOfEvaluation(grade) && isLeafCriterionOfRubric(rubricId, grade.criterionId)
    }

    private suspend fun isStudentOfEvaluation(grade: CriterionGrade): Boolean =
        rubricQueries.studentExistsInEvaluation(
            evaluation_id = grade.evaluationId,
            student_id = grade.studentId,
        ).awaitAsOneOrNull() != null
}
