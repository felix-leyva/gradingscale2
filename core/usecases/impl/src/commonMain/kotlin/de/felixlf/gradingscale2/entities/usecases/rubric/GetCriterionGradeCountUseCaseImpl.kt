package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalCoroutinesApi::class)
internal class GetCriterionGradeCountUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val getCriteriaGradeCount: GetCriteriaGradeCountUseCase,
) : GetCriterionGradeCountUseCase {
    override operator fun invoke(
        rubricId: String,
        criterionId: String,
    ): Flow<CriterionGradeCount> =
        rubricRepository.getRubricById(rubricId)
            .flatMapLatest { rubric ->
                if (rubric == null) {
                    flowOf(CriterionGradeCount(gradeCount = 0, studentCount = 0, evaluationCount = 0))
                } else {
                    getCriteriaGradeCount(resolveTargetCriterionIds(rubric, criterionId))
                }
            }
            .distinctUntilChanged()

    private fun resolveTargetCriterionIds(
        rubric: Rubric,
        criterionId: String,
    ): ImmutableList<String> {
        val mainMatch = rubric.criteria.firstOrNull { it.id == criterionId }
        if (mainMatch != null) {
            return if (mainMatch.isLeaf) {
                persistentListOf(mainMatch.id)
            } else {
                mainMatch.subCriteria.map { it.id }.toImmutableList()
            }
        }
        val hasSubMatch = rubric.criteria.any { main -> main.subCriteria.any { it.id == criterionId } }
        return if (hasSubMatch) persistentListOf(criterionId) else persistentListOf()
    }
}
