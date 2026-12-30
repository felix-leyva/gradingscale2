package de.felixlf.gradingscale2.uicomponents.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen

internal class FakeCoachMarks : CoachMarks {
    override val anchors = CoachMarkAnchors()
    val replayed = mutableListOf<CoachMarkScreen>()

    override fun replay(screen: CoachMarkScreen) {
        replayed += screen
    }
}
