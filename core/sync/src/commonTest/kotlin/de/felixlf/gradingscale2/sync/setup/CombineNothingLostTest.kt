package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.alive
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.broken
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.page
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.cell
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.g
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.member
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.roster
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.rubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.scale
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rows that refer to nothing that moves (rule 12), what the account deleted, and a chain of copies. */
class CombineNothingLostTest {
    private val people = listOf(schoolClass("k"), student("p"), member("k", "p"), evaluation("e", "r"), roster("e", "p"))
    private val graded = listOf(rubric("r", "s"), cell("e", "p", "r-content", "s-1")) + people

    /** Two devices keep the same ids after an account was deleted with "keep", and both can join a new one. */
    @Test
    fun everything_the_account_deleted_and_this_device_still_has_is_revived() {
        val theirs = account(graded.map { tombstone(it.key, rev = 2) })
        val run = PlanRun.of(local(graded), theirs)

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(graded.map { it.key }.toSet(), run.knownDeleted())
    }

    @Test
    fun a_tombstone_of_a_newer_schema_is_a_tombstone_too() {
        val pupil = student("p")
        val run = PlanRun.of(local(pupil), account(tombstone(pupil.key, rev = 2, schema = 2)))

        assertEquals(setOf(pupil.key), run.knownDeleted())
    }

    @Test
    fun a_revived_class_keeps_the_content_of_its_tombstone_as_base() {
        val kept = schoolClass("k", "As it was deleted")
        val run = PlanRun.of(local(schoolClass("k")), account(tombstone(kept.key, kept = kept)))

        assertEquals(SyncBase.of(kept), run.known.single().base)
    }

    @Test
    fun rule_12_other_content_under_the_same_key_is_left_to_the_engine_which_keeps_the_one_here() {
        val mine = listOf(schoolClass("k"), student("p"), member("k", "p", position = 1))
        val theirs = listOf(schoolClass("k", "Other"), student("p", "Other"), member("k", "p", position = 2))
        val run = PlanRun.of(local(mine), account(theirs))

        assertTrue(run.steps.isEmpty())
    }

    @Test
    fun only_the_newest_version_of_a_row_counts_wherever_it_stands_in_the_pages() {
        val pupil = student("p")
        val pages = listOf(
            page(listOf(alive(pupil, rev = 1))),
            page(listOf(tombstone(pupil.key, rev = 3))),
            page(listOf(alive(pupil, rev = 2))),
        )

        assertEquals(setOf(pupil.key), PlanRun.of(local(pupil), AccountContent.of(pages)).knownDeleted())
        assertEquals(setOf(pupil.key), PlanRun.of(local(pupil), AccountContent.of(pages.sortedBy { -it.rows.single().rev })).knownDeleted())
    }

    @Test
    fun a_scale_a_rubric_and_an_evaluation_are_copied_one_after_the_other_and_a_second_look_changes_nothing() {
        val mine = scale("s", g("1", 0.9), g("2", 0.0), name = "Here")
        val theirs = account(scale("s", g("1", 0.8), g("2", 0.0)), graded)
        val first = PlanRun.of(local(mine, graded), theirs)

        assertTrue(first.all<SyncItem.GradeScale>().none { it.id == "s" })
        assertTrue(first.all<SyncItem.Rubric>().none { it.rubric.id == "r" })
        val copy = first.all<SyncItem.Evaluation>().single()
        assertTrue(copy.id != "e")
        val grade = first.all<SyncItem.CriterionGrade>().single()
        val scaleId = first.all<SyncItem.GradeScale>().single().id
        assertEquals(listOf(copy.id, "1"), listOf(grade.evaluationId, first.all<SyncItem.Grade>().first { it.id == grade.levelKey }.name))
        assertEquals(scaleId, first.all<SyncItem.Rubric>().single().rubric.gradeScaleId)
        // Classes, pupils and members are on both sides alike.
        assertEquals(
            setOf(
                SyncCollectionType.Classes,
                SyncCollectionType.Students,
                SyncCollectionType.ClassMembers,
            ),
            first.knownAlive().map {
                it.collection
            }.toSet(),
        )

        val second = PlanRun.of(first.after, theirs)
        assertTrue(second.written.isEmpty() && second.removed.isEmpty())
    }

    @Test
    fun a_row_whose_key_nobody_can_read_leads_to_no_step_but_the_account_has_rows() {
        val theirs = account(broken = listOf(broken("gradeScales~!!")))

        assertTrue(theirs.hasRows && theirs.hasUnreadableRows)
        assertTrue(PlanRun.of(local(student("p")), theirs).steps.isEmpty())
        assertEquals(key(SyncCollectionType.Students, "p"), student("p").key)
    }

    @Test
    fun a_row_without_a_revision_does_not_hide_the_one_that_has_one() {
        val pupil = student("p")
        val rowKey = "students~p"
        val theirs = account(tombstone(pupil.key, rev = 2), broken = listOf(broken(rowKey)))

        assertEquals(setOf(pupil.key), PlanRun.of(local(pupil), theirs).knownDeleted())
        assertTrue(account(broken = listOf(broken(rowKey), broken(rowKey, rev = 3))).hasUnreadableRows)
    }
}
