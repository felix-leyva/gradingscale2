package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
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
            EvaluationResultsBuilder.build(evaluation, rubric, gradeScale, grades)
        }
    }
}
