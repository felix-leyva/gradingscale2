package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** "In use" is the same as for the lock of the rubric editor ([RubricUsage.isInUse]). */
@OptIn(ExperimentalCoroutinesApi::class)
internal class GetRubricsUsingScaleUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val getRubricUsage: GetRubricUsageUseCase,
) : GetRubricsUsingScaleUseCase {
    override fun invoke(gradeScaleId: String): Flow<RubricsUsingScale> = rubricRepository.rubrics
        .map { rubrics -> rubrics.filter { it.gradeScaleId == gradeScaleId } }
        .distinctUntilChanged()
        .flatMapLatest(::rubricsInUse)
        .map { rubrics ->
            val (withLevelsOfScale, withOwnLevels) = rubrics.partition { it.levelMode == LevelMode.OnePerGrade }
            RubricsUsingScale(withLevelsOfScale = withLevelsOfScale.names(), withOwnLevels = withOwnLevels.names())
        }
        .distinctUntilChanged()

    private fun rubricsInUse(rubrics: List<Rubric>): Flow<List<Rubric>> {
        // combine of no flows never emits.
        if (rubrics.isEmpty()) return flowOf(emptyList())
        val rubricsOrNull = rubrics.map { rubric -> getRubricUsage(rubric.id).map { usage -> rubric.takeIf { usage.isInUse } } }
        return combine(rubricsOrNull) { it.filterNotNull() }
    }

    private fun List<Rubric>.names(): ImmutableList<String> = map { it.name }.toImmutableList()
}
