package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.RosterDifference
import kotlin.test.Test
import kotlin.test.assertEquals

class RosterRuleTest {
    private val yesAndNo = listOf(true, false)

    /** All 16, also those that no database can hold: a row that is not there cannot be marked. */
    private val differences = yesAndNo.flatMap { isMember ->
        yesAndNo.flatMap { isOnRoster ->
            yesAndNo.flatMap { hasLeft ->
                yesAndNo.map {
                    RosterDifference(
                        "k1",
                        "e1",
                        "ben",
                        isMember,
                        isOnRoster,
                        hasLeft,
                        isGraded = it,
                    )
                }
            }
        }
    }

    private fun decideAll(isInDoubt: Boolean = false, isTooEarly: Boolean = false): Map<String, RosterAction> =
        differences.associate { name(it) to RosterRule.decide(it, isInDoubt, isTooEarly) }.filterValues { it != RosterAction.NOTHING }

    private fun name(difference: RosterDifference): String = with(difference) {
        listOf("member" to isMember, "row" to isOnRoster, "left" to hasLeft, "graded" to isGraded)
            .filter { it.second }
            .joinToString(" ") { it.first }
    }

    private val ofLeavers = mapOf("row graded" to RosterAction.LEAVE, "row" to RosterAction.REMOVE)

    @Test
    fun every_other_combination_is_left_alone() {
        val ofMembers = mapOf(
            "member row left graded" to RosterAction.REJOIN,
            "member row left" to RosterAction.REJOIN,
            "member left graded" to RosterAction.ADD,
            "member left" to RosterAction.ADD,
            "member graded" to RosterAction.ADD,
            "member" to RosterAction.ADD,
        )
        assertEquals(ofMembers + ofLeavers, decideAll())
    }

    @Test
    fun a_member_who_has_not_arrived_waits() = assertEquals(ofLeavers, decideAll(isTooEarly = true))

    @Test
    fun in_doubt_nothing_is_repaired() = yesAndNo.forEach { isTooEarly ->
        assertEquals(emptyMap(), decideAll(isInDoubt = true, isTooEarly))
    }
}
