package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen

/** Option like [SetGradingAutoAdvanceUseCase]: a failed write only means the marks show once more after a restart. */
fun interface SetCoachMarksSeenUseCase {
    suspend operator fun invoke(screen: CoachMarkScreen): Option<Unit>
}
