package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The one way from stored grades to student results, so the evaluation page and the lists of evaluations never disagree
 * on who is done.
 */
internal object EvaluationResultsBuilder {
    /**
     * [grades] are those of [evaluation]. null = unknown: the rubric or its scale is gone, or [gradeScale] still belongs to
     * the scale the rubric had before (the two are observed separately).
     */
    fun build(
        evaluation: Evaluation,
        rubric: Rubric?,
        gradeScale: GradeScale?,
        grades: ImmutableList<CriterionGrade>,
    ): EvaluationResults? =
        if (rubric == null || gradeScale == null || rubric.gradeScaleId != gradeScale.id) {
            null
        } else {
            EvaluationResults(
                evaluation = evaluation,
                rubric = rubric,
                gradeScale = gradeScale,
                studentResults = studentResults(evaluation, rubric, gradeScale, grades),
            )
        }

    private fun studentResults(
        evaluation: Evaluation,
        rubric: Rubric,
        gradeScale: GradeScale,
        grades: ImmutableList<CriterionGrade>,
    ): ImmutableList<StudentEvaluationResult> {
        val gradesByStudent = grades
            .filter { it.criterionId in rubric.leafCriterionIds }
            .groupBy { it.studentId }
        return evaluation.students.map { rosterStudent ->
            val studentGrades = gradesByStudent[rosterStudent.student.id].orEmpty().toImmutableList()
            StudentEvaluationResult(
                student = rosterStudent.student,
                grades = studentGrades,
                result = RubricCalculator.calculate(rubric = rubric, gradeScale = gradeScale, grades = studentGrades),
            )
        }.toImmutableList()
    }
}
