package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf

/**
 * @param shownScreen null while the elements of no screen are complete, for example while the window changes its layout.
 * @param stepOwner the screen that [step] and [isReplay] belong to, so that they survive such a moment.
 * @param closed in this run of the app, so that marks which could not be stored as seen do not start again at every visit.
 */
internal data class CoachMarkProgress(
    val shownScreen: CoachMarkScreen? = null,
    val stepOwner: CoachMarkScreen? = null,
    val step: Int = 0,
    val isReplay: Boolean = false,
    val closed: PersistentSet<CoachMarkScreen> = persistentSetOf(),
) {
    fun showing(screen: CoachMarkScreen?): CoachMarkProgress = when (screen) {
        null, stepOwner -> copy(shownScreen = screen)
        else -> copy(shownScreen = screen, stepOwner = screen, step = 0, isReplay = false)
    }

    fun closing(screen: CoachMarkScreen): CoachMarkProgress = copy(step = 0, isReplay = false, closed = closed.adding(screen))
}
