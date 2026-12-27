package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.alive
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.BUILT_IN
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.OTHER_BUILT_IN
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.builtIn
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Rules 1 to 6 and 9 for scales: what of a scale here and on the account stays. */
class CombineScaleTest {
    private fun gradeKey(id: String) = key(SyncCollectionType.Grades, id)

    private fun scaleKey(id: String) = key(SyncCollectionType.GradeScales, id)

    private fun PlanRun.grades(scaleId: String) = all<SyncItem.Grade>().filter { it.scaleId == scaleId }

    private fun PlanRun.scales() = all<SyncItem.GradeScale>().map { it.id }.toSet()

    @Test
    fun rule_1_an_untouched_built_in_scale_takes_the_accounts_version_and_extra_grades_go() {
        val theirs = scale(BUILT_IN, g("A", 0.9), g("2", 0.5), name = "Changed")
        val run = PlanRun.of(local(builtIn()), account(theirs))

        assertEquals(theirs, run.all<SyncItem.GradeScale>() + run.grades(BUILT_IN))
        assertEquals(listOf(gradeKey("$BUILT_IN-3")), run.removed)
        assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
    }

    @Test
    fun rule_1_a_grade_which_the_account_has_but_nobody_here_can_read_stays() {
        val theirs = scale(BUILT_IN, g("A", 0.9), name = "Changed")
        val run = PlanRun.of(local(builtIn()), account(theirs, unreadable(gradeKey("$BUILT_IN-2"))))

        assertEquals(listOf("$BUILT_IN-1", "$BUILT_IN-2"), run.grades(BUILT_IN).map { it.id }.sorted())
        assertEquals(listOf(gradeKey("$BUILT_IN-3")), run.removed)
    }

    @Test
    fun rule_2_an_unused_built_in_scale_goes_if_the_account_deleted_it_or_has_rows_without_it() {
        val used = builtIn(OTHER_BUILT_IN)
        val here = local(used, builtIn(), rubric("r", OTHER_BUILT_IN))
        val deleted = builtIn().map { tombstone(it.key) }

        listOf(account(deleted), account(schoolClass("k"))).forEach { theirs ->
            val run = PlanRun.of(here, theirs)
            assertEquals(setOf(OTHER_BUILT_IN), run.scales())
            assertEquals(builtIn().map { it.key }.toSet(), run.removed.toSet())
            assertTrue(run.knownDeleted().isEmpty())
        }
    }

    @Test
    fun rule_2_a_built_in_scale_that_a_rubric_uses_stays_and_comes_back_on_the_account() {
        val here = local(builtIn(), rubric("r", BUILT_IN))
        val deleted = builtIn().map { tombstone(it.key, rev = 7) }
        val run = PlanRun.of(here, account(deleted))

        assertEquals(builtIn(), run.all<SyncItem.GradeScale>() + run.grades(BUILT_IN))
        assertTrue(run.removed.isEmpty() && run.written.isEmpty())
        assertEquals(builtIn().map { it.key }.toSet(), run.knownDeleted())
    }

    @Test
    fun rule_2_a_built_in_scale_that_a_damaged_rubric_uses_stays() {
        val run = PlanRun.of(local(builtIn(), damaged = listOf(damaged("r", BUILT_IN, "r-c"))), account(schoolClass("k")))

        assertTrue(run.removed.isEmpty())
    }

    @Test
    fun rule_3_on_an_account_without_any_row_the_built_in_scales_stay_and_go_up() {
        val run = PlanRun.of(local(builtIn(), builtIn(OTHER_BUILT_IN)), account())

        assertTrue(run.steps.isEmpty())
    }

    @Test
    fun rule_4_the_same_scale_is_only_known() {
        val rows = scale("s", g("1", 0.9), g("2", 0.0))
        val run = PlanRun.of(local(rows), account(rows))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(rows.map { it.key }.toSet(), run.knownAlive())
    }

    /** The place in the list is no content: nothing is copied, and the row which differs in it is sent by the engine. */
    @Test
    fun rule_4_another_place_in_the_list_is_no_other_scale() {
        val run = PlanRun.of(local(scale("s", g("1", 0.9), sortKey = 3)), account(scale("s", g("1", 0.9), sortKey = 8)))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(setOf(gradeKey("s-1")), run.knownAlive())
    }

    @Test
    fun rule_5_a_changed_built_in_scale_wins_over_an_untouched_one_also_in_what_it_removed() {
        val mine = scale(BUILT_IN, g("A", 0.9), g("2", 0.5), name = "Shipped $BUILT_IN")
        val run = PlanRun.of(local(mine), account(builtIn()))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        // The third grade is not here: known as alive, the engine's repair deletes it for all devices.
        assertEquals(builtIn().map { it.key }.toSet(), run.knownAlive())
        assertNull(run.row(gradeKey("$BUILT_IN-3")))
    }

    @Test
    fun rule_6_a_scale_changed_on_both_sides_is_kept_twice_and_everything_that_refers_to_it_follows() {
        val mine = scale("s", g("Mine", 0.8), g("Low", 0.0), name = "Changed here", sortKey = 4, share = "share")
        val theirs = scale("s", g("Theirs", 0.7), g("Low", 0.0))
        val custom = listOf(CustomLevel("l1", "Good", 0.0))
        val here = local(
            mine,
            rubric("r", "s", descriptors = listOf(text("r", "r-content", "s-1"), text("r", "r-style", "gone"))),
            rubric("c", "s", levels = custom, descriptors = listOf(text("c", "c-content", "l1"))),
            evaluation("e", "r"),
            roster("e", "p"),
            cell("e", "p", "r-content", "s-1"),
            cell("e", "p", "r-style", "s-2", exact = 0.25),
            student("p"),
            schoolClass("k"),
        )
        val run = PlanRun.of(here, account(theirs))

        val copy = run.all<SyncItem.GradeScale>().single()
        assertEquals(SyncItem.GradeScale(copy.id, "Changed here", 10.0, 4, "share"), copy)
        assertEquals(listOf("Mine" to 0.8, "Low" to 0.0), run.grades(copy.id).map { it.name to it.percentage })
        assertTrue(run.grades(copy.id).none { it.id == "s-1" || it.id == "s-2" })
        val (first, second) = run.grades(copy.id).map { it.id }
        val rubrics = run.all<SyncItem.Rubric>().associateBy { it.rubric.name }
        assertEquals(copy.id, rubrics.getValue("Rubric c").rubric.gradeScaleId)
        assertEquals(listOf(CustomLevel("l1", "Good", 0.0)), rubrics.getValue("Rubric c").rubric.ownLevels)
        assertEquals(listOf("l1"), rubrics.getValue("Rubric c").rubric.descriptors.map { it.levelKey })
        // "gone" names no grade of the scale here any more and stays as it is.
        assertEquals(listOf(first, "gone"), rubrics.getValue("Rubric r").rubric.descriptors.map { it.levelKey })
        assertEquals(listOf(first, second), run.all<SyncItem.CriterionGrade>().map { it.levelKey })
        assertEquals(listOf(null, 0.25), run.all<SyncItem.CriterionGrade>().map { it.exactPercent })
        assertEquals(setOf(scaleKey("s"), gradeKey("s-1"), gradeKey("s-2")), run.removed.toSet())
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun rule_6_a_grade_deleted_on_the_account_keeps_the_scale_here_as_a_copy() {
        val mine = scale("s", g("1", 0.9), g("2", 0.0))
        val theirs = listOf(mine[0], mine[1], tombstone(mine[2].key))
        val run = PlanRun.of(local(mine), account(theirs))

        val copy = run.all<SyncItem.GradeScale>().single()
        assertEquals(listOf("1", "2"), run.grades(copy.id).map { it.name })
        assertEquals(mine.map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun rule_6_keeps_the_accounts_version_under_the_key_which_a_damaged_rubric_uses() {
        val mine = scale("s", g("Mine", 0.8), g("Extra", 0.4), name = "Changed here")
        val theirs = scale("s", g("Theirs", 0.7))
        val here = local(mine, rubric("r", "s"), damaged = listOf(damaged("d", "s", "d-c")))
        val run = PlanRun.of(here, account(theirs))

        assertEquals(theirs, run.all<SyncItem.GradeScale>().filter { it.id == "s" } + run.grades("s"))
        val copy = run.all<SyncItem.GradeScale>().single { it.id != "s" }
        assertEquals(listOf("Mine", "Extra"), run.grades(copy.id).map { it.name })
        assertEquals(copy.id, run.all<SyncItem.Rubric>().single().rubric.gradeScaleId)
        assertEquals(listOf(gradeKey("s-2")), run.removed.filter { it.collection == SyncCollectionType.Grades })
        assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
    }

    @Test
    fun rule_9_a_scale_which_the_account_deleted_comes_back() {
        val mine = scale("s", g("1", 0.9))
        val run = PlanRun.of(local(mine), account(mine.map { tombstone(it.key, rev = 3) }))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(mine.map { it.key }.toSet(), run.knownDeleted())
        assertEquals(listOf(3L, 3L), run.known.map { it.rev })
    }

    @Test
    fun a_scale_which_the_account_has_but_nobody_can_read_leads_to_no_step() {
        val mine = scale("s", g("1", 0.9))
        val theirs = account(unreadable(scaleKey("s")), mine[1])
        val builtInTheirs = account(unreadable(scaleKey(BUILT_IN)))

        assertTrue(PlanRun.of(local(mine), theirs).let { it.written.isEmpty() && it.removed.isEmpty() })
        assertTrue(PlanRun.of(local(builtIn()), builtInTheirs).steps.isEmpty())
    }

    /** Under the same key the grade here would replace the one of the account's scale, which nobody here can read. */
    @Test
    fun a_grade_that_differs_below_an_unreadable_scale_is_not_written_over() {
        val mine = scale("s", g("1", 0.9), g("2", 0.0))
        val theirs = account(unreadable(scaleKey("s")), scale("s", g("1", 0.7))[1])
        val run = PlanRun.of(local(mine), theirs)

        val copy = run.all<SyncItem.GradeScale>().single()
        assertEquals(listOf(0.9, 0.0), run.grades(copy.id).map { it.percentage })
        assertEquals(mine.map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.known.isEmpty())

        val pinned = local(mine, damaged = listOf(damaged("d", "s", "d-c")))
        assertTrue(PlanRun.of(pinned, theirs).removed.isEmpty())
    }

    @Test
    fun a_scale_with_values_no_model_takes_is_compared_and_kept() {
        val mine = listOf(SyncItem.GradeScale("s", "Broken", 0.0, 0), SyncItem.Grade("s-1", "1", 2.0, "s", 0))
        val run = PlanRun.of(local(mine), account(scale("t", g("1", 0.9), name = "Broken")))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
    }

    @Test
    fun a_grade_whose_scale_is_not_there_is_left_alone() {
        val orphan = SyncItem.Grade("x", "1", 0.5, "gone", 0)
        val run = PlanRun.of(local(orphan), account(alive(orphan)))

        assertEquals(setOf(gradeKey("x")), run.knownAlive())
        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
    }
}
