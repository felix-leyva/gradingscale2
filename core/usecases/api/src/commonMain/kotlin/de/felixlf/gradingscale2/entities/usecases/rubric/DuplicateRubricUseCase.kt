package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/**
 * Clones an existing rubric with fresh rubric, criterion, and custom-level IDs and remapped
 * descriptors so edits on the copy never mutate evaluations of the original.
 */
fun interface DuplicateRubricUseCase {
    suspend operator fun invoke(
        rubricId: String,
        newName: String?,
    ): Option<Rubric>

    suspend operator fun invoke(rubricId: String): Option<Rubric> = invoke(rubricId, null)
}
