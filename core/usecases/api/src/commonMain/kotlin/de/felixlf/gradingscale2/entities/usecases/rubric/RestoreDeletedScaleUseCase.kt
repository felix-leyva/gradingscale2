package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Either
import de.felixlf.gradingscale2.entities.rubric.RestorableScale

/**
 * Stores the deleted scale of a rubric again with its old ids, so that the results of every rubric on it come back. Never
 * overwrites: an existing scale id (damaged ones count) or a taken grade id is an error.
 */
fun interface RestoreDeletedScaleUseCase {
    /**
     * [fallbackName] is used where the name of the scale was not kept. It gets a number if another scale has it, because
     * scales are chosen by name.
     */
    suspend operator fun invoke(rubricId: String, fallbackName: String): Either<RestoreScaleError, RestorableScale>
}
