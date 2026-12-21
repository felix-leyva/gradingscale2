package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
internal class GetEvaluationResultsUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val rubricRepository: RubricRepository,
    private val gradeScaleRepository: GradeScaleRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
) : GetEvaluationResultsUseCase {
    override operator fun invoke(evaluationId: String): Flow<EvaluationResults?> =
        evaluationRepository.getEvaluationById(evaluationId)
            .flatMapLatest { evaluation ->
                if (evaluation == null) {
                    flowOf(null)
                } else {
                    observeResultsForEvaluation(evaluation)
                }
            }
            .distinctUntilChanged()

    private fun observeResultsForEvaluation(evaluation: Evaluation): Flow<EvaluationResults?> {
        val rubricFlow = rubricRepository.getRubricById(evaluation.rubricId)
        val gradeScaleFlow = rubricFlow
            .map { it?.gradeScaleId }
            .distinctUntilChanged()
            .flatMapLatest { scaleId ->
                if (scaleId == null) flowOf(null) else gradeScaleRepository.getGradeScaleById(scaleId)
            }
        val gradesFlow = criterionGradeRepository.getGradesForEvaluation(evaluation.id)

        return combine(rubricFlow, gradeScaleFlow, gradesFlow) { rubric, gradeScale, grades ->
            if (rubric == null || gradeScale == null || rubric.gradeScaleId != gradeScale.id) {
                null
            } else {
                buildEvaluationResults(evaluation, rubric, gradeScale, grades)
            }
        }
    }

    private fun buildEvaluationResults(
        evaluation: Evaluation,
        rubric: Rubric,
        gradeScale: GradeScale,
        grades: ImmutableList<CriterionGrade>,
    ): EvaluationResults {
        val gradesByStudent = grades
            .filter { it.criterionId in rubric.leafCriterionIds }
            .groupBy { it.studentId }
        val studentResults = evaluation.students.map { rosterStudent ->
            val student = rosterStudent.student
            val studentGrades = gradesByStudent[student.id].orEmpty().toImmutableList()
            StudentEvaluationResult(
                student = student,
                grades = studentGrades,
                result = RubricCalculator.calculate(
                    rubric = rubric,
                    gradeScale = gradeScale,
                    grades = studentGrades,
                ),
            )
        }.toImmutableList()
        return EvaluationResults(
            evaluation = evaluation,
            rubric = rubric,
            gradeScale = gradeScale,
            studentResults = studentResults,
        )
    }
}
