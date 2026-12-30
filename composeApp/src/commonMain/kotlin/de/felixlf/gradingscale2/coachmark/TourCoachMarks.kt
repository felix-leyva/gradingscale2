package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkAnchors
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarks

/** What the screens see of the [CoachMarkTour]. */
internal class TourCoachMarks(private val tour: CoachMarkTour) : CoachMarks {
    override val anchors = CoachMarkAnchors()

    override fun replay(screen: CoachMarkScreen) = tour.sendCommand(CoachMarkCommand.Replay(screen))
}
