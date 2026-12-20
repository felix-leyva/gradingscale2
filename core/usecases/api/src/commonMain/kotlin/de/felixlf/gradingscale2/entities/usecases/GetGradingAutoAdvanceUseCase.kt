package de.felixlf.gradingscale2.entities.usecases

import kotlinx.coroutines.flow.Flow

/** A Flow (not a one-shot read) so a toggle in one grading screen is reflected immediately; true until first changed. */
fun interface GetGradingAutoAdvanceUseCase {
    operator fun invoke(): Flow<Boolean>
}
