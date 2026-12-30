package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.retryTransientErrors
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.RetiredGradeScales
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/** One reading for the offer and for the act, so the button is never shown for a scale that cannot be rebuilt. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class DeletedScaleSourcesReader(
    private val rubricRepository: RubricRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
    private val generator: GradeScaleGenerator,
    private val retiredScales: RetiredGradeScales,
) {
    /** Null = no readable rubric with this id. */
    fun observe(rubricId: String): Flow<DeletedScaleSources?> = rubricRepository.rubrics.flatMapLatest { rubrics ->
        val rubric = rubrics.firstOrNull { it.id == rubricId } ?: return@flatMapLatest flowOf(null)
        combine(shippedScales(), criterionGradeRepository.getGradesForCriteria(rubric.leafCriterionIds)) { shipped, grades ->
            DeletedScaleSources(rubric, rubrics, shipped, gradedLevelKeys = grades.map { it.levelKey }.toImmutableSet())
        }
    }

    /** With the retired ones: the deleted scale may be from a version that still shipped it. */
    private fun shippedScales(): Flow<ImmutableList<GradeScale>> =
        flow { emit((generator.getGradeScales() + retiredScales.getRetiredGradeScales()).toImmutableList()) }
            .retryTransientErrors("shipped grade scales")
}
