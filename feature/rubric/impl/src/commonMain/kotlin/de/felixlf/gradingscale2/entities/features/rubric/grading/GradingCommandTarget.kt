package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.ImmutableList

/**
 * A leaf of a student, resolved against the loaded results at command time: the student is captured then, so a write
 * keeps its student when the teacher switches right after. Only built for a listed student and a leaf of the rubric.
 */
internal data class GradingCommandTarget(
    val results: EvaluationResults,
    val studentId: String,
    val criterionId: String,
) {
    val levels: ImmutableList<RubricLevel> = Levels.forRubric(results.rubric, results.gradeScale)
    val gradeTarget: GradeTarget = GradeTarget(studentId, criterionId)
    val storedGrade: CriterionGrade? = results.resultForStudent(studentId)?.grades?.firstOrNull { it.criterionId == criterionId }

    fun grade(levelKey: String, exactPercent: Double?): CriterionGrade =
        CriterionGrade(results.evaluation.id, studentId, criterionId, levelKey, exactPercent)

    companion object {
        fun of(results: EvaluationResults, studentId: String?, criterionId: String): GradingCommandTarget? {
            val isListed = results.evaluation.students.any { it.student.id == studentId }
            if (studentId == null || !isListed || criterionId !in results.rubric.leafCriterionIds) return null
            return GradingCommandTarget(results, studentId, criterionId)
        }
    }
}
