package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import de.felixlf.gradingscale2.entities.rubric.GradingLevelLookup
import de.felixlf.gradingscale2.entities.rubric.LeafCriterionResult
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResultsBuilder
import de.felixlf.gradingscale2.entities.usecases.rubric.StudentEvaluationResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Who is listed, in which order and with which result: the same rules as the evaluation page of the app. */
internal object EvaluationGradesBuilder {
    /** [grades] are those of [evaluation]; [rubric] or [gradeScale] null = gone. */
    fun build(
        evaluation: Evaluation,
        rubric: Rubric?,
        gradeScale: GradeScale?,
        grades: ImmutableList<CriterionGrade>,
    ): EvaluationGrades {
        val results = EvaluationResultsBuilder.build(evaluation, rubric, gradeScale, grades)
        val levels = results?.let { Levels.forRubric(it.rubric, it.gradeScale) } ?: persistentListOf()
        return EvaluationGrades(
            evaluationId = evaluation.id,
            evaluationName = evaluation.name,
            className = evaluation.className,
            criteria = results?.rubric?.gradedCriteria() ?: persistentListOf(),
            students = RosterOrder.of(evaluation.students, results?.gradedStudentIds).map { rosterStudent ->
                val result = results?.resultForStudent(rosterStudent.student.id)
                val complete = result?.let { StudentGradingStatus.of(it.result) } as? StudentGradingStatus.Complete
                StudentGrades(
                    rosterStudent = rosterStudent,
                    levelNames = result?.levelNames(levels, results) ?: persistentListOf(),
                    percentage = complete?.percentage,
                    gradeName = complete?.grade?.namedGrade,
                )
            }.toImmutableList(),
            gradeScale = results?.gradeScale,
        )
    }

    private fun Rubric.gradedCriteria(): ImmutableList<GradedCriterion> = criteria.flatMap { main ->
        main.leaves().map { leaf -> GradedCriterion(name = leaf.name, mainName = main.name.takeUnless { main.isLeaf }) }
    }.toImmutableList()

    private fun StudentEvaluationResult.levelNames(
        levels: ImmutableList<RubricLevel>,
        results: EvaluationResults,
    ): ImmutableList<String?> = result.mainCriteria
        .flatMap { it.leaves }
        .map { leaf -> gradeOf(leaf)?.let { GradingLevelLookup.levelOf(it, levels, results.gradeScale) }?.name }
        .toImmutableList()

    /** Null also for a stored grade which the result ignores because it is damaged. */
    private fun StudentEvaluationResult.gradeOf(leaf: LeafCriterionResult): CriterionGrade? =
        grades.firstOrNull { it.criterionId == leaf.criterionId }?.takeIf { leaf.isGraded }
}
