package de.felixlf.gradingscale2.sync

/** The table of what happens to a row that still waits for its place after a complete pull. The first line that fits counts. */
internal object WaitingRowRule {
    fun decide(situation: WaitingRowSituation): WaitingRowAction = when {
        situation.isInDoubt -> WaitingRowAction.WAIT
        situation.hasDeadParent -> WaitingRowAction.DELETE_ON_SERVER
        situation.canBringClassBack -> WaitingRowAction.REVIVE_CLASS
        situation.hasLostCriterion -> WaitingRowAction.SET_ASIDE
        situation.missesOnlyRosterRow -> WaitingRowAction.ADD_ROSTER_ROW
        situation.hasPlace -> WaitingRowAction.APPLY
        else -> WaitingRowAction.WAIT
    }
}
