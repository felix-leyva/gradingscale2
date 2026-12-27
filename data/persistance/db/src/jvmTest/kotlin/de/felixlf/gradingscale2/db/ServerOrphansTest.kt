package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Rows that went with a deleted parent and that the server still has. [MergeTableTest] has the children of each collection;
 * here is what must never be taken for such a row.
 */
class ServerOrphansTest {
    private val ada = SyncRowSamples.student.key
    private val exam = SyncRowSamples.evaluation.key
    private val club = key(SyncCollectionType.Classes, "k0")
    private val memberOfClub = key(SyncCollectionType.ClassMembers, "k0", "ben")
    private val gradeOfBen = SyncItem.CriterionGrade("e1", "ben", "c1a", "l2", exactPercent = 0.1)

    private suspend fun PullTestDevice.marked(): List<RowKey> = world.inStore { changes.pending() }

    private suspend fun PullTestDevice.examIsDeleted() {
        account.delete(exam, rev = 4)
        assertPull()
    }

    @Test
    fun they_are_deleted_on_the_server_once() = syncedTest {
        examIsDeleted()
        assertEquals(5, marked().size)
        val before = world.driver.dump()
        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump())

        assertEquals(PushResult.Done, world.worker().push())
        assertTrue("deletedAt" in account.row(gradeOfBen.key))
        assertEquals("4", "${account.row(gradeOfBen.key)["rev"]}")
        assertEquals(emptyMap(), snapshot().filterKeys { it.startsWith("entry") })
        assertTrue(pull().isRight())
        assertEquals(emptyList(), marked())
    }

    /** One refused for good must not be sent again after every pull. */
    @Test
    fun a_failed_deletion_is_not_marked_again() = syncedTest {
        examIsDeleted()
        world.inStore { changes.settle(gradeOfBen.key, SyncableStatus.FAILED, "REFUSED") }
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
        assertEquals("FAILED by REFUSED", snapshot()[entry(gradeOfBen.key)])
    }

    @Test
    fun a_child_whose_newer_version_is_parked_is_left_alone() = syncedTest {
        val unknownFormat = mapOf("c" to JsonPrimitive("criterionGrades"), "s" to JsonPrimitive(2))
        account.putRaw(ServerAccount.encoded(gradeOfBen.key)) { JsonObject(ServerAccount.envelope(rev = 4, time = it) + unknownFormat) }
        examIsDeleted()
        assertEquals(waits(ParkReason.UNDECODABLE, 4), snapshot()[parked(gradeOfBen.key)])
        assertFalse(gradeOfBen.key in marked())
        assertEquals(4, marked().size)
    }

    /** Whoever still needs the class brings it back with its members, and has until the next pull of this device. */
    @Test
    fun the_members_of_a_class_deleted_in_the_same_pull_go_one_pull_later() = syncedTest {
        account.batch {
            delete(club, rev = 4)
            delete(SyncRowSamples.scale.key, rev = 4)
        }
        assertPull()
        assertFalse(row(memberOfClub) in snapshot())
        assertFalse(memberOfClub in marked())
        assertTrue(SyncRowSamples.grade.key in marked(), "children of another parent do not wait")

        assertPull(isNews = false)
        assertTrue(memberOfClub in marked())
    }

    /** The device that kept the class sends its members again. A deletion from here would take one out for everyone. */
    @Test
    fun a_member_of_a_class_that_comes_back_one_pull_later_is_no_orphan() = syncedTest {
        account.delete(club, rev = 4)
        assertPull()
        assertFalse(row(memberOfClub) in snapshot())
        account.put(SyncItem.Evaluation("e9", "r1", "New", "k0", sortKey = 30), rev = 1)
        assertPull()
        assertTrue(row(club) in snapshot())
        assertFalse(memberOfClub in marked())
    }

    @Test
    fun a_member_without_a_pupil_does_not_wait_for_another_class() = syncedTest {
        account.batch {
            delete(club, rev = 4)
            delete(ada, rev = 4)
        }
        assertPull()
        assertTrue(SyncRowSamples.member.key in marked())
        assertFalse(memberOfClub in marked())
    }

    /** The parents are here, so nobody knows why the row is not. */
    @Test
    fun a_row_whose_parents_are_stored_is_no_orphan() = syncedTest {
        val rosterRow = SyncRowSamples.ungradedRosterRow.key
        val lost = listOf(memberOfClub, rosterRow, gradeOfBen.key)
        world.inStore {
            state.setCapture(false)
            lost.forEach { rowWriter.delete(it) }
            state.setCapture(true)
        }
        assertPull(isNews = false)
        assertEquals(emptyList(), marked())
    }

    /** As after "remove data from this device" that forgot the sync tables: every other device would lose everything. */
    @Test
    fun without_the_root_rows_nothing_is_deleted_on_the_server() = syncedTest {
        world.driver.sql("UPDATE sync_state SET capture = 0")
        listOf("grade_scale", "rubric", "school_class", "student").forEach { world.driver.sql("DELETE FROM $it") }
        world.driver.sql("UPDATE sync_state SET capture = 1")
        assertPull(isNews = false)
        assertEquals(emptyList(), marked())
    }

    @Test
    fun one_missing_root_row_is_enough_to_stop() =
        listOf("grade_scale" to "g0", "rubric" to "r2", "school_class" to "k0", "student" to "zoe").forEach { (table, id) ->
            syncedTest {
                val zoe = SyncItem.Student("zoe", "Zoe", sortKey = 50)
                account.put(zoe, rev = 1)
                assertPull()
                world.driver.sql("UPDATE sync_state SET capture = 0")
                world.driver.sql("DELETE FROM $table WHERE id = '$id'")
                world.driver.sql("UPDATE sync_state SET capture = 1")
                examIsDeleted()
                assertEquals(emptyList(), marked(), table)
                assertFalse(row(exam) in snapshot())
            }
        }

    /**
     * The teacher deleted it, or the server's newer version waits. Both explain why it is not here.
     * Its own children wait for that version, which may bring it back.
     */
    @Test
    fun a_root_row_with_an_entry_or_parked_stops_nothing() = syncedTest {
        delete(club)
        account.batch { listOf(ada, exam).forEach { delete(it, rev = 4) } }
        assertPull()
        assertTrue(SyncRowSamples.member.key in marked())
        val broken = JsonPrimitive(5)
        world.inStore { changes.pending().filter { it != club }.forEach { changes.drop(it) } }
        world.driver.sql("UPDATE sync_row SET deleted = 0 WHERE collection = 'students' AND k1 = '$ADA'")
        account.putRaw(ServerAccount.encoded(ada)) { JsonObject(mapOf("rev" to broken, "updatedAt" to JsonPrimitive(it))) }
        assertPull()
        assertEquals(waits(ParkReason.UNDECODABLE, 5), snapshot()[parked(ada)])
        assertTrue(gradeOfBen.key in marked())
        assertFalse(SyncRowSamples.member.key in marked())
    }

    @Test
    fun a_damaged_parent_is_stored() = syncedTest {
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG'")
        world.inStore { changes.pending().forEach { changes.drop(it) } }
        assertPull(isNews = false)
        assertEquals(emptyList(), marked())
    }

    /** What is only marked must not be sent as content. */
    @Test
    fun an_unsent_child_keeps_its_notice_beside_the_deletion() = syncedTest {
        edit(version(gradeOfBen, 1))
        examIsDeleted()
        assertEquals(PullTestDevice.discardedAndDeletedBy(exam), snapshot()[entry(gradeOfBen.key)])
        assertEquals(PushResult.Done, world.worker().push())
        assertEquals(PullTestDevice.discardedBy(exam), snapshot()[entry(gradeOfBen.key)])
        assertTrue("deletedAt" in account.row(gradeOfBen.key))
    }
}
