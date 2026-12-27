package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PushResult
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
            SyncItem.ClassMember("k1", "max", position = 9),
            onRoster("e1", "max"),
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
        val sentAgain = listOf(entry(memberOfK2(ADA)), known(memberOfK2(ADA)))
        // They are members now, so they are on the other roster of the class too.
        val rosterRows = listOf("kim", "zoe1").map { key(SyncCollectionType.RosterRows, "e3", it) }
        val expected = (
            (added + rosterRows).flatMap {
                listOf(row(it), entry(it))
            } + sentAgain + entry(classK2) + known(classK2) + "cursor"
            ).toSet()
        assertEquals(expected, changed.keys)
        added.forEach { assertEquals(PENDING, changed[entry(it)]) }

        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
    }

    /** Of two evaluations the first of the list, which has the higher id. The device that deleted it, whoever wrote the class. */
    @Test
    fun the_teacher_is_told_which_class_came_back_and_why() = syncedTest {
        account.delete(key(SyncCollectionType.Classes, "k1"), rev = 4, by = "tablet")
        assertPull()
        assertEquals(listOf("back classes~k1 (9b, Talk), deleted here: false"), notices())
        assertEquals(listOf("1 tablet"), storedNotices())
        assertPull(isNews = false)
        assertEquals(listOf("1 tablet"), storedNotices())
    }

    /** Her roster row stayed for the grades and was marked as left, so the later return of the class does not name her any more. */
    @Test
    fun a_pupil_who_was_taken_out_in_an_earlier_pull_is_not_added_again() = listOf(false, true).forEach { isPushed ->
        syncedTest {
            storeRosters()
            val gradedRow = key(SyncCollectionType.RosterRows, "e3", ADA)
            account.batch { listOf(memberOfK2(ADA), gradedRow).forEach { delete(it, rev = 4) } }
            assertPull()
            val hasLeft = SyncItem.RosterRow("e3", ADA, position = 0, leftClass = true)
            assertEquals(ContentHash.of(hasLeft), snapshot()[row(gradedRow)])
            assertEquals(dead(4), snapshot()[known(gradedRow)])
            assertEquals(PENDING, snapshot()[entry(gradedRow)])
            if (isPushed) assertEquals(PushResult.Done, world.worker().push())

            account.delete(classK2, rev = 4)
            assertPull()
            assertTrue(row(classK2) in snapshot())
            assertFalse(ADA in membersOfK2().map { it.substringBefore(" ") })
            assertEquals(ContentHash.of(hasLeft), snapshot()[row(gradedRow)])
        }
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
        assertEquals(emptyList(), notices())
        assertFalse(row(classK2) in snapshot())
        assertFalse(world.inStore { changes.pending() }.any { it.collection == SyncCollectionType.ClassMembers })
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
            undisturbed = snapshotWithoutPlaces()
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
                if (isRefused) assertEquals(emptyList(), notices(), "so is the notice")
                assertPulled()
                assertEquals(undisturbed, snapshotWithoutPlaces(), "write $place")
            }
            isRefused
        }
        assertTrue(refused >= 9, "class, members, marks and switches: $refused of $writes")
    }

    /**
     * Ada's membership has no tombstone, because the deleting device did not know it. On others it went with the class, so it
     * is written once more, or they would stay without her.
     */
    @Test
    fun members_without_a_tombstone_are_sent_again() = syncedTest {
        account.delete(classK2, rev = 4)
        assertPull()
        assertEquals("3 alive null null", snapshot()[known(memberOfK2(ADA))])
        assertEquals(PushResult.Done, world.worker().push())
        assertEquals("4", "${account.row(memberOfK2(ADA))["rev"]}")
        assertEquals(listOf("$ADA 0"), membersOfK2())
        assertEquals("3", "${account.row(SyncRowSamples.member.key)["rev"]}", "of another class")
        assertTrue(pull().isRight())
        assertEquals(emptyList(), world.inStore { changes.pending() })
    }

    /** The server has a version of Ada's membership that this app cannot read, and must not replace. Ben's goes out again. */
    @Test
    fun a_member_with_a_parked_version_is_not_sent_again() = syncedTest {
        val adas = SyncRowSamples.member
        val bens = key(SyncCollectionType.ClassMembers, "k1", "ben")
        account.putRaw(ServerAccount.encoded(adas.key)) { JsonObject(ServerAccount.envelope(rev = 4, time = it)) }
        account.delete(SyncRowSamples.schoolClass.key, rev = 4)
        assertPull()
        val after = snapshot()
        assertEquals(waits(ParkReason.UNDECODABLE, 4), after[parked(adas.key)])
        assertEquals(alive(adas, 3), after[known(adas.key)])
        assertFalse(entry(adas.key) in after)
        assertEquals("3 alive null null", after[known(bens)])
        assertEquals(PENDING, after[entry(bens)])
    }

    /** Another device deletes the membership before this one has sent the class. Without the class there is no such decision. */
    @Test
    fun a_membership_deleted_while_the_class_is_on_its_way_back_stays() = syncedTest {
        account.delete(classK2, rev = 4)
        assertPull()
        account.delete(memberOfK2(ADA), rev = 4)
        assertPull()
        assertEquals(listOf("$ADA 0"), membersOfK2())
        assertEquals(PENDING, snapshot()[entry(memberOfK2(ADA))])

        assertEquals(PushResult.Done, world.worker().push())
        account.delete(memberOfK2(ADA), rev = 6)
        assertPull()
        assertEquals(emptyList(), membersOfK2(), "the class is back, so now it is one")
    }

    /** It was marked as a child of the deleted class. The deletion of another class's member stays. */
    @Test
    fun an_unsent_deletion_of_a_member_ends_when_its_class_comes_back() = syncedTest {
        val club = SyncItem.SchoolClass("k0", "Club", archived = false, sortKey = 1)
        val ofClub = SyncItem.ClassMember("k0", "ben", position = 0)
        account.delete(club.key, rev = 4)
        assertPull()
        assertPull(isNews = false)
        assertEquals(PENDING, snapshot()[entry(ofClub.key)])
        delete(SyncRowSamples.member.key)

        account.batch {
            put(club, rev = 5)
            put(ofClub, rev = 4)
        }
        assertPull()
        assertTrue(row(ofClub.key) in snapshot())
        assertFalse(entry(ofClub.key) in snapshot())
        assertEquals(PENDING, snapshot()[entry(SyncRowSamples.member.key)])
    }

    /** While the class is stored, a deletion is the teacher's own. */
    @Test
    fun a_pupil_taken_out_of_a_class_that_stays_does_not_come_back() = syncedTest {
        delete(SyncRowSamples.member.key)
        account.batch {
            put(SyncRowSamples.schoolClass.copy(name = "10b"), rev = 4)
            put(SyncRowSamples.member.copy(position = 9), rev = 4)
        }
        assertPull()
        assertFalse(row(SyncRowSamples.member.key) in snapshot())
        assertEquals(PENDING, snapshot()[entry(SyncRowSamples.member.key)])
    }

    private suspend fun PullTestDevice.assertPulled() = assertTrue(pull().isRight())
}
