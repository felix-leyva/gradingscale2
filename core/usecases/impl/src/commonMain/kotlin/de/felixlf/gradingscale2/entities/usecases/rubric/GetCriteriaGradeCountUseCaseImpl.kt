package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal class GetCriteriaGradeCountUseCaseImpl(
    private val criterionGradeRepository: CriterionGradeRepository,
) : GetCriteriaGradeCountUseCase {
    override operator fun invoke(criterionIds: ImmutableList<String>): Flow<CriterionGradeCount> {
        if (criterionIds.isEmpty()) {
            return flowOf(CriterionGradeCount(gradeCount = 0, studentCount = 0, evaluationCount = 0))
        }
        return criterionGradeRepository.getGradesForCriteria(criterionIds)
            .map { grades ->
                CriterionGradeCount(
                    gradeCount = grades.size,
                    studentCount = grades.map { EvaluationStudentKey(it.evaluationId, it.studentId) }.toSet().size,
                    evaluationCount = grades.map { it.evaluationId }.toSet().size,
                )
            }
            .distinctUntilChanged()
    }
}
