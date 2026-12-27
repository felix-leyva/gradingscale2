package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Members of a class that comes back: those it has, and the pupils that its evaluations name. */
class ClassReturnTest {
    private val classK2 = key(SyncCollectionType.Classes, "k2")

    private fun memberOfK2(studentId: String): RowKey = key(SyncCollectionType.ClassMembers, "k2", studentId)

    private fun onRoster(evaluationId: String, studentId: String, hasLeft: Boolean = false) =
        SyncItem.RosterRow(evaluationId, studentId, position = 5, leftClass = hasLeft)

    /**
     * e3 and e4 belong to k2, whose only member is Ada. Zoe comes first by her id among two with one sort key, Kim first of
     * all, and Tom left. The distractor Max is on the roster of another class.
     */
    private suspend fun PullTestDevice.storeRosters() = world.takeOver(
        listOf(
            SyncItem.Student("tom", "Tom", sortKey = 2),
            SyncItem.Student("max", "Max", sortKey = 3),
            SyncItem.Student("zoe2", "Zoe", sortKey = 40),
            SyncItem.Student("zoe1", "Zoe", sortKey = 40),
            SyncItem.Student("kim", "Kim", sortKey = 30),
            SyncItem.Evaluation("e4", "r2", "Second", "k2", sortKey = 40),
            onRoster("e2", "max"),
            onRoster("e3", "zoe2"),
            onRoster("e3", "tom", hasLeft = true),
            onRoster("e4", "zoe2"),
            onRoster("e4", "zoe1"),
            onRoster("e4", "kim"),
            onRoster("e4", ADA),
        ),
    )

    private suspend fun PullTestDevice.membersOfK2(): List<String> =
        world.driver.rows("SELECT student_id, position FROM class_student WHERE class_id = 'k2' ORDER BY position")
            .map { "${it["student_id"]} ${it["position"]}" }

    @Test
    fun pupils_of_its_evaluations_are_added_at_the_end_in_list_order() = syncedTest {
        storeRosters()
        account.delete(classK2, rev = 4)
        val changed = changesOf { assertPull() }
        assertEquals(listOf("$ADA 0", "kim 1", "zoe1 2", "zoe2 3"), membersOfK2())
        val added = listOf("kim", "zoe1", "zoe2").map(::memberOfK2)
        val expected = (added.flatMap { listOf(row(it), entry(it)) } + entry(classK2) + known(classK2) + "cursor").toSet()
        assertEquals(expected, changed.keys)
        added.forEach { assertEquals(PENDING, changed[entry(it)]) }

        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
    }

    /** The membership was deleted by an earlier pull: a deletion of more than 500 rows can come in two. */
    @Test
    fun a_membership_that_went_before_comes_back() = syncedTest {
        account.delete(memberOfK2(ADA), rev = 4)
        assertPull()
        assertEquals(emptyList(), membersOfK2())
        account.delete(classK2, rev = 4)
        assertPull()
        assertEquals(listOf("$ADA 0"), membersOfK2())
        assertEquals(dead(4), snapshot()[known(memberOfK2(ADA))])
        assertEquals(PENDING, snapshot()[entry(memberOfK2(ADA))])
    }

    @Test
    fun a_pupil_deleted_in_the_same_pull_is_not_added() = syncedTest {
        storeRosters()
        account.batch {
            delete(classK2, rev = 4)
            delete(key(SyncCollectionType.Students, "zoe1"), rev = 4)
        }
        assertPull()
        assertEquals(listOf("$ADA 0", "kim 1", "zoe2 2"), membersOfK2())
    }

    /** The server has a version of it that this app cannot read. */
    @Test
    fun a_membership_that_is_parked_is_not_added() = syncedTest {
        storeRosters()
        val parkedKey = memberOfK2("kim")
        account.putRaw(ServerAccount.encoded(parkedKey)) { time ->
            JsonObject(mapOf("rev" to JsonPrimitive(1), "updatedAt" to JsonPrimitive(time)))
        }
        account.delete(classK2, rev = 4)
        assertPull()
        assertEquals(waits(ParkReason.UNDECODABLE, 1), snapshot()[parked(parkedKey)])
        assertFalse(row(parkedKey) in snapshot())
        assertFalse(entry(parkedKey) in snapshot())
        assertEquals(listOf(ADA, "zoe1", "zoe2"), membersOfK2().map { it.substringBefore(" ") })
    }

    @Test
    fun a_class_that_goes_adds_nobody() = syncedTest {
        storeRosters()
        account.batch {
            delete(classK2, rev = 4)
            listOf("e3", "e4").forEach { delete(key(SyncCollectionType.Evaluations, it), rev = 4) }
        }
        assertPull()
        assertFalse(row(classK2) in snapshot())
        assertEquals(emptyList(), world.inStore { changes.pending() })
    }

    /** Whatever write fails: the page is stored without the class, and the next pull ends as if nothing had failed. */
    @Test
    fun each_write_can_fail_alone() {
        suspend fun PullTestDevice.prepare() {
            storeRosters()
            account.delete(classK2, rev = 4)
        }
        var undisturbed = emptyMap<String, String>()
        var writes = 0
        syncedTest {
            prepare()
            world.driver.writes.clear()
            assertPull()
            writes = world.driver.writes.size
            undisturbed = snapshot()
        }
        val refused = (0 until writes).count { place ->
            var isRefused = false
            syncedTest {
                prepare()
                world.driver.writes.clear()
                world.driver.onWrite = { index, sql -> if (index == place && !sql.startsWith("RELEASE")) error("disk full") }
                pull()
                world.driver.onWrite = { _, _ -> }
                val after = snapshot()
                isRefused = after[parked(classK2)] == waits(ParkReason.REFUSED, 4)
                assertEquals("true", after["capture"])
                if (isRefused) assertEquals(emptyList(), world.inStore { changes.pending() }, "undone with the class")
                assertPulled()
                assertEquals(undisturbed, snapshot(), "write $place")
            }
            isRefused
        }
        assertTrue(refused >= 9, "class, members, marks and switches: $refused of $writes")
    }

    private suspend fun PullTestDevice.assertPulled() = assertTrue(pull().isRight())
}
