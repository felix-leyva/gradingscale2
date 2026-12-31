package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Another device deleted what this one has changed: the teacher reads about the thing that was deleted, once, with all that went. */
class DeletedNoticeTest {
    private val ada = SyncRowSamples.student
    private val exam = SyncRowSamples.evaluation
    private val essay = SyncRowSamples.rubric
    private val facts = SyncRowSamples.criterionGrade
    private val adaKey = ServerAccount.encoded(ada.key)

    /** Two that the server has, in two evaluations, and a new one. */
    private val gradesOfAda = listOf(
        version(facts, 1),
        SyncItem.CriterionGrade("e2", ADA, "d1", "g1b"),
        SyncItem.CriterionGrade("e1", ADA, "c1b", "l1"),
    )
    private val gradeOfBen = SyncItem.CriterionGrade("e1", "ben", "c2", "l1")

    private suspend fun PullTestDevice.deleteElsewhere(vararg keys: RowKey, by: String = "laptop") {
        account.batch { keys.forEach { delete(it, rev = 4, by = by) } }
        assertPull()
    }

    @Test
    fun a_pupil_with_unsent_grades_is_one_notice() = syncedTest {
        edit(gradeOfBen, *gradesOfAda.toTypedArray())
        // The other device deleted the grades it knew by themselves, with the roster rows.
        val below = gradesOfAda.take(2).map { it.key } + SyncRowSamples.rosterRow.key
        deleteElsewhere(ada.key, *below.toTypedArray())
        assertEquals(listOf("deleted $adaKey (Ada, null): 3 grades, 0 other"), notices())
        gradesOfAda.forEach { assertTrue(snapshot().getValue(entry(it.key)).startsWith(discardedBy(ada.key)), "${it.key}") }
    }

    @Test
    fun the_name_that_was_given_here_is_the_one_shown() = syncedTest {
        edit(ada.copy(name = "Ada L."), gradesOfAda.first())
        deleteElsewhere(facts.key, ada.key)
        assertEquals(listOf("deleted $adaKey (Ada L., null): 1 grades, 1 other"), notices())
    }

    /** Evaluation e1 or e3 still uses it. */
    private fun essayIsBackFor(evaluationName: String) = "back rubrics~r1 (Essay, $evaluationName), deleted: ELSEWHERE"

    @Test
    fun the_highest_deleted_thing_explains_the_loss() {
        val changes = arrayOf(gradeOfBen, *gradesOfAda.toTypedArray(), version(exam, 1))
        syncedTest {
            edit(*changes)
            deleteElsewhere(exam.key, ada.key, facts.key)
            val expected = setOf(
                "deleted evaluations~e1 (Version 1, null): 3 grades, 1 other",
                "deleted $adaKey (Ada, null): 1 grades, 0 other",
            )
            assertEquals(expected, notices().toSet())
        }
        syncedTest {
            edit(*changes)
            deleteElsewhere(essay.key, exam.key, facts.key)
            assertEquals(listOf(essayIsBackFor("Term 2"), "deleted evaluations~e1 (Version 1, null): 3 grades, 1 other"), notices())
        }
    }

    /** Evaluation e3 keeps the rubric, whose tombstone comes from a device that knew none of its evaluations. */
    @Test
    fun a_rubric_that_stays_explains_no_loss() {
        syncedTest {
            edit(gradeOfBen)
            deleteElsewhere(essay.key, exam.key)
            assertTrue(row(essay.key) in snapshot())
            assertEquals(listOf(essayIsBackFor("Term 2"), "deleted evaluations~e1 (Exam, null): 1 grades, 0 other"), notices())
        }
        syncedTest {
            edit(gradesOfAda.first())
            deleteElsewhere(essay.key, ada.key)
            assertTrue(row(essay.key) in snapshot())
            assertEquals(setOf(essayIsBackFor("Exam"), "deleted $adaKey (Ada, null): 1 grades, 0 other"), notices().toSet())
        }
        syncedTest {
            edit(gradeOfBen)
            deleteElsewhere(essay.key, gradeOfBen.key)
            assertTrue(row(essay.key) in snapshot())
            val lost = "deleted ${ServerAccount.encoded(gradeOfBen.key)} (Ben, Exam): 1 grades, 0 other"
            assertEquals(setOf(essayIsBackFor("Exam"), lost), notices().toSet())
        }
    }

    @Test
    fun one_deleted_grade_names_the_pupil_and_the_evaluation() = syncedTest {
        edit(gradeOfBen, gradesOfAda.first())
        deleteElsewhere(facts.key)
        assertEquals(listOf("deleted ${ServerAccount.encoded(facts.key)} (Ada, Exam): 1 grades, 0 other"), notices())
    }

    @Test
    fun levels_go_with_their_scale_or_are_named_after_it() {
        val levels = SyncRowSamples.all.filterIsInstance<SyncItem.Grade>().filter { it.scaleId == "g1" }
        syncedTest {
            levels.forEach { edit(version(it, 1)) }
            deleteElsewhere(SyncRowSamples.scale.key, levels.first().key)
            // And the rubrics on the scale are told that it is gone (#321)
            val rubrics = listOf("scale gone rubrics~r2 (Talk), locked: true", "scale gone rubrics~r1 (Essay), locked: false")
            assertEquals(rubrics + "deleted gradeScales~g1 (Scale, null): 0 grades, 2 other", notices())
        }
        syncedTest {
            edit(version(levels.first(), 1))
            deleteElsewhere(levels.first().key)
            val deleted = "deleted ${ServerAccount.encoded(levels.first().key)} (Scale, null): 0 grades, 1 other"
            // Ada's grade in Talk was on the deleted level
            assertEquals(listOf("levels rubrics~r2 (Talk): 1", deleted), notices())
        }
    }

    @Test
    fun a_damaged_rubric_has_no_name() = syncedTest {
        deleteElsewhere(exam.key, SyncRowSamples.all.first { it is SyncItem.Evaluation && it.id == "e3" }.key)
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r1'")
        deleteElsewhere(essay.key)
        assertEquals(listOf("deleted rubrics~r1 (null, null): 0 grades, 1 other"), notices())
    }

    /** The app writes them with every change of a class. */
    @Test
    fun unsent_roster_rows_alone_end_without_a_word() = syncedTest {
        edit(version(SyncRowSamples.rosterRow, 1))
        deleteElsewhere(exam.key)
        assertFalse(row(exam.key) in snapshot())
        assertTrue(snapshot().values.none { it.startsWith("DISCARDED") })
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun what_was_not_changed_here_goes_without_a_word() = syncedTest {
        edit(gradeOfBen)
        mark(ada.key)
        deleteElsewhere(ada.key)
        assertFalse(row(ada.key) in snapshot())
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun the_device_is_the_one_that_deleted_the_thing() = syncedTest {
        edit(*gradesOfAda.toTypedArray())
        account.delete(facts.key, rev = 4, by = "laptop")
        deleteElsewhere(ada.key, by = "tablet")
        assertEquals(1, notices().size)
        assertEquals(listOf("tablet"), storedNotices().map { it.substringAfter(" ") })
    }

    @Test
    fun the_tombstones_can_be_on_different_pages() = listOf(true, false).forEach { isPupilFirst ->
        syncedTest {
            edit(*gradesOfAda.toTypedArray())
            leaveOverlap()
            val keys = listOf(ada.key, facts.key)
            account.delete(if (isPupilFirst) keys.first() else keys.last(), rev = 4)
            account.put(SyncItem.Student("x0", "Filler", sortKey = 30), rev = 1)
            account.delete(if (isPupilFirst) keys.last() else keys.first(), rev = 4)
            pullInPages()
            assertEquals(listOf("deleted $adaKey (Ada, null): 3 grades, 0 other"), notices())
        }
    }

    @Test
    fun a_deletion_that_is_refused_tells_nothing_until_it_is_done() = syncedTest {
        edit(*gradesOfAda.toTypedArray())
        world.driver.failOn = "DELETE FROM student"
        deleteElsewhere(ada.key)
        assertTrue(row(ada.key) in snapshot())
        assertEquals(emptyList(), storedNotices())

        world.driver.failOn = null
        assertPull()
        assertEquals(listOf("deleted $adaKey (Ada, null): 3 grades, 0 other"), notices())
    }

    /** Nor does it write anything: a new entry would wake the worker after every pull. */
    @Test
    fun the_same_pull_twice_counts_once() = syncedTest {
        edit(*gradesOfAda.toTypedArray())
        deleteElsewhere(ada.key, facts.key)
        val notices = notices()
        val before = world.driver.dump()
        val lastIds = world.driver.rows("SELECT * FROM sqlite_sequence")
        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump())
        assertEquals(lastIds, world.driver.rows("SELECT * FROM sqlite_sequence"))
        assertEquals(notices, notices())
    }

    /** Known limit: in the first pull nothing but the grade was deleted, and its notice stays as it was. */
    @Test
    fun a_parent_that_is_deleted_by_a_later_pull_explains_only_what_is_left() = syncedTest {
        edit(*gradesOfAda.toTypedArray())
        deleteElsewhere(facts.key)
        deleteElsewhere(ada.key)
        val ofGrade = "deleted ${ServerAccount.encoded(facts.key)} (Ada, Exam): 1 grades, 0 other"
        assertEquals(listOf("deleted $adaKey (Ada, null): 2 grades, 0 other", ofGrade), notices())
    }

    @Test
    fun ok_ends_the_notice_with_its_entries() = syncedTest {
        edit(*gradesOfAda.toTypedArray())
        deleteElsewhere(ada.key, facts.key)
        val id = storedNotices().single().substringBefore(" ").toLong()
        assertTrue(world.notices.markSeen(setOf(id)).isSome())
        assertEquals(emptyList(), notices())
        assertTrue(snapshot().values.none { it.startsWith("DISCARDED") })
    }
}
