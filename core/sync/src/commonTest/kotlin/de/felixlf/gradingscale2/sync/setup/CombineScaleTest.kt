package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.alive
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.broken
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.newer
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.BUILT_IN
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.OTHER_BUILT_IN
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.at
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

    /** Kept, it would be marked as changed and written over the account's grade once an app can read that. */
    @Test
    fun rule_1_a_grade_which_the_account_has_but_nobody_here_can_read_goes_too() {
        val theirs = scale(BUILT_IN, g("A", 0.9), name = "Changed")
        val run = PlanRun.of(local(builtIn()), account(theirs, unreadable(gradeKey("$BUILT_IN-2"))))

        assertEquals(theirs, run.all<SyncItem.GradeScale>() + run.grades(BUILT_IN))
        assertEquals(setOf(gradeKey("$BUILT_IN-2"), gradeKey("$BUILT_IN-3")), run.removed.toSet())
        assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
    }

    /** The account changed one grade and removed another: both would change the results of the evaluation here. */
    @Test
    fun rule_1_a_built_in_scale_that_a_rubric_here_uses_is_kept_as_a_copy_if_the_accounts_differs() {
        val theirs = scale(BUILT_IN, g("1", 0.95), g("2", 0.5), name = "Shipped $BUILT_IN")
        val run = PlanRun.of(local(builtIn(), graded("$BUILT_IN-3")), account(theirs))

        val copy = run.all<SyncItem.GradeScale>().single()
        assertTrue(copy.id != BUILT_IN)
        assertEquals(listOf("1" to 0.9, "2" to 0.5, "6" to 0.0), run.grades(copy.id).map { it.name to it.percentage })
        assertEquals(copy.id, run.all<SyncItem.Rubric>().single().rubric.gradeScaleId)
        assertEquals(run.grades(copy.id).last().id, run.all<SyncItem.CriterionGrade>().single().levelKey)
        assertEquals(builtIn().map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun rule_1_a_built_in_scale_that_a_damaged_rubric_uses_is_copied_beside_the_accounts() {
        val theirs = scale(BUILT_IN, g("A", 0.9), name = "Changed")
        val run = PlanRun.of(local(builtIn(), damaged = listOf(damaged("d", BUILT_IN, "d-c"))), account(theirs))

        assertEquals(theirs, run.all<SyncItem.GradeScale>().filter { it.id == BUILT_IN } + run.grades(BUILT_IN))
        val copy = run.all<SyncItem.GradeScale>().single { it.id != BUILT_IN }
        assertEquals(listOf("1", "2", "6"), run.grades(copy.id).map { it.name })
        assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
    }

    @Test
    fun rule_4_a_used_built_in_scale_that_is_the_same_on_the_account_is_only_known() {
        val run = PlanRun.of(local(builtIn(), graded("$BUILT_IN-3")), account(builtIn()))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(builtIn().map { it.key }.toSet(), run.knownAlive())
    }

    /** An evaluation on the built-in scale with one graded cell. */
    private fun graded(levelKey: String) = listOf(
        rubric("r", BUILT_IN),
        evaluation("e", "r"),
        roster("e", "p"),
        cell("e", "p", "r-content", levelKey),
        student("p"),
        schoolClass("k"),
    )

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

    /** The place in the list is no content: nothing is copied, and the row which differs in it becomes the account's. */
    @Test
    fun rule_4_another_place_in_the_list_is_no_other_scale() {
        val mine = scale("s", g("1", 0.9), g("2", 0.0), sortKey = 3)
        val theirs = listOf(mine[0].at(8), mine[1], mine[2].at(7))

        listOf(emptyList(), listOf(damaged("d", "s", "d-c"))).forEach { damaged ->
            val run = PlanRun.of(local(mine, damaged = damaged), account(theirs))

            assertEquals(listOf(theirs[0], theirs[2]), run.written)
            assertTrue(run.removed.isEmpty())
            assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
        }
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
    fun rule_5_an_equal_grade_takes_the_accounts_place_and_the_changed_one_stays() {
        val mine = scale(BUILT_IN, g("1", 0.95), g("2", 0.5), g("6", 0.0), name = "Shipped $BUILT_IN")
        val run = PlanRun.of(local(mine[0], mine[1].at(4), mine[2].at(5), mine[3]), account(builtIn()))

        assertEquals(listOf(builtIn()[2]), run.written)
        assertEquals(mine[1].at(4), run.row(gradeKey("$BUILT_IN-1")))
        assertTrue(run.removed.isEmpty())
        assertEquals(builtIn().map { it.key }.toSet(), run.knownAlive())
    }

    /** Changed here, with the third grade removed. */
    private val changedHere = scale(BUILT_IN, g("A", 0.9), g("2", 0.5), name = "Shipped $BUILT_IN")

    @Test
    fun rule_5_does_not_count_for_a_scale_that_a_rubric_of_the_account_uses() {
        val run = PlanRun.of(local(changedHere), account(rubric("x", OTHER_BUILT_IN), builtIn(), graded("$BUILT_IN-3")))

        val copy = run.all<SyncItem.GradeScale>().single()
        assertTrue(copy.id != BUILT_IN)
        assertEquals(listOf("A", "2"), run.grades(copy.id).map { it.name })
        assertEquals(changedHere.map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun rule_5_does_not_count_while_a_rubric_of_the_account_may_be_hidden() {
        val hidden = listOf(
            account(builtIn(), unreadable(key(SyncCollectionType.Rubrics, "x"))),
            account(builtIn(), alive(rubric("x", OTHER_BUILT_IN), schema = 2)),
            account(builtIn(), broken = listOf(broken("rubrics~!!"))),
        )

        hidden.forEach { theirs ->
            val run = PlanRun.of(local(changedHere), theirs)
            assertTrue(run.all<SyncItem.GradeScale>().single().id != BUILT_IN)
            assertTrue(run.known.isEmpty())
        }
    }

    @Test
    fun rule_5_a_damaged_rubric_here_gets_the_accounts_version_if_a_rubric_there_uses_it() {
        val here = local(changedHere, damaged = listOf(damaged("d", BUILT_IN, "d-c")))
        val run = PlanRun.of(here, account(builtIn(), rubric("x", BUILT_IN)))

        assertEquals(builtIn(), run.all<SyncItem.GradeScale>().filter { it.id == BUILT_IN } + run.grades(BUILT_IN))
        assertEquals(2, run.all<SyncItem.GradeScale>().size)
        assertEquals(builtIn().map { it.key }.toSet(), run.knownAlive())
    }

    @Test
    fun rule_5_still_counts_beside_rubrics_of_other_scales_and_other_rows_that_nobody_can_read() {
        val others = listOf(rubric("x", OTHER_BUILT_IN), tombstone(rubric("y", BUILT_IN).key), unreadable(student("p").key))
        val run = PlanRun.of(local(changedHere), account(builtIn(), others))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(builtIn().map { it.key }.toSet(), run.knownAlive())
    }

    /** An extra grade that a teacher added there: "untouched" would be only half the truth, and its key does not say so. */
    private val hiddenGrades = listOf(gradeKey("$BUILT_IN-extra"), gradeKey("x")).map { unreadable(it) }
    private val sharperHere = scale(BUILT_IN, g("1", 0.95), g("2", 0.5), g("6", 0.0), name = "Shipped $BUILT_IN")

    private fun PlanRun.percentages(scaleId: String) = grades(scaleId).map { it.percentage }

    @Test
    fun rule_5_does_not_count_while_a_grade_of_the_account_may_be_hidden() = hiddenGrades.forEach { hidden ->
        val run = PlanRun.of(local(sharperHere), account(builtIn(OTHER_BUILT_IN), builtIn(), hidden))

        val copy = run.all<SyncItem.GradeScale>().single()
        assertTrue(copy.id != BUILT_IN)
        assertEquals(listOf(0.95, 0.5, 0.0), run.percentages(copy.id))
        assertEquals(sharperHere.map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun rule_5_a_damaged_rubric_here_gets_the_accounts_version_if_a_grade_there_may_be_hidden() = hiddenGrades.forEach { hidden ->
        val here = local(sharperHere, damaged = listOf(damaged("d", BUILT_IN, "d-c")))
        val run = PlanRun.of(here, account(builtIn(), hidden))

        assertEquals(builtIn(), run.all<SyncItem.GradeScale>().filter { it.id == BUILT_IN } + run.grades(BUILT_IN))
        assertEquals(builtIn().map { it.key }.toSet(), run.knownAlive())
        val copy = run.all<SyncItem.GradeScale>().single { it.id != BUILT_IN }
        assertEquals(listOf(0.95, 0.5, 0.0), run.percentages(copy.id))
    }

    /** A row of a newer schema tells whose grade it is, and a deleted one is nobody's. */
    @Test
    fun rule_5_still_counts_beside_grades_that_cannot_belong_to_the_scale() {
        val other = builtIn(OTHER_BUILT_IN)
        val harmless = listOf(tombstone(gradeKey("$BUILT_IN-extra")), other.dropLast(1) + newer(other.last()))

        harmless.forEach { rows ->
            val run = PlanRun.of(local(sharperHere), account(rows, builtIn()))

            assertTrue(run.written.isEmpty() && run.removed.isEmpty(), "$rows")
            assertEquals(builtIn().map { it.key }.toSet(), run.knownAlive())
        }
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

    /** The damaged rubric may need that grade, and nothing else takes its place. */
    @Test
    fun rule_6_keeps_a_grade_that_nobody_can_read_on_the_account_for_a_damaged_rubric() {
        val mine = scale("s", g("Mine", 0.8), g("Extra", 0.4), g("Low", 0.0))
        val theirs = scale("s", g("Theirs", 0.7))
        val run = PlanRun.of(local(mine, damaged = listOf(damaged("d", "s", "d-c"))), account(theirs, unreadable(gradeKey("s-2"))))

        assertEquals(listOf("Theirs", "Extra"), run.grades("s").sortedBy { it.id }.map { it.name })
        assertEquals(listOf(gradeKey("s-3")), run.removed)
        assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
    }

    /** A known limit, only for rows that cannot even be decoded: the value here later wins, whatever the account's is. */
    @Test
    fun a_grade_that_nobody_can_read_on_the_account_is_no_difference_of_a_scale_in_use() {
        val hidden = unreadable(gradeKey("s-2"))
        val here = local(scale("s", g("1", 0.9), g("2", 0.0)), rubric("r", "s"))
        val same = PlanRun.of(here, account(scale("s", g("1", 0.9)), hidden))
        val differs = PlanRun.of(here, account(scale("s", g("1", 0.8)), hidden))

        assertTrue(same.written.isEmpty() && same.removed.isEmpty())
        assertEquals(setOf(scaleKey("s"), gradeKey("s-1")), same.knownAlive())
        assertTrue(differs.all<SyncItem.GradeScale>().single().id != "s")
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

        assertTrue(PlanRun.of(local(mine), theirs).let { it.written.isEmpty() && it.removed.isEmpty() })
    }

    /** Nobody here uses it, and its grades would be written over those that the account has changed. */
    @Test
    fun an_unused_built_in_scale_goes_if_the_accounts_cannot_be_read() {
        val changed = scale(BUILT_IN, g("1", 0.7))[1]
        val run = PlanRun.of(local(builtIn()), account(unreadable(scaleKey(BUILT_IN)), changed))

        assertEquals(builtIn().map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.written.isEmpty() && run.known.isEmpty())
    }

    @Test
    fun a_used_built_in_scale_moves_away_if_the_accounts_cannot_be_read_and_a_grade_of_it_differs() {
        val here = local(builtIn(), graded("$BUILT_IN-3"))
        val same = PlanRun.of(here, account(unreadable(scaleKey(BUILT_IN)), builtIn().drop(1)))
        val differs = PlanRun.of(here, account(unreadable(scaleKey(BUILT_IN)), scale(BUILT_IN, g("1", 0.7))[1]))

        assertTrue(same.written.isEmpty() && same.removed.isEmpty())
        assertTrue(differs.all<SyncItem.GradeScale>().single().id != BUILT_IN)
        assertTrue(differs.known.isEmpty())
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

    /** The damaged rubric gets the account's version, as below a header that this app reads, and nothing of it is known. */
    @Test
    fun a_scale_of_a_damaged_rubric_is_copied_beside_the_accounts_with_a_newer_header() {
        val mine = scale("s", g("1", 0.9), g("2", 0.0))
        val theirs = scale("s", g("1", 0.7))
        val here = local(mine, rubric("r", "s"), damaged = listOf(damaged("d", "s", "d-c")))
        val run = PlanRun.of(here, account(newer(theirs[0]), theirs[1]))

        assertEquals(theirs, run.all<SyncItem.GradeScale>().filter { it.id == "s" } + run.grades("s"))
        val copy = run.all<SyncItem.GradeScale>().single { it.id != "s" }
        assertEquals(listOf(0.9, 0.0), run.grades(copy.id).map { it.percentage })
        assertEquals(copy.id, run.all<SyncItem.Rubric>().single().rubric.gradeScaleId)
        assertEquals(listOf(gradeKey("s-2")), run.removed)
        assertEquals(setOf(gradeKey("s-1")), run.knownAlive())
        val same = PlanRun.of(here, account(newer(mine[0]), mine.drop(1)))
        assertTrue(same.written.isEmpty() && same.removed.isEmpty())
    }

    /** A known limit: the scale cannot move, so what the account still has below it joins it. */
    @Test
    fun a_scale_of_a_damaged_rubric_stays_although_the_account_has_other_grades_below_a_header_that_is_gone() {
        val mine = scale("s", g("1", 0.9))
        val here = local(mine, damaged = listOf(damaged("d", "s", "d-c")))
        val leftBehind = listOf(scale("s", g("1", 0.9), g("2", 0.0)).last(), scale("s", g("1", 0.7)).last())

        leftBehind.flatMap { listOf(account(tombstone(mine[0].key), it), account(it)) }.forEach {
            val run = PlanRun.of(here, it)
            assertTrue(run.written.isEmpty() && run.removed.isEmpty())
            assertTrue(run.knownAlive().isEmpty())
        }
    }

    /** The scale "s" with three grades and an evaluation on it. */
    private val inUse = scale("s", g("1", 0.9), g("2", 0.5), g("3", 0.0))

    private fun assertMovesAway(mine: List<SyncItem>, vararg theirs: Any) {
        val id = (mine.first() as SyncItem.GradeScale).id
        val run = PlanRun.of(local(mine, rubric("r", id)), account(*theirs))

        val copy = run.all<SyncItem.GradeScale>().single()
        assertTrue(copy.id != id)
        assertEquals(copy.id, run.all<SyncItem.Rubric>().single().rubric.gradeScaleId)
        val content = mine.filterIsInstance<SyncItem.Grade>().map { it.name to it.percentage }
        assertEquals(content, run.grades(copy.id).map { it.name to it.percentage })
        assertEquals(mine.map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.knownAlive().none { it in mine.map { row -> row.key } })
    }

    @Test
    fun a_scale_in_use_gets_no_extra_grade_of_an_account_with_a_newer_or_unreadable_header() {
        val fewer = inUse.dropLast(1)

        assertMovesAway(fewer, newer(inUse[0]), inUse.drop(1))
        assertMovesAway(fewer, unreadable(scaleKey("s")), inUse.drop(1))
        assertMovesAway(fewer, unreadable(scaleKey("s")), fewer.drop(1), newer(inUse.last()))
    }

    /** The rubric of the account must not get it either. */
    @Test
    fun an_extra_grade_here_is_not_sent_into_a_scale_with_a_newer_or_unreadable_header() {
        val theirs = inUse.drop(1).dropLast(1)

        assertMovesAway(inUse, newer(inUse[0]), theirs, rubric("x", "s"))
        assertMovesAway(inUse, unreadable(scaleKey("s")), theirs, rubric("x", "s"))
    }

    @Test
    fun a_grade_removed_here_from_a_built_in_scale_in_use_does_not_come_back() {
        val removed = builtIn().dropLast(1)

        assertMovesAway(removed, newer(builtIn()[0]), builtIn().drop(1))
        assertMovesAway(removed, unreadable(scaleKey(BUILT_IN)), builtIn().drop(1))
        // Rule 5 deletes on the server: not for a scale which this app does not know whole.
        assertMovesAway(removed, builtIn().dropLast(1), newer(builtIn().last()))
    }

    @Test
    fun a_grade_that_a_newer_app_changed_is_not_written_over_by_an_untouched_built_in_scale_in_use() {
        val grade = builtIn()[2] as SyncItem.Grade

        assertMovesAway(builtIn(), builtIn() - grade, newer(grade.copy(percentage = 0.6)), rubric("x", BUILT_IN))
    }

    @Test
    fun an_extra_grade_of_a_newer_app_does_not_join_a_scale_in_use() =
        assertMovesAway(inUse.dropLast(1), inUse.dropLast(1), newer(inUse.last()))

    @Test
    fun another_name_or_total_in_a_newer_header_is_a_difference() {
        val header = inUse[0] as SyncItem.GradeScale

        assertMovesAway(inUse, newer(header.copy(name = "Renamed")), inUse.drop(1))
        assertMovesAway(inUse, newer(header.copy(totalPoints = 15.0)), inUse.drop(1))
    }

    /** Known would mean that this app has all of it. */
    @Test
    fun the_same_scale_from_a_newer_app_stays_and_is_not_known() {
        val run = PlanRun.of(local(inUse, rubric("r", "s")), account(inUse.map { newer(it) }))

        assertTrue(run.steps.isEmpty())
    }

    @Test
    fun a_damaged_rubric_gets_the_accounts_version_also_with_a_grade_of_a_newer_app() {
        val changed = (inUse[1] as SyncItem.Grade).copy(percentage = 0.95)
        val here = local(inUse, damaged = listOf(damaged("d", "s", "d-c")))
        val run = PlanRun.of(here, account(inUse[0], newer(changed), inUse.drop(2)))

        assertEquals(listOf(0.95, 0.5, 0.0), run.grades("s").sortedBy { it.id }.map { it.percentage })
        assertEquals(2, run.all<SyncItem.GradeScale>().size)
        assertTrue(changed.key !in run.knownAlive())
    }

    /** A device deleted the scale without knowing this grade: the scale that comes back must not get it. */
    @Test
    fun a_grade_left_behind_below_a_deleted_scale_does_not_join_the_one_in_use() {
        val deleted = inUse.dropLast(1).map { tombstone(it.key) }

        assertMovesAway(inUse.dropLast(1), deleted, inUse.last())
        assertMovesAway(inUse.dropLast(1), deleted, newer(inUse.last()))
        val known = PlanRun.of(local(inUse, rubric("r", "s")), account(deleted, inUse.last()))
        assertTrue(known.removed.isEmpty())
        assertEquals(inUse.dropLast(1).map { it.key }.toSet(), known.knownDeleted())
    }

    /** The value of the other device, where the header is only missing or a third device brings the scale back. */
    @Test
    fun a_grade_that_differs_below_a_header_that_is_gone_is_not_written_over() {
        val grade = inUse[2] as SyncItem.Grade
        val leftBehind = listOf(
            grade.copy(percentage = 0.6),
            grade.copy(name = "Renamed"),
            newer(grade.copy(percentage = 0.6)),
            listOf(inUse[1], grade.copy(percentage = 0.6)),
        )

        leftBehind.forEach { theirs ->
            assertMovesAway(inUse, tombstone(scaleKey("s")), theirs)
            assertMovesAway(inUse, theirs)
        }
    }

    @Test
    fun an_equal_grade_below_a_header_that_is_gone_keeps_the_scale() = listOf(inUse[2], inUse[2].at(7)).forEach { theirs ->
        val here = local(inUse, rubric("r", "s"))
        val deleted = PlanRun.of(here, account(tombstone(scaleKey("s")), theirs))
        val missing = PlanRun.of(here, account(theirs))

        listOf(deleted, missing).forEach { run ->
            assertEquals(setOf("s"), run.scales())
            assertTrue(run.removed.isEmpty())
            assertEquals(theirs, run.row(theirs.key))
            assertEquals(setOf(theirs.key), run.knownAlive())
        }
        assertEquals(setOf(scaleKey("s")), deleted.knownDeleted())
        assertTrue(missing.knownDeleted().isEmpty())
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
