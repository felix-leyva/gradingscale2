package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option

/** Option like SetLastSelectedGradeScaleIdUseCase: a failed write only means the old value stays. */
fun interface SetGradingAutoAdvanceUseCase {
    suspend operator fun invoke(enabled: Boolean): Option<Unit>
}
