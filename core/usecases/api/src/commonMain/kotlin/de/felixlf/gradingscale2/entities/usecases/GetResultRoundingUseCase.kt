package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.settings.ResultRounding
import kotlinx.coroutines.flow.Flow

/** What every screen with a number beside a grade asks. Emits at once when the option changes, and only then. */
fun interface GetResultRoundingUseCase {
    operator fun invoke(): Flow<ResultRounding>
}
