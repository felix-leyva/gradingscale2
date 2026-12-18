package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.toPersistentList

internal class UpsertRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val idGenerator: RubricIdGenerator,
) : UpsertRubricUseCase {
    override suspend operator fun invoke(
        rubric: Rubric,
        isDraft: Boolean,
    ): Option<String> {
        val targetId = rubric.id.ifBlank { idGenerator() }
        val normalized = rubric.copy(
            id = targetId,
            isDraft = isDraft,
            descriptors = rubric.descriptors
                .map { it.copy(rubricId = targetId) }
                .toPersistentList(),
        )
        return rubricRepository.upsertRubric(normalized)
    }
}
