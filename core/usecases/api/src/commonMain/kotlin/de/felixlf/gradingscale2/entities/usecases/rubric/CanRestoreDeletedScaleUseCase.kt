package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.coroutines.flow.Flow

/**
 * Whether [RestoreDeletedScaleUseCase] has something to rebuild the scale of a stored rubric from. False while a scale with
 * its id can be read. A scale that is stored but damaged is found only by the attempt.
 */
fun interface CanRestoreDeletedScaleUseCase {
    operator fun invoke(rubricId: String): Flow<Boolean>
}
