package de.felixlf.gradingscale2.sync

import kotlin.test.Test
import kotlin.test.assertEquals

class WaitingRowRuleTest {
    /** The lines of the table in their order: what makes each one fit, and the action. */
    private val lines = listOf<Pair<WaitingRowSituation.() -> WaitingRowSituation, WaitingRowAction>>(
        { s: WaitingRowSituation -> s.copy(hasDeadPupil = true) } to WaitingRowAction.DELETE_ON_SERVER,
        { s: WaitingRowSituation -> s.copy(isInDoubt = true) } to WaitingRowAction.WAIT,
        { s: WaitingRowSituation -> s.copy(hasDeadParent = true) } to WaitingRowAction.DELETE_ON_SERVER,
        { s: WaitingRowSituation -> s.copy(canBringParentsBack = true) } to WaitingRowAction.REVIVE_PARENTS,
        { s: WaitingRowSituation -> s.copy(hasLostCriterion = true) } to WaitingRowAction.SET_ASIDE,
        { s: WaitingRowSituation -> s.copy(missesOnlyRosterRow = true) } to WaitingRowAction.ADD_ROSTER_ROW,
        { s: WaitingRowSituation -> s.copy(hasPlace = true) } to WaitingRowAction.APPLY,
    )
    private val nothing = WaitingRowSituation(
        hasDeadPupil = false,
        isInDoubt = false,
        hasDeadParent = false,
        canBringParentsBack = false,
        hasLostCriterion = false,
        missesOnlyRosterRow = false,
        hasPlace = false,
    )

    @Test
    fun each_line_alone() = lines.forEach { (line, action) -> assertEquals(action, WaitingRowRule.decide(nothing.line())) }

    @Test
    fun the_first_line_that_fits_counts() = lines.forEachIndexed { index, (_, action) ->
        val thisAndAllLater = lines.drop(index).fold(nothing) { situation, (line, _) -> situation.line() }
        assertEquals(action, WaitingRowRule.decide(thisAndAllLater))
    }

    @Test
    fun if_no_line_fits_the_row_waits() = assertEquals(WaitingRowAction.WAIT, WaitingRowRule.decide(nothing))
}
