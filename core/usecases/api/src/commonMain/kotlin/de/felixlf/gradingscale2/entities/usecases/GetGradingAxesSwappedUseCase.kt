package de.felixlf.gradingscale2.entities.usecases

import kotlinx.coroutines.flow.Flow

/** A Flow (not a one-shot read) so a swap in one grading window is followed by another; false until first changed. */
fun interface GetGradingAxesSwappedUseCase {
    operator fun invoke(): Flow<Boolean>
}
