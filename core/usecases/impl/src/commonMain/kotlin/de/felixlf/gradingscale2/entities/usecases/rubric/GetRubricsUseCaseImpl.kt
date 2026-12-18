package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal class GetRubricsUseCaseImpl(
    private val rubricRepository: RubricRepository,
) : GetRubricsUseCase {
    override operator fun invoke(): Flow<ImmutableList<Rubric>> = rubricRepository.rubrics
}
