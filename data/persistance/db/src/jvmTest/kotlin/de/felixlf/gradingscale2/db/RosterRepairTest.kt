package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.leaversRow
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The rosters after a pull that brought only one half of what belongs together. */
class RosterRepairTest {
    private val memberBen = SyncItem.ClassMember("k1", "ben", position = 2)
    private val gradedRow = SyncItem.RosterRow("e1", "ben", position = 1, leftClass = false)
    private val ungradedRow = SyncRowSamples.ungradedRosterRow

    /** In k1, whose evaluations are e2 and e1. */
    private val zoe = SyncItem.Student("zoe", "Zoe", sortKey = 40)
    private val memberZoe = SyncItem.ClassMember("k1", "zoe", position = 9)

    private fun rowOfZoe(evaluationId: String) = key(SyncCollectionType.RosterRows, evaluationId, "zoe")

    private suspend fun PullTestDevice.push() = assertEquals(PushResult.Done, world.worker().push())

    private suspend fun PullTestDevice.roster(evaluationId: String): List<String> = world.driver
        .rows("SELECT student_id, position, left_class FROM evaluation_student WHERE evaluation_id = '$evaluationId' ORDER BY position")
        .map { "${it["student_id"]} ${it["position"]}" + if (it["left_class"] == "1") " left" else "" }

    private suspend fun PullTestDevice.pending(): List<RowKey> = world.inStore { changes.pending() }

    private suspend fun PullTestDevice.assertRests() {
        val before = world.driver.dump()
        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump(), "a second run changes nothing")
    }

    /** What the server has of [key], but nothing that this app can read. */
    private fun PullTestDevice.putUnreadable(key: RowKey, rev: Long) = account.putRaw(ServerAccount.encoded(key)) {
        JsonObject(ServerAccount.envelope(rev, it) + ("c" to JsonPrimitive(key.collection.wireName)))
    }

    /** Two pupils of one sort key, and none in the order of the ids or of the class. */
    @Test
    fun new_members_are_added_at_the_end_in_the_order_of_lists() = syncedTest {
        val exam = SyncItem.Evaluation("e4", "r1", "New", "k1", sortKey = 30)
        account.batch {
            listOf("kim2" to 40L, "kim1" to 40L, "tom" to 30L).forEachIndexed { index, (id, sortKey) ->
                put(SyncItem.Student(id, "Name", sortKey), rev = 1)
                put(SyncItem.ClassMember("k1", id, position = 7 + index), rev = 1)
            }
            put(exam, rev = 1)
            put(SyncItem.RosterRow("e4", ADA, position = 3, leftClass = false), rev = 1)
        }
        assertPull()
        assertEquals(listOf("ben 1", "$ADA 4", "tom 5", "kim1 6", "kim2 7"), roster("e1"))
        assertEquals(listOf("$ADA 3", "ben 4", "tom 5", "kim1 6", "kim2 7"), roster("e4"))
        assertEquals(listOf("$ADA 0", "ben 1 left"), roster("e3"), "another class")
        val added = listOf("tom", "kim1", "kim2").flatMap { id -> listOf("e2", "e1", "e4").map { it to id } } + ("e4" to "ben")
        assertEquals(added.map { (evaluation, id) -> key(SyncCollectionType.RosterRows, evaluation, id) }.toSet(), pending().toSet())
        assertRests()

        push()
        added.forEach { (evaluation, id) ->
            assertEquals("1", "${account.row(key(SyncCollectionType.RosterRows, evaluation, id))["rev"]}")
        }
        assertRests()
    }

    @Test
    fun a_leaver_who_is_a_member_again_is_on_the_roster_again() = syncedTest {
        val member = SyncItem.ClassMember("k2", "ben", position = 1)
        val changed = changesOf {
            account.put(member, rev = 1)
            assertPull()
        }
        val expected = mapOf(
            row(member.key) to ContentHash.of(member),
            known(member.key) to alive(member, 1),
            row(leaversRow.key) to ContentHash.of(leaversRow.copy(leftClass = false)),
            entry(leaversRow.key) to PENDING,
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        assertRests()
    }

    /** The other device did not know the grade or the evaluation, so it sent only the membership. */
    @Test
    fun a_pupil_who_is_no_member_any_more_stays_with_grades_and_goes_without() = syncedTest {
        val changed = changesOf {
            account.delete(memberBen.key, rev = 4)
            assertPull()
        }
        val expected = mapOf(
            row(memberBen.key) to GONE,
            known(memberBen.key) to dead(4),
            row(gradedRow.key) to ContentHash.of(gradedRow.copy(leftClass = true)),
            entry(gradedRow.key) to PENDING,
            row(ungradedRow.key) to GONE,
            entry(ungradedRow.key) to PENDING,
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        assertRests()

        push()
        assertTrue("deletedAt" in account.row(ungradedRow.key))
        assertEquals(alive(gradedRow.copy(leftClass = true), 4), snapshot()[known(gradedRow.key)])
        assertRests()
    }

    /** Otherwise the next grade on the open screen would find no row. */
    @Test
    fun a_leaver_whose_last_grade_was_cleared_stays() = syncedTest {
        account.delete(memberBen.key, rev = 4)
        assertPull()
        delete(key(SyncCollectionType.CriterionGrades, "e1", "ben", "c1a"))
        push()
        assertRests()
        assertEquals(listOf("ben 1 left", "$ADA 4"), roster("e1"))
    }

    /** The server has a version of a part that only this device cannot read, so what is missing here proves nothing. */
    @Test
    fun a_pupil_with_a_parked_row_is_left_alone() {
        val gradeOfBen = key(SyncCollectionType.CriterionGrades, "e2", "ben", "d1")
        val onRosterOfK2 = SyncItem.RosterRow("e3", "zoe", position = 5, leftClass = false)
        // What cannot be read, the pair that it belongs to, and what is stored of that pair.
        val cases = listOf(
            Triple(key(SyncCollectionType.ClassMembers, "k2", "zoe"), onRosterOfK2.key, onRosterOfK2),
            Triple(rowOfZoe("e1"), rowOfZoe("e1"), null),
            Triple(gradeOfBen, ungradedRow.key, ungradedRow),
        )
        cases.forEach { (unreadable, untouched, stored) ->
            syncedTest {
                putUnreadable(unreadable, rev = 1)
                account.batch {
                    listOf(zoe, onRosterOfK2, memberZoe).forEach { put(it, rev = 1) }
                    delete(memberBen.key, rev = 4)
                }
                assertPull()
                assertEquals(stored?.let { ContentHash.of(it) }, snapshot()[row(untouched)], "$unreadable")
                val others = setOf(gradedRow.key, ungradedRow.key, onRosterOfK2.key, rowOfZoe("e1"), rowOfZoe("e2")) - untouched
                assertEquals(others, pending().toSet(), "$unreadable")
                assertRests()
            }
        }
    }

    /** It takes the row along as soon as SQLite lets it, and an added row would end as a change taken from the teacher. */
    @Test
    fun an_evaluation_whose_deletion_was_refused_gets_no_pupils() = syncedTest {
        account.batch {
            put(zoe, rev = 1)
            put(memberZoe, rev = 1)
            delete(SyncRowSamples.evaluation.key, rev = 4)
        }
        world.driver.failOn = "DELETE FROM evaluation "
        assertPull()
        world.driver.failOn = null
        assertTrue(parked(SyncRowSamples.evaluation.key) in snapshot())
        assertEquals(listOf(rowOfZoe("e2")), pending())

        assertTrue(pull().isRight())
        assertFalse(row(SyncRowSamples.evaluation.key) in snapshot())
        assertTrue(snapshot().values.none { it.startsWith("DISCARDED") })
    }

    /** What the server refused for good is on no other device, so they would undo the repair again and again. */
    @Test
    fun a_pupil_whose_membership_or_row_failed_is_left_alone() = syncedTest {
        edit(zoe, memberZoe, SyncItem.RosterRow("e1", "zoe", position = 5, leftClass = false))
        world.inStore { changes.settle(memberZoe.key, SyncableStatus.FAILED, "REFUSED") }
        account.delete(rowOfZoe("e1"), rev = 2)
        assertPull()
        assertEquals(listOf("ben 1", "$ADA 4"), roster("e1"))
        assertEquals(listOf("$ADA 0", "ben 1"), roster("e2"))

        world.inStore {
            changes.drop(memberZoe.key)
            changes.mark(rowOfZoe("e2"))
            changes.settle(rowOfZoe("e2"), SyncableStatus.FAILED, "REFUSED")
        }
        assertPull(isNews = false)
        assertEquals(listOf("ben 1", "$ADA 4", "zoe 5"), roster("e1"))
        assertEquals(listOf("$ADA 0", "ben 1"), roster("e2"))
    }

    /** The other devices do not know the membership yet and would delete the row once more. One the server never had can go. */
    @Test
    fun a_deleted_row_comes_back_only_after_the_membership_has_arrived() = syncedTest {
        edit(zoe, memberZoe, leaversRow.copy(position = 8), SyncItem.ClassMember("k2", "ben", position = 1))
        account.batch {
            delete(rowOfZoe("e1"), rev = 2)
            put(SyncItem.CriterionGrade("e3", "ben", "c2", "l1"), rev = 1)
        }
        assertPull()
        assertEquals(listOf("ben 1", "$ADA 4"), roster("e1"))
        assertEquals(listOf("$ADA 0", "ben 1", "zoe 2"), roster("e2"))
        assertEquals(listOf("$ADA 0", "ben 8"), roster("e3"), "the server has this row alive")
        assertRests()

        push()
        assertPull(isNews = false)
        assertEquals(listOf("ben 1", "$ADA 4", "zoe 5"), roster("e1"))
        push()
        assertEquals("3", "${account.row(rowOfZoe("e1"))["rev"]}")
        assertRests()
    }

    /** The same for a row that a pull has kept for its grades: here it is stored, and marked as left. */
    @Test
    fun a_kept_row_is_no_member_again_before_the_membership_has_arrived() = syncedTest {
        account.batch { listOf(memberBen.key, gradedRow.key).forEach { delete(it, rev = 4) } }
        assertPull()
        edit(memberBen)
        assertPull(isNews = false)
        assertEquals(listOf("ben 1 left", "$ADA 4"), roster("e1"))
        push()
        assertPull(isNews = false)
        assertEquals(listOf("ben 1", "$ADA 4"), roster("e1"))
    }

    /** One of each repair. Whatever write fails: the page is there, and the next pull ends as if nothing had failed. */
    @Test
    fun each_write_can_fail_alone() {
        suspend fun PullTestDevice.prepare() = account.batch {
            put(zoe, rev = 1)
            put(memberZoe, rev = 1)
            put(SyncItem.ClassMember("k2", "ben", position = 1), rev = 1)
            delete(memberBen.key, rev = 4)
        }
        var undisturbed = emptyMap<String, String>()
        var writes = 0
        syncedTest {
            prepare()
            world.driver.writes.clear()
            assertPull()
            writes = world.driver.writes.size
            undisturbed = snapshotWithoutPlaces()
            assertEquals(listOf("ben 1 left", "$ADA 4", "zoe 5"), roster("e1"))
            assertEquals(listOf("$ADA 0", "zoe 2"), roster("e2"))
            assertEquals(listOf("$ADA 0", "ben 1"), roster("e3"))
        }
        val incomplete = (0 until writes).count { place ->
            var isIncomplete = false
            syncedTest {
                prepare()
                world.driver.writes.clear()
                world.driver.onWrite = { index, sql -> if (index == place && !sql.startsWith("RELEASE")) error("disk full") }
                pull()
                world.driver.onWrite = { _, _ -> }
                val after = snapshotWithoutPlaces()
                assertEquals("true", after["capture"], "write $place")
                isIncomplete = after != undisturbed && after["cursor"] == undisturbed["cursor"]
                assertTrue(pull().isRight())
                assertEquals(undisturbed, snapshotWithoutPlaces(), "write $place")
            }
            isIncomplete
        }
        assertTrue(incomplete > 15, "$incomplete of $writes undid a single row")
    }

    /** Two devices can append a pupil at the same place. Then the id decides, whatever was stored first. */
    @Test
    fun members_with_the_same_place_have_one_order() = listOf(listOf("zoe", "kim"), listOf("kim", "zoe")).forEach { insertOrder ->
        syncTest {
            takeOver()
            takeOver(insertOrder.map { SyncItem.Student(it, "Name", sortKey = 20) })
            takeOver(insertOrder.map { SyncItem.ClassMember("k1", it, position = 3) } + SyncItem.ClassMember("k1", ADA, position = 9))
            val expected = listOf("ben", "kim", "zoe", ADA)
            assertEquals<List<String>?>(expected, daos.classDao.getClassById("k1").first()?.studentIds)
            assertEquals<List<String>>(expected, daos.classDao.getAllClasses().first().first { it.id == "k1" }.studentIds)
        }
    }
}
