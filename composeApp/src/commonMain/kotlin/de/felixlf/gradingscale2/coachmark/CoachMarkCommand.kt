package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen

internal sealed interface CoachMarkCommand {
    /** The screen on top whose marked elements are all there; null while there is none. */
    data class ShowScreen(val screen: CoachMarkScreen?) : CoachMarkCommand

    /** The "?" of a screen. */
    data class Replay(val screen: CoachMarkScreen) : CoachMarkCommand

    /** On the last mark this closes them. */
    data object Next : CoachMarkCommand

    /** "Skip", Back and Esc: the marks of this screen do not start by themselves again. */
    data object Close : CoachMarkCommand
}
