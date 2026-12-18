package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.RubricRepository

internal class DeleteRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
) : DeleteRubricUseCase {
    override suspend operator fun invoke(rubricId: String): Option<Unit> =
        rubricRepository.deleteRubric(rubricId)
}
