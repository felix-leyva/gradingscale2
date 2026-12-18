package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
internal class GetRubricUsageUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
) : GetRubricUsageUseCase {
    override operator fun invoke(rubricId: String): Flow<RubricUsage> =
        evaluationRepository.getEvaluationsByRubricId(rubricId)
            .flatMapLatest { evaluations ->
                if (evaluations.isEmpty()) {
                    flowOf(
                        RubricUsage(
                            gradedEvaluationCount = 0,
                            gradedStudentCount = 0,
                            totalEvaluationCount = 0,
                        ),
                    )
                } else {
                    val evaluationIds = evaluations.map { it.id }
                    criterionGradeRepository.getGradesForEvaluations(evaluationIds)
                        .map { grades ->
                            val gradedEvaluations = grades.map { it.evaluationId }.toSet()
                            val gradedStudents = grades.map {
                                EvaluationStudentKey(it.evaluationId, it.studentId)
                            }.toSet()
                            RubricUsage(
                                gradedEvaluationCount = gradedEvaluations.size,
                                gradedStudentCount = gradedStudents.size,
                                totalEvaluationCount = evaluations.size,
                            )
                        }
                }
            }
            .distinctUntilChanged()
}
