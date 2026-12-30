package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.daos.SeenCoachMarksDao

internal class SetCoachMarksSeenUseCaseImpl(
    private val seenCoachMarksDao: SeenCoachMarksDao,
) : SetCoachMarksSeenUseCase {
    override suspend fun invoke(screen: CoachMarkScreen): Option<Unit> = seenCoachMarksDao.addSeenCoachMark(screen)
}
