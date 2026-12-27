package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.RosterDifference

/**
 * The roster of an evaluation is its class and the graded pupils who left it. The app keeps this rule within one device; a pull
 * can break it, because class and evaluation come from two devices.
 *
 * | Member | On the roster | Action |
 * |---|---|---|
 * | yes | no | add |
 * | yes | as left | rejoin |
 * | no | yes, graded | leave |
 * | no | yes, without a grade | remove |
 * | no | as left | nothing, also without a grade: the app keeps the row while the last grade is cleared |
 */
internal object RosterRule {
    /**
     * [isInDoubt]: this device does not know enough about the pair, or the server refused a part of it. Then the other device
     * would undo the repair, and this one would make it again, for ever. [isTooEarly]: a row that the server has as deleted must
     * not come back before the membership has arrived there, for the same reason.
     */
    fun decide(difference: RosterDifference, isInDoubt: Boolean, isTooEarly: Boolean): RosterAction = when {
        isInDoubt -> RosterAction.NOTHING
        difference.isMember -> ofMember(difference, isTooEarly)
        !difference.isOnRoster || difference.hasLeft -> RosterAction.NOTHING
        difference.isGraded -> RosterAction.LEAVE
        else -> RosterAction.REMOVE
    }

    private fun ofMember(difference: RosterDifference, isTooEarly: Boolean): RosterAction = when {
        difference.isOnRoster && !difference.hasLeft -> RosterAction.NOTHING
        isTooEarly -> RosterAction.NOTHING
        difference.isOnRoster -> RosterAction.REJOIN
        else -> RosterAction.ADD
    }
}
