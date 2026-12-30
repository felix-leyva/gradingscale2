package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.Flow

/** The screens whose help marks were closed once; the others show theirs at the first visit. */
fun interface GetSeenCoachMarksUseCase {
    operator fun invoke(): Flow<ImmutableSet<CoachMarkScreen>>
}
