package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option

/** Option like SetGradingAutoAdvanceUseCase: a failed write only means the old value stays. */
fun interface SetGradingAxesSwappedUseCase {
    suspend operator fun invoke(swapped: Boolean): Option<Unit>
}
