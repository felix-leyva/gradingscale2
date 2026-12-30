package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.Flow

/** Separate from [PreferencesDao]: seen marks are only ever added, one screen at a time, and never overwrite each other. */
interface SeenCoachMarksDao {
    fun getSeenCoachMarks(): Flow<ImmutableSet<CoachMarkScreen>>

    suspend fun addSeenCoachMark(screen: CoachMarkScreen): Option<Unit>
}
