package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedAndDeletedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PushResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A class, a rubric or a roster row that is deleted on the server and needed here stays and goes back to the server. */
class KeptParentTest {
    private val classK1 = SyncRowSamples.schoolClass
    private val classK2 = SyncRowSamples.all.first { it is SyncItem.SchoolClass && it.id == "k2" }
    private val memberOfK2 = key(SyncCollectionType.ClassMembers, "k2", ADA)
    private val rubric = SyncRowSamples.rubric
    private val examOfK2 = key(SyncCollectionType.Evaluations, "e3")

    private fun PullTestDevice.deleteOnServer(vararg keys: RowKey) = account.batch { keys.forEach { delete(it, rev = 4) } }

    private suspend fun PullTestDevice.assertNothingWaits() = assertEquals(emptyList(), world.inStore { parkedRows.all() })

    @Test
    fun a_class_with_an_evaluation_comes_back_with_its_members() = syncedTest {
        deleteOnServer(classK2.key, memberOfK2)
        val changed = changesOf { assertPull() }
        val expected = mapOf(
            known(classK2.key) to dead(4, classK2),
            known(memberOfK2) to dead(4),
            entry(classK2.key) to PENDING,
            entry(memberOfK2) to PENDING,
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        assertEquals(emptyList(), reports)
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) }, "the tombstones come again")

        assertEquals(PushResult.Done, world.worker().push())
        assertEquals(alive(classK2, 5), snapshot()[known(classK2.key)])
        assertEquals("5", "${account.row(memberOfK2)["rev"]}")
        assertFalse("deletedAt" in account.row(classK2.key))
        assertFalse(entry(classK2.key) in snapshot())
    }

    @Test
    fun an_unsent_name_of_the_class_goes_back_with_it() = listOf(PENDING, "FAILED").forEach { status ->
        syncedTest {
            val renamed = version(classK2, 1)
            edit(renamed)
            if (status != PENDING) world.inStore { changes.settle(classK2.key, SyncableStatus.FAILED, "REFUSED") }
            deleteOnServer(classK2.key)
            assertPull()
            val after = snapshot()
            assertEquals(ContentHash.of(renamed), after[row(classK2.key)])
            assertEquals(PENDING, after[entry(classK2.key)], status)
            assertEquals(dead(4, classK2), after[known(classK2.key)])
            assertNothingWaits()
        }
    }

    @Test
    fun the_evaluation_that_goes_in_the_same_page_no_longer_counts() = syncedTest {
        deleteOnServer(classK2.key, memberOfK2, examOfK2)
        val changed = changesOf { assertPull() }
        listOf(classK2.key, memberOfK2, examOfK2).forEach {
            assertEquals(GONE, changed[row(it)], "$it")
            assertFalse(entry(it) in changed, "$it")
        }
        assertNothingWaits()
    }

    /** The evaluation has no tombstone: nobody knew of it, so it keeps both parents. */
    @Test
    fun an_evaluation_keeps_its_class_and_its_rubric() = syncedTest {
        val deleted = listOf(classK2.key, memberOfK2, rubric.key)
        deleteOnServer(*deleted.toTypedArray())
        assertPull()
        (deleted + examOfK2).forEach { assertTrue(row(it) in snapshot(), "$it") }
        deleted.forEach { assertEquals(PENDING, snapshot()[entry(it)], "$it") }
        assertFalse(entry(examOfK2) in snapshot())
        assertNothingWaits()
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) }, "the tombstones come again")

        assertEquals(PushResult.Done, world.worker().push())
        deleted.forEach {
            assertEquals("5", "${account.row(it)["rev"]}", "$it")
            assertFalse("deletedAt" in account.row(it), "$it")
        }
        assertEquals(alive(rubric, 5), snapshot()[known(rubric.key)])
    }

    @Test
    fun class_and_rubric_go_with_their_last_evaluation() = syncedTest {
        val deleted = listOf(classK2.key, memberOfK2, rubric.key, examOfK2, SyncRowSamples.evaluation.key)
        deleteOnServer(*deleted.toTypedArray())
        assertPull()
        deleted.forEach { assertFalse(row(it) in snapshot(), "$it") }
        assertNothingWaits()
        assertEquals(emptyList(), reports)
    }

    /**
     * The grades of its evaluations are here, so a damaged rubric is not let go. The tombstone repairs it, else what was synced
     * last does. Without both it waits, and a later tombstone can still do it.
     */
    @Test
    fun a_damaged_rubric_in_use_is_repaired_and_sent() = listOf(true, false).forEach { hasContent ->
        listOf(true, false).forEach { isEntryLeft ->
            syncedTest {
                val last = if (hasContent) version(rubric, 1) else rubric
                world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r1'")
                if (!isEntryLeft) world.inStore { changes.drop(rubric.key) }
                account.delete(rubric.key, rev = 4, kept = last.takeIf { hasContent })
                assertPull()
                val after = snapshot()
                assertEquals(ContentHash.of(last), after[row(rubric.key)])
                assertEquals(PENDING, after[entry(rubric.key)])
                assertEquals(dead(4, last), after[known(rubric.key)])
                assertEquals(ContentHash.of(SyncRowSamples.criterionGrade), after[row(SyncRowSamples.criterionGrade.key)])
                assertNothingWaits()
            }
        }
    }

    /** A tombstone is another version of the server, which stands against an old change (#117), also if its content is known here. */
    @Test
    fun an_edit_of_an_old_copy_is_not_merged_into_a_rubric_that_stays() = listOf(rubric, version(rubric, 1)).forEach { last ->
        syncedTest {
            edit(version(rubric, 2))
            world.inStore { changes.setAsOldCopy() }
            account.delete(rubric.key, rev = 4, kept = last)
            assertPull()
            val after = snapshot()
            assertEquals(ContentHash.of(last), after[row(rubric.key)])
            assertEquals(PENDING, after[entry(rubric.key)])
            assertEquals(dead(4, last), after[known(rubric.key)])
            assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
            assertNothingWaits()
        }
    }

    @Test
    fun the_tombstone_of_a_damaged_rubric_in_use_waits_while_nobody_knows_the_content() = syncedTest {
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r1'")
        world.driver.sql("UPDATE sync_row SET body = '{' WHERE collection = 'rubrics' AND k1 = 'r1'")
        deleteOnServer(rubric.key)
        assertPull()
        assertEquals(waits(ParkReason.IN_USE, 4), snapshot()[parked(rubric.key)])
        assertTrue(row(SyncRowSamples.criterionGrade.key) in snapshot())
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })

        account.delete(rubric.key, rev = 5, kept = rubric)
        assertPull()
        assertEquals(ContentHash.of(rubric), snapshot()[row(rubric.key)])
        assertNothingWaits()
    }

    /** An evaluation keeps its class, but it does not keep itself. */
    @Test
    fun one_of_two_evaluations_goes_and_the_class_stays() = syncedTest {
        deleteOnServer(classK1.key, SyncRowSamples.evaluation.key)
        assertPull()
        val after = snapshot()
        assertFalse(row(SyncRowSamples.evaluation.key) in after)
        assertTrue(row(classK1.key) in after)
        assertEquals(dead(4, classK1), after[known(classK1.key)])
        assertEquals(PENDING, after[entry(classK1.key)])
    }

    @Test
    fun a_member_of_a_class_that_is_not_deleted_goes() = syncedTest {
        deleteOnServer(classK1.key, memberOfK2)
        assertPull()
        assertFalse(row(memberOfK2) in snapshot())
        assertFalse(entry(memberOfK2) in snapshot())
    }

    /** Kept and marked first, the membership would end as a change that was taken from the teacher. */
    @Test
    fun a_member_who_is_deleted_too_does_not_stay_with_the_class() = syncedTest {
        val memberBen = key(SyncCollectionType.ClassMembers, "k1", "ben")
        val memberAda = SyncRowSamples.member.key
        deleteOnServer(classK1.key, memberAda, memberBen, key(SyncCollectionType.Students, ADA))
        assertPull()
        val after = snapshot()
        assertFalse(row(memberAda) in after)
        assertFalse(entry(memberAda) in after)
        assertTrue(row(memberBen) in after)
        assertEquals(PENDING, after[entry(memberBen)])
        assertEquals(PENDING, after[entry(classK1.key)])
        assertTrue(after.values.none { it.startsWith("DISCARDED") })
        assertEquals(listOf("back classes~k1 (9b, Talk), deleted here: false"), notices(), "nothing about the members")
    }

    /** The server refuses a row with a lower `s`, so nothing is sent before this app is updated. */
    @Test
    fun a_class_deleted_by_a_newer_app_stays_and_is_held() = syncedTest {
        account.delete(classK2.key, rev = 4, schema = 2)
        assertPull()
        val after = snapshot()
        assertTrue(row(classK2.key) in after)
        assertEquals(waits(ParkReason.NEWER_SCHEMA, 4), after[parked(classK2.key)])
        assertEquals(PENDING, after[entry(classK2.key)])
        assertEquals(PushResult.Done, world.worker().push())
        assertEquals(after, snapshot(), "nothing was sent")
        assertEquals("4", "${account.row(classK2.key)["rev"]}")
    }

    /** Another device that has the evaluation was faster. */
    @Test
    fun a_class_that_another_device_brought_back_is_not_sent_again() = syncedTest {
        deleteOnServer(classK2.key, memberOfK2)
        assertPull()
        account.batch { SyncRowSamples.all.filter { it.key == classK2.key || it.key == memberOfK2 }.forEach { put(it, rev = 5) } }
        assertPull()
        val after = snapshot()
        assertEquals(alive(classK2, 5), after[known(classK2.key)])
        listOf(classK2.key, memberOfK2).forEach { assertFalse(entry(it) in after, "$it") }
        assertNothingWaits()
    }

    // Roster rows. Taking a pupil out of a class never deletes grades, and the other device did not know of any.

    private val rosterRow = SyncRowSamples.rosterRow

    @Test
    fun a_roster_row_with_grades_stays_and_is_marked_as_left() = listOf(false, true).forEach { isGradeUnsent ->
        syncedTest {
            if (isGradeUnsent) edit(version(SyncRowSamples.criterionGrade, 1))
            deleteOnServer(SyncRowSamples.leaversRow.key, rosterRow.key, SyncRowSamples.member.key)
            val changed = changesOf { assertPull() }
            val hasLeft = rosterRow.copy(leftClass = true)
            val inOtherExam = SyncItem.RosterRow("e2", ADA, position = 0, leftClass = true)
            val expected = mapOf(
                row(SyncRowSamples.leaversRow.key) to GONE,
                known(SyncRowSamples.leaversRow.key) to dead(4),
                row(SyncRowSamples.member.key) to GONE,
                known(SyncRowSamples.member.key) to dead(4),
                row(rosterRow.key) to ContentHash.of(hasLeft),
                known(rosterRow.key) to dead(4),
                entry(rosterRow.key) to PENDING,
                row(inOtherExam.key) to ContentHash.of(inOtherExam),
                entry(inOtherExam.key) to PENDING,
                "cursor" to "${account.now}",
            )
            assertEquals(expected, changed)
            assertEquals(emptyList(), notices(), "a roster row is nothing the teacher made")
            assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })

            assertEquals(PushResult.Done, world.worker().push())
            assertEquals(alive(hasLeft, 5), snapshot()[known(rosterRow.key)])
        }
    }

    @Test
    fun a_roster_row_whose_grades_are_deleted_too_goes() = syncedTest {
        val grades = listOf(SyncRowSamples.criterionGrade.key, key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"))
        deleteOnServer(rosterRow.key, SyncRowSamples.member.key, *grades.toTypedArray())
        assertPull()
        assertFalse(row(rosterRow.key) in snapshot())
        assertFalse(entry(rosterRow.key) in snapshot())
    }

    /** A grade of a deleted pupil or evaluation is dropped with a notice; the roster row must not hold it. */
    @Test
    fun a_roster_row_with_grades_goes_with_its_pupil_or_evaluation() =
        listOf(SyncRowSamples.student.key, SyncRowSamples.evaluation.key).forEach { parent ->
            syncedTest {
                val grade = version(SyncRowSamples.criterionGrade, 1)
                edit(grade)
                deleteOnServer(parent, rosterRow.key)
                assertPull()
                val after = snapshot()
                listOf(parent, rosterRow.key, grade.key).forEach { assertFalse(row(it) in after, "$it") }
                assertEquals(discardedAndDeletedBy(parent), after[entry(grade.key)])
                assertEquals(1, after.values.count { it.startsWith("DISCARDED") })
            }
        }

    /** [ServerOrphansTest]: that is how they are found. */
    @Test
    fun rows_that_went_with_their_parent_stay_known_as_the_server_has_them() = syncedTest {
        val clean = key(SyncCollectionType.RosterRows, "e1", ADA)
        val unsent = SyncRowSamples.criterionGrade
        val inSamePage = SyncItem.CriterionGrade("e1", "ben", "c1a", "l1")
        edit(version(unsent, 1))
        account.batch {
            delete(SyncRowSamples.evaluation.key, rev = 4)
            put(inSamePage, rev = 4)
        }
        assertPull()
        val after = snapshot()
        listOf(clean, unsent.key, inSamePage.key).forEach { assertFalse(row(it) in after, "$it") }
        assertEquals(alive(SyncRowSamples.rosterRow, 3), after[known(clean)])
        assertEquals(alive(unsent, 3), after[known(unsent.key)])
        assertEquals(alive(inSamePage, 4), after[known(inSamePage.key)])
        assertEquals(discardedAndDeletedBy(SyncRowSamples.evaluation.key), after[entry(unsent.key)])
    }

    /** The evaluation moved off the rubric that is deleted in the same page. */
    @Test
    fun upserts_go_before_tombstones() = syncedTest {
        val moved = SyncItem.Evaluation("e3", "r2", "Term 2", "k2", sortKey = 13)
        account.batch {
            delete(rubric.key, rev = 4)
            delete(SyncRowSamples.evaluation.key, rev = 4)
            put(moved, rev = 4)
        }
        assertPull()
        assertFalse(row(rubric.key) in snapshot())
        assertTrue(row(moved.key) in snapshot())
    }

    /** Both are read by the push: a held row is not sent, and neither are the children of a held tombstone. */
    @Test
    fun held_rows_and_tombstones_are_told_apart() = syncedTest {
        account.batch {
            delete(classK2.key, rev = 4, schema = 2)
            delete(key(SyncCollectionType.Grades, "g0a"), rev = 4)
            put(SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1), rev = 1)
        }
        world.driver.failOn = "DELETE FROM grade "
        assertPull()
        assertEquals(setOf("classes~k2", "grades~g0a", "grades~g7a"), world.inStore { parkedRows.heldKeys() })
        assertEquals(setOf("classes~k2", "grades~g0a"), world.inStore { parkedRows.heldTombstoneKeys() })
        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(key(SyncCollectionType.Grades, "g0a"))])
    }
}
