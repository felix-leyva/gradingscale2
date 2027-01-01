package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.newer
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.at
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.cell
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.damaged
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.roster
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.rubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Rules 7 and 8, and the stale grades, which are all that a combination drops. */
class CombineEvaluationTest {
    private val rubric = rubric("r", "s")
    private val people = listOf(student("p"), student("q"), schoolClass("k"), schoolClass("l"))
    private val rows = listOf(
        evaluation("e", "r"),
        roster("e", "p"),
        roster("e", "q", leftClass = true),
        cell("e", "p", "r-content", "s-1"),
        cell("e", "q", "r-style", "s-2", exact = 0.5),
    )
    private val here = local(rubric, people, rows)

    private fun evaluationKey(id: String) = key(SyncCollectionType.Evaluations, id)

    private fun cellKey(criterionId: String, studentId: String = "p", evaluationId: String = "e") =
        key(SyncCollectionType.CriterionGrades, evaluationId, studentId, criterionId)

    private fun withCell(cell: SyncItem) = account(rubric, evaluation("e", "r"), cell)

    private fun assertCopied(run: PlanRun) {
        val copy = run.all<SyncItem.Evaluation>().single()
        assertTrue(copy.id != "e")
        assertEquals("Evaluation e", copy.name)
        assertEquals(
            listOf(roster(copy.id, "p"), roster(copy.id, "q", leftClass = true)),
            run.all<SyncItem.RosterRow>(),
        )
        assertEquals(
            listOf(cell(copy.id, "p", "r-content", "s-1"), cell(copy.id, "q", "r-style", "s-2", exact = 0.5)),
            run.all<SyncItem.CriterionGrade>(),
        )
        assertEquals(rows.map { it.key }.toSet(), run.removed.toSet())
        assertTrue(run.knownAlive().none { it.components.first() == "e" })
    }

    @Test
    fun rule_7_another_level_in_a_cell_keeps_the_whole_evaluation_twice() =
        assertCopied(PlanRun.of(here, withCell(cell("e", "p", "r-content", "s-2"))))

    @Test
    fun rule_7_another_percent_in_a_cell_keeps_the_whole_evaluation_twice() =
        assertCopied(PlanRun.of(here, withCell(cell("e", "q", "r-style", "s-2", exact = 0.6))))

    @Test
    fun rule_7_another_rubric_or_class_keeps_the_evaluation_twice() {
        assertCopied(PlanRun.of(here, account(rubric, rubric("x", "s"), evaluation("e", "x"))))
        assertCopied(PlanRun.of(here, account(rubric, evaluation("e", "r", classId = "l"))))
    }

    @Test
    fun rule_8_cells_graded_on_one_side_only_are_no_conflict() {
        val theirs = account(rubric, evaluation("e", "r"), cell("e", "p", "r-style", "s-1"), cell("e", "p", "r-content", "s-1"))
        val run = PlanRun.of(here, theirs)

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(setOf(rubric.key, evaluationKey("e"), cellKey("r-content")), run.knownAlive())
    }

    @Test
    fun another_name_of_the_evaluation_is_no_copy_and_the_name_here_is_sent() {
        val run = PlanRun.of(here, account(rubric, evaluation("e", "r", name = "Renamed")))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(setOf(rubric.key), run.knownAlive())
    }

    /** Only after the rubrics are settled do the two agree. */
    @Test
    fun an_evaluation_whose_rubric_became_the_accounts_takes_its_place() {
        val mine = listOf(rubric("r", "s", name = "Shared", share = "x"), evaluation("d", "r"), rows.first().at(3), rows.drop(1))
        val theirs = listOf(
            rubric("t", "s", name = "Shared", share = "x"),
            evaluation("e", "t").at(8),
            cell("e", "p", "t-content", "s-1"),
        )
        val run = PlanRun.of(local(mine, people), account(theirs))

        assertEquals(theirs[1], run.all<SyncItem.Evaluation>().single { it.id == "e" })
        assertEquals(evaluation("d", "t"), run.all<SyncItem.Evaluation>().single { it.id == "d" })
        assertEquals(
            listOf(cell("e", "p", "t-content", "s-1"), cell("e", "q", "t-style", "s-2", exact = 0.5)),
            run.all<SyncItem.CriterionGrade>(),
        )
        assertEquals(theirs.map { it.key }.toSet(), run.knownAlive())
    }

    @Test
    fun an_evaluation_that_the_account_deleted_comes_back_with_its_rows() {
        val deleted = rows.map { tombstone(it.key, rev = 9) }
        val run = PlanRun.of(here, account(rubric, deleted))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(rows.map { it.key }.toSet(), run.knownDeleted())
    }

    /**
     * Under its old id it would come back on another rubric, and a device that still has it could send the old one again. The
     * other evaluation, whose rubric stays, is only revived.
     */
    private fun assertOnlyTheMovedOneIsCopied(run: PlanRun, movedTo: String) {
        val (stayed, copy) = run.all<SyncItem.Evaluation>().sortedBy { it.id != "stays" }
        assertEquals(evaluation("stays", "other"), stayed)
        assertTrue(copy.id != "e")
        assertEquals(evaluation(copy.id, movedTo, name = "Evaluation e"), copy)
        assertEquals(
            setOf(roster("stays", "p"), roster(copy.id, "p"), roster(copy.id, "q", leftClass = true)),
            run.all<SyncItem.RosterRow>().toSet(),
        )
        assertEquals(
            setOf("stays" to "p", copy.id to "p", copy.id to "q"),
            run.all<SyncItem.CriterionGrade>().map { it.evaluationId to it.studentId }.toSet(),
        )
        assertEquals(staying.map { it.key }.toSet(), run.knownDeleted())
        assertTrue(rows.map { it.key }.toSet().all { it in run.removed })
    }

    private val other = rubric("other", "s")
    private val staying = listOf(evaluation("stays", "other"), roster("stays", "p"), cell("stays", "p", "other-content", "s-1"))

    @Test
    fun a_deleted_evaluation_whose_rubric_became_a_copy_comes_back_under_a_new_id() {
        val changed = rubric.copy(rubric = rubric.rubric.copy(name = "Changed here"))
        val here = local(changed, other, people, rows, staying)
        val schema = SyncCollectionType.Evaluations.schema

        listOf(schema, schema + 1).forEach { ofTombstone ->
            val deleted = (rows + staying).map { tombstone(it.key, schema = ofTombstone) }
            val run = PlanRun.of(here, account(rubric, other, deleted))

            assertOnlyTheMovedOneIsCopied(run, movedTo = run.all<SyncItem.Rubric>().single { it.rubric.name == "Changed here" }.rubric.id)
        }
    }

    @Test
    fun a_deleted_evaluation_whose_rubric_became_the_accounts_comes_back_under_a_new_id() {
        val mine = rubric("r", "s", name = "Shared", share = "x")
        val theirs = rubric("t", "s", name = "Shared", share = "x")
        val run = PlanRun.of(
            local(mine, other, people, rows, staying),
            account(theirs, other, (rows + staying).map { tombstone(it.key) }),
        )

        assertOnlyTheMovedOneIsCopied(run, movedTo = "t")
    }

    @Test
    fun a_cell_that_differs_below_an_unreadable_evaluation_is_not_written_over() {
        val theirs = account(rubric, unreadable(evaluationKey("e")), cell("e", "p", "r-content", "s-2"))
        val agreeing = account(rubric, unreadable(evaluationKey("e")), cell("e", "p", "r-content", "s-1"))

        assertCopied(PlanRun.of(here, theirs))
        assertTrue(PlanRun.of(here, agreeing).let { it.written.isEmpty() && it.removed.isEmpty() })
    }

    /** Kept under its key, the evaluation would later be written over the account's with another rubric. */
    @Test
    fun an_evaluation_that_moved_to_a_copied_rubric_is_copied_too_if_the_accounts_cannot_be_read() {
        val changed = rubric.copy(rubric = rubric.rubric.copy(name = "Changed here"))
        val run = PlanRun.of(local(changed, people, rows), account(rubric, unreadable(evaluationKey("e"))))

        val copy = run.all<SyncItem.Evaluation>().single()
        assertTrue(copy.id != "e" && copy.rubricId != "r")
        assertTrue(rows.map { it.key }.toSet().all { it in run.removed })
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun a_cell_that_nobody_can_read_is_no_conflict() {
        val theirs = account(rubric, evaluation("e", "r"), unreadable(cellKey("r-content")))
        val sameOfNewerApp = account(rubric, evaluation("e", "r"), newer(cell("e", "p", "r-content", "s-1")))

        listOf(theirs, sameOfNewerApp).forEach { account ->
            val run = PlanRun.of(here, account)
            assertTrue(run.written.isEmpty() && run.removed.isEmpty())
            assertTrue(cellKey("r-content") !in run.knownAlive())
        }
    }

    /** Kept, the rows here would be written over those of the newer app one day. */
    @Test
    fun a_difference_in_a_row_of_a_newer_app_keeps_the_evaluation_twice() {
        assertCopied(PlanRun.of(here, account(rubric, evaluation("e", "r"), newer(cell("e", "p", "r-content", "s-2")))))
        assertCopied(PlanRun.of(here, account(rubric, rubric("x", "s"), newer(evaluation("e", "x")))))
        assertCopied(PlanRun.of(here, account(rubric, newer(evaluation("e", "r", classId = "l")))))
        assertTrue(PlanRun.of(here, account(rubric, newer(evaluation("e", "r")))).removed.isEmpty())
    }

    /** Only a database where an earlier version of sync gave an evaluation another rubric has such a grade. */
    private val stale = cell("e", "p", "old-criterion", "s-1")

    private fun assertDropped(run: PlanRun) {
        assertTrue(run.written.filterIsInstance<SyncItem.CriterionGrade>().none { it.criterionId == "old-criterion" })
        assertTrue(run.all<SyncItem.CriterionGrade>().none { it.criterionId == "old-criterion" })
        assertTrue(run.removed.any { it.collection == SyncCollectionType.CriterionGrades && it.components.last() == "old-criterion" })
        assertTrue(run.known.none { it.key.components.last() == "old-criterion" })
    }

    @Test
    fun a_stale_grade_is_dropped_also_in_an_upload_to_an_empty_account() {
        val run = PlanRun.of(local(rubric, people, rows, stale), account())

        assertDropped(run)
        assertEquals(listOf(stale.key), run.removed)
        assertTrue(run.written.isEmpty())
    }

    /** Otherwise the tombstone would be revived, and the server would take the grade from nobody. */
    @Test
    fun a_stale_grade_that_the_account_deleted_stays_deleted() {
        assertDropped(PlanRun.of(local(rubric, people, rows, stale), account(rubric, tombstone(stale.key))))
    }

    @Test
    fun a_stale_grade_that_the_account_has_is_no_conflict() {
        val theirs = account(rubric, evaluation("e", "r"), cell("e", "p", "old-criterion", "s-2"))
        val run = PlanRun.of(local(rubric, people, rows, stale), theirs)

        assertDropped(run)
        assertEquals(listOf("e"), run.all<SyncItem.Evaluation>().map { it.id })
    }

    @Test
    fun a_moved_evaluation_takes_no_stale_grade_along() {
        val changed = rubric.copy(rubric = rubric.rubric.copy(name = "Changed here"))
        val run = PlanRun.of(local(changed, people, rows, stale), account(rubric, evaluation("e", "r")))

        assertDropped(run)
        assertEquals(2, run.all<SyncItem.CriterionGrade>().size)
        assertTrue(run.all<SyncItem.Evaluation>().single().id != "e")
    }

    @Test
    fun a_damaged_rubric_drops_its_stale_grades_and_copies_the_others_where_a_cell_differs() {
        val local = local(people, rows, stale, damaged = listOf(damaged("r", "s", "r-content", "r-style")))
        val run = PlanRun.of(local, account(rubric, evaluation("e", "r"), cell("e", "p", "r-content", "s-2")))

        assertDropped(run)
        val copy = run.all<SyncItem.Evaluation>().single()
        assertEquals(
            listOf(cell(copy.id, "p", "r-content", "s-1"), cell(copy.id, "q", "r-style", "s-2", exact = 0.5)),
            run.all<SyncItem.CriterionGrade>(),
        )
    }

    /** Cells which the account left behind of a deleted evaluation are about to go there too. */
    @Test
    fun a_cell_left_behind_of_a_deleted_evaluation_is_no_conflict() {
        val theirs = account(rubric, tombstone(evaluationKey("e")), cell("e", "p", "r-content", "s-2"))
        val run = PlanRun.of(here, theirs)

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(setOf(evaluationKey("e")), run.knownDeleted())
    }

    @Test
    fun an_evaluation_without_pupils_is_copied_too() {
        val run = PlanRun.of(local(rubric, people, evaluation("e", "r")), account(rubric, evaluation("e", "x")))

        assertTrue(run.all<SyncItem.Evaluation>().single().id != "e")
        assertEquals(listOf(evaluationKey("e")), run.removed)
    }

    @Test
    fun a_rubric_that_is_not_named_cannot_make_grades_stale() {
        assertFailsWith<IllegalArgumentException> {
            LocalContent(persistentListOf(evaluation("e", "r")), persistentListOf())
        }
    }
}
