package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError

/**
 * Refused while an evaluation uses the rubric, whatever the screen believed: one can arrive (sync) between question and answer.
 * Right = it is not stored any more, also if it was gone before.
 */
fun interface DeleteRubricUseCase {
    suspend operator fun invoke(rubricId: String): Either<DeleteRubricError, Unit>
}
