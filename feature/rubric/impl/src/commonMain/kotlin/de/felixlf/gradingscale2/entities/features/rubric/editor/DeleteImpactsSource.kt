package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriteriaGradeCountUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Per stored criterion, the aggregated grade count of its leaf ids (a main criterion = its subs, or itself when it has
 * none), through the public GetCriteriaGradeCountUseCase. The leaf-id map is derived once per stored-rubric emission
 * and distinctUntilChanged, so saves that keep the stored structure rebuild nothing, and no count re-observes the rubric
 * (GetCriterionGradeCountUseCase would, once per criterion per save). Skipped entirely while the rubric is not in use;
 * an empty criterion list maps to an empty map, because combine() of no flows never emits.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal object DeleteImpactsSource {
    fun observe(
        storedRubric: Flow<Rubric?>,
        usage: Flow<RubricUsage>,
        getCriteriaGradeCount: GetCriteriaGradeCountUseCase,
    ): Flow<ImmutableMap<String, CriterionGradeCount>> = usage
        .map { it.isInUse }
        .distinctUntilChanged()
        .flatMapLatest { isInUse ->
            if (isInUse) countsOfStoredCriteria(storedRubric, getCriteriaGradeCount) else flowOf(persistentMapOf())
        }

    private fun countsOfStoredCriteria(
        storedRubric: Flow<Rubric?>,
        getCriteriaGradeCount: GetCriteriaGradeCountUseCase,
    ): Flow<ImmutableMap<String, CriterionGradeCount>> = storedRubric
        .map { rubric -> rubric?.criteria?.flatMap(::leafIdsPerCriterion).orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { targets ->
            if (targets.isEmpty()) {
                flowOf(persistentMapOf())
            } else {
                val counts = targets.map { target -> getCriteriaGradeCount(target.leafIds).map { CriterionCount(target.criterionId, it) } }
                combine(counts) { latest -> latest.associate { it.criterionId to it.count }.toImmutableMap() }
            }
        }

    private fun leafIdsPerCriterion(main: Criterion): List<CountTarget> {
        val mainLeafIds = main.leaves().map { it.id }.toImmutableList()
        return listOf(CountTarget(main.id, mainLeafIds)) + main.subCriteria.map { CountTarget(it.id, persistentListOf(it.id)) }
    }

    private data class CountTarget(val criterionId: String, val leafIds: ImmutableList<String>)

    private data class CriterionCount(val criterionId: String, val count: CriterionGradeCount)
}
