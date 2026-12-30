package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen

/** The mark to show; [step] counts from 0. */
internal data class ActiveCoachMark(
    val screen: CoachMarkScreen,
    val step: Int,
    val stepCount: Int,
) {
    val isLast: Boolean = step == stepCount - 1
}
