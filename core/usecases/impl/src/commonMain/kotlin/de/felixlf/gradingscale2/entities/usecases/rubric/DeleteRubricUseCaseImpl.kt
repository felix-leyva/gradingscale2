package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.repositories.RubricRepository

internal class DeleteRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
) : DeleteRubricUseCase {
    override suspend operator fun invoke(rubricId: String): Either<DeleteRubricError, Unit> =
        rubricRepository.deleteRubric(rubricId)
}
