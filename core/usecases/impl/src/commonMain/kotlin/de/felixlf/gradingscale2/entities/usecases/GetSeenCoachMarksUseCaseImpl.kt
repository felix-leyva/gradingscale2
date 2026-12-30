package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.daos.SeenCoachMarksDao
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.Flow

internal class GetSeenCoachMarksUseCaseImpl(
    private val seenCoachMarksDao: SeenCoachMarksDao,
) : GetSeenCoachMarksUseCase {
    override fun invoke(): Flow<ImmutableSet<CoachMarkScreen>> = seenCoachMarksDao.getSeenCoachMarks()
}
