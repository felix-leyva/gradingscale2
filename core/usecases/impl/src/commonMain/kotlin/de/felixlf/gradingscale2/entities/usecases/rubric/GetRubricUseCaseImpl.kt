package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.coroutines.flow.Flow

internal class GetRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
) : GetRubricUseCase {
    override operator fun invoke(rubricId: String): Flow<Rubric?> =
        rubricRepository.getRubricById(rubricId)
}
