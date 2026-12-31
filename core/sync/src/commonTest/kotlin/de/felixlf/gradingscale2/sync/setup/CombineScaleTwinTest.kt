package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.newer
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.cell
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.damaged
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.g
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.roster
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.rubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.scale
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rule 10: the same scale under two keys becomes one, the account's, and only if it is exactly the same. */
class CombineScaleTwinTest {
    private fun sameScale(id: String, sortKey: Long = 0) = scale(id, g("Good", 0.5), g("Bad", 0.0), name = "Same", sortKey = sortKey)

    private fun PlanRun.scales() = all<SyncItem.GradeScale>().map { it.id }.sorted()

    private fun scaleKey(id: String) = key(SyncCollectionType.GradeScales, id)

    @Test
    fun rubrics_and_grades_move_to_the_accounts_scale_by_their_place_in_it() {
        // Stored in another order than by percentage, and two grades that tie.
        val mine = scale("mine", g("Bad", 0.0), g("Good", 0.5), g("Also good", 0.5), name = "Same")
        val theirs = scale("theirs", g("Good", 0.5), g("Also good", 0.5), g("Bad", 0.0), name = "Same")
        val here = local(
            mine,
            rubric("r", "mine", descriptors = listOf(text("r", "r-content", "mine-1"), text("r", "r-style", "mine-3"))),
            evaluation("e", "r"),
            roster("e", "p"),
            cell("e", "p", "r-content", "mine-2"),
            student("p"),
            schoolClass("k"),
        )
        val run = PlanRun.of(here, account(scale("other", g("Good", 0.6), name = "Same"), theirs))

        assertEquals(listOf("theirs"), run.scales())
        assertEquals(theirs.drop(1), run.all<SyncItem.Grade>())
        val stored = run.all<SyncItem.Rubric>().single().rubric
        assertEquals("theirs", stored.gradeScaleId)
        assertEquals(listOf("theirs-3", "theirs-2"), stored.descriptors.map { it.levelKey })
        assertEquals("theirs-1", run.all<SyncItem.CriterionGrade>().single().levelKey)
        assertEquals(mine.map { it.key }.toSet(), run.removed.toSet())
        assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
    }

    @Test
    fun two_equal_scales_here_and_one_on_the_account_become_two() {
        val run = PlanRun.of(local(sameScale("b", sortKey = 2), sameScale("a", sortKey = 1)), account(sameScale("t")))

        assertEquals(listOf("b", "t"), run.scales())
    }

    @Test
    fun one_here_takes_one_of_two_equal_scales_on_the_account() {
        val run = PlanRun.of(local(sameScale("m")), account(sameScale("t"), sameScale("u")))

        assertEquals(listOf("t"), run.scales())
        assertEquals(sameScale("t").map { it.key }.toSet(), run.knownAlive())
    }

    @Test
    fun a_scale_of_the_account_with_a_key_that_is_here_is_not_paired_again() {
        val here = local(sameScale("a"), sameScale("m"))
        val run = PlanRun.of(here, account(sameScale("a")))

        assertEquals(listOf("a", "m"), run.scales())
    }

    @Test
    fun nothing_is_paired_that_differs_in_name_total_grades_or_order() {
        val others = listOf(
            scale("t", g("Good", 0.5), g("Bad", 0.0), name = "Other"),
            scale("u", g("Good", 0.5), g("Bad", 0.0), name = "Same", total = 20.0),
            scale("v", g("Good", 0.6), g("Bad", 0.0), name = "Same"),
            scale("w", g("Good", 0.5), name = "Same"),
            scale("x", g("Bad", 0.5), g("Good", 0.0), name = "Same"),
        )
        val run = PlanRun.of(local(sameScale("m")), account(others))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
    }

    @Test
    fun a_scale_that_the_account_deleted_comes_back_instead_of_being_paired() {
        val run = PlanRun.of(local(sameScale("m")), account(tombstone(scaleKey("m")), sameScale("t")))

        assertTrue(run.removed.isEmpty())
        assertEquals(setOf(scaleKey("m")), run.knownDeleted())
    }

    /** A known limit: the scale could become "t", but a grade left behind under its key makes a copy, equal or not to one there. */
    @Test
    fun a_scale_with_another_grade_below_its_missing_header_is_copied_instead_of_being_paired() {
        val leftBehind = scale("m", g("Good", 0.7)).last()
        val run = PlanRun.of(local(sameScale("m")), account(leftBehind, sameScale("t")))

        assertEquals(listOf("Good" to 0.5, "Bad" to 0.0), run.all<SyncItem.Grade>().map { it.name to it.percentage })
        assertTrue(run.scales().single() !in listOf("m", "t"))
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun a_scale_that_a_damaged_rubric_uses_is_not_paired() {
        val here = local(sameScale("m"), damaged = listOf(damaged("d", "m", "d-c")))

        assertTrue(PlanRun.of(here, account(sameScale("t"))).removed.isEmpty())
    }

    @Test
    fun with_a_grade_that_nobody_can_read_no_scale_of_the_account_is_known_to_be_whole() {
        val theirs = account(sameScale("t"), unreadable(key(SyncCollectionType.Grades, "t-3")))
        val newerHeader = account(newer(sameScale("t").first()), sameScale("t").drop(1))

        assertTrue(PlanRun.of(local(sameScale("m")), theirs).removed.isEmpty())
        assertTrue(PlanRun.of(local(sameScale("m")), newerHeader).removed.isEmpty())
    }

    /** Which one is merged must not depend on the order in which the rows were read. */
    @Test
    fun of_two_equal_scales_the_first_in_the_list_and_then_by_id_takes_the_accounts() {
        fun left(vararg mine: List<SyncItem>) = PlanRun.of(local(*mine), account(sameScale("t"))).scales()

        assertEquals(listOf("a", "t"), left(sameScale("a", sortKey = 2), sameScale("b", sortKey = 1)))
        assertEquals(listOf("b", "t"), left(sameScale("b", sortKey = 1), sameScale("a", sortKey = 1)))
        assertEquals(listOf("b", "t"), left(sameScale("a", sortKey = 1), sameScale("b", sortKey = 1)))
    }

    /** Equal percentages: the place in the list, then the id, says which grade is which. */
    @Test
    fun grades_that_tie_are_paired_in_the_order_of_their_creation() {
        fun tied(id: String, first: String, second: String) = listOf(
            SyncItem.GradeScale(id, "Same", 10.0, 0),
            SyncItem.Grade(second, "Pass", 0.5, id, sortKey = 2),
            SyncItem.Grade(first, "Pass", 0.5, id, sortKey = 1),
        )
        val here = local(tied("m", first = "z", second = "a"), rubric("r", "m", descriptors = listOf(text("r", "r-content", "z"))))
        val run = PlanRun.of(here, account(tied("t", first = "t-a", second = "t-b")))

        assertEquals("t-a", run.all<SyncItem.Rubric>().single().rubric.descriptors.single().levelKey)
    }

    @Test
    fun grades_that_tie_in_the_list_too_are_paired_by_id() {
        fun tied(id: String) = listOf(
            SyncItem.GradeScale(id, "Same", 10.0, 0),
            SyncItem.Grade("$id-b", "Pass", 0.5, id, sortKey = 1),
            SyncItem.Grade("$id-a", "Pass", 0.5, id, sortKey = 1),
        )
        val here = local(tied("m"), rubric("r", "m", descriptors = listOf(text("r", "r-content", "m-a"))))
        // The account's rows arrive in the other order.
        val run = PlanRun.of(here, account(tied("t").reversed()))

        assertEquals("t-a", run.all<SyncItem.Rubric>().single().rubric.descriptors.single().levelKey)
    }

    @Test
    fun a_row_that_nobody_can_read_and_that_is_no_grade_prevents_no_pairing() {
        val theirs = account(sameScale("t"), unreadable(key(SyncCollectionType.Students, "p")))

        assertEquals(listOf("t"), PlanRun.of(local(sameScale("m")), theirs).scales())
    }

    @Test
    fun a_scale_with_a_total_or_percentage_no_model_takes_is_not_paired() {
        val unusable = listOf(0.0 to 0.5, -1.0 to 0.5, Double.POSITIVE_INFINITY to 0.5, 10.0 to 1.5, 10.0 to -0.1)
        val usable = scale("u", g("Good", 0.5), name = "Same")

        unusable.forEach { (total, percentage) ->
            fun broken(id: String) = scale(id, g("Good", percentage), name = "Same", total = total)
            assertTrue(PlanRun.of(local(broken("m")), account(broken("t"), usable)).removed.isEmpty(), "$total $percentage")
            // One of the account is passed over, and the next is taken.
            assertEquals(listOf("u"), PlanRun.of(local(scale("m", g("Good", 0.5), name = "Same")), account(broken("t"), usable)).scales())
        }
    }

    @Test
    fun the_lowest_and_the_highest_percentage_are_usable() {
        fun edges(id: String) = scale(id, g("All", 1.0), g("None", 0.0), name = "Same")

        assertEquals(listOf("t"), PlanRun.of(local(edges("m")), account(edges("t"))).scales())
    }
}
