package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.SET_ASIDE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.setAside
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
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What becomes of a server row whose place is still missing after a complete pull. */
class WaitingRowsTest {
    private val club = SyncItem.SchoolClass("k0", "Club", archived = false, sortKey = 1)
    private val memberOfClub = key(SyncCollectionType.ClassMembers, "k0", "ben")
    private val essay = SyncRowSamples.rubric

    /** Below the class k0, which has no evaluation at first. */
    private val exam = SyncItem.Evaluation("e9", "r1", "New", "k0", sortKey = 30)
    private val rosterRow = SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false)
    private val grade = SyncItem.CriterionGrade("e9", "ben", "c2", "l1")

    private suspend fun PullTestDevice.push() = assertEquals(PushResult.Done, world.worker().push())

    private suspend fun PullTestDevice.assertStored(vararg items: SyncItem) {
        val rows = snapshot()
        items.forEach { assertEquals(ContentHash.of(it), rows[row(it.key)], "${it.key}") }
    }

    private suspend fun PullTestDevice.assertRests() {
        val before = world.driver.dump()
        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump())
    }

    private suspend fun PullTestDevice.assertWaits(item: SyncItem, rev: Long = 1) {
        assertEquals(waits(ParkReason.MISSING_PARENT, rev), snapshot()[parked(item.key)], "${item.key}")
        assertFalse(entry(item.key) in snapshot())
        assertRests()
    }

    /** The teacher deleted it here, and the server knows. */
    private suspend fun PullTestDevice.deleteAndPush(vararg keys: RowKey) {
        delete(*keys)
        push()
        leaveOverlap()
    }

    // A dead parent

    @Test
    fun a_chain_below_a_deleted_rubric_is_deleted_in_one_pull() = syncedTest {
        deleteAndPush(essay.key)
        val other = SyncItem.Evaluation("e8", "r2", "Fine", "k0", sortKey = 29)
        val otherRow = rosterRow.copy(evaluationId = other.id)
        val chain = listOf(exam, rosterRow, grade)
        val changed = changesOf {
            account.batch { (listOf(other, otherRow) + chain).forEach { put(it, rev = 1) } }
            assertPull()
        }
        val deletions = chain.flatMap { listOf(entry(it.key) to PENDING, known(it.key) to "1 alive null null") }
        val arrived = listOf(other, otherRow).flatMap { listOf(row(it.key) to ContentHash.of(it), known(it.key) to alive(it, 1)) }
        assertEquals((arrived + deletions).toMap(), changed)
        assertRests()

        push()
        chain.forEach { assertTrue("deletedAt" in account.row(it.key), "${it.key}") }
        assertRests()
    }

    /** The server refuses a tombstone with a lower `s`, and with it the whole batch. */
    @Test
    fun a_child_that_a_newer_app_wrote_waits() = syncedTest {
        deleteAndPush(essay.key)
        account.put(exam, rev = 1, schema = 2)
        assertPull()
        assertWaits(exam)
    }

    @Test
    fun a_child_of_a_parent_that_is_deleted_here_and_not_yet_there_waits_for_the_push() = syncedTest {
        delete(essay.key)
        account.put(exam, rev = 1)
        assertPull()
        assertWaits(exam)

        push()
        assertPull(isNews = false)
        assertEquals(PENDING, snapshot()[entry(exam.key)])
        assertFalse(parked(exam.key) in snapshot())
    }

    /** Restored and not sent again yet: the server has the parent as deleted, but this device is about to bring it back. */
    @Test
    fun a_child_of_a_parent_that_was_restored_here_is_taken_over() = syncedTest {
        deleteAndPush(essay.key)
        edit(essay)
        account.put(exam, rev = 1)
        assertPull()
        assertStored(exam)
    }

    @Test
    fun a_child_of_a_dead_parent_with_a_newer_version_that_nobody_can_read_waits() = syncedTest {
        deleteAndPush(essay.key)
        account.batch {
            putRaw(ServerAccount.encoded(essay.key)) { JsonObject(ServerAccount.envelope(rev = 5, time = it)) }
            put(exam, rev = 1)
        }
        assertPull()
        assertEquals(waits(ParkReason.UNDECODABLE, 5), snapshot()[parked(essay.key)])
        assertWaits(exam)

        account.put(essay, rev = 6)
        assertPull()
        assertStored(essay, exam)
    }

    /** The parked tombstone of a newer app was applied. It says no more than `sync_row`. */
    @Test
    fun a_child_of_a_parent_that_a_newer_app_deleted_is_deleted() = syncedTest {
        account.delete(essay.key, rev = 4, schema = 2)
        assertPull()
        assertEquals(waits(ParkReason.NEWER_SCHEMA, 4), snapshot()[parked(essay.key)])
        account.put(exam, rev = 1)
        assertPull()
        assertEquals(PENDING, snapshot()[entry(exam.key)])
    }

    /** Else the entry would send the content that is stored here, over the newer one. */
    @Test
    fun a_row_that_is_stored_in_another_version_is_never_deleted() = syncedTest {
        val moved = SyncItem.Grade("g1a", "1+", 0.8, scaleId = "g0", sortKey = 8)
        deleteAndPush(key(SyncCollectionType.GradeScales, "g0"))
        account.put(moved, rev = 4)
        assertPull()
        assertStored(SyncRowSamples.grade)
        assertWaits(moved, rev = 4)
    }

    // The class of an evaluation

    /** [isSent]: the server has the class as deleted. The other device added a pupil, who is no child of a deleted class now. */
    @Test
    fun a_class_deleted_here_comes_back_with_its_members_for_a_new_evaluation() = listOf(true, false).forEach { isSent ->
        syncedTest {
            if (isSent) deleteAndPush(club.key) else delete(club.key)
            val added = SyncItem.ClassMember("k0", ADA, position = 7)
            val adasRow = SyncItem.RosterRow("e9", ADA, position = 1, leftClass = false)
            account.batch { listOf(added, exam, rosterRow, adasRow, grade).forEach { put(it, rev = 1) } }
            assertPull()
            assertStored(club, added, exam, rosterRow, adasRow, grade)
            val after = snapshot()
            assertTrue(row(memberOfClub) in after)
            assertEquals(alive(added, 1), after[known(added.key)])
            assertFalse(entry(added.key) in after)
            assertEquals(emptyList(), world.inStore { parkedRows.all() })
            assertEquals(listOf("back classes~k0 (Club, New), deleted here: true"), notices())
            assertEquals(listOf("1 laptop"), storedNotices())
            assertRests()

            push()
            listOf(club.key, memberOfClub).forEach { assertFalse("deletedAt" in account.row(it), "$it") }
            assertEquals(if (isSent) "5" else "3", "${account.row(club.key)["rev"]}", "it was never deleted there")
            assertRests()
        }
    }

    @Test
    fun two_evaluations_bring_the_same_class_back_with_the_members_of_both() = syncedTest {
        deleteAndPush(club.key)
        val second = exam.copy(id = "e8", name = "Earlier", sortKey = 29)
        val hasLeft = SyncItem.RosterRow("e8", ADA, position = 1, leftClass = true)
        val zoe = SyncItem.Student("zoe", "Zoe", sortKey = 50)
        account.batch {
            listOf(
                zoe,
                exam,
                rosterRow,
                second,
                hasLeft,
                rosterRow.copy(evaluationId = "e8", studentId = "zoe"),
            ).forEach { put(it, rev = 1) }
        }
        assertPull()
        val members = world.driver.rows("SELECT student_id FROM class_student WHERE class_id = 'k0' ORDER BY position")
        assertEquals(listOf<String?>("ben", "zoe"), members.map { it["student_id"] }, "not Ada, who left")
        assertEquals(1, world.driver.rows("SELECT * FROM syncable WHERE collection = 'classes'").size)
        assertEquals(listOf("back classes~k0 (Club, Earlier), deleted here: true"), notices(), "the first one of the list")
    }

    /** Nobody can write the class again, but the grades below the evaluation must not be deleted for that. */
    @Test
    fun without_the_content_of_the_class_its_evaluation_waits() = syncedTest {
        deleteAndPush(club.key)
        world.driver.sql("UPDATE sync_row SET body = '{' WHERE collection = 'classes' AND k1 = 'k0'")
        account.batch { listOf(exam, rosterRow, grade).forEach { put(it, rev = 1) } }
        assertPull()
        listOf(exam, rosterRow, grade).forEach { assertWaits(it) }
    }

    @Test
    fun an_evaluation_whose_rubric_is_dead_too_brings_no_class_back() = syncedTest {
        deleteAndPush(club.key, essay.key)
        account.put(exam, rev = 1)
        assertPull()
        assertFalse(row(club.key) in snapshot())
        assertEquals(PENDING, snapshot()[entry(exam.key)])
    }

    // Grades

    private val stray = SyncItem.CriterionGrade("e1", "ben", "c9", "l1", exactPercent = 0.7)

    @Test
    fun a_grade_whose_criterion_nobody_has_is_set_aside_and_deleted() = syncedTest {
        val changed = changesOf {
            account.put(stray, rev = 2)
            assertPull()
        }
        val expected = mapOf(
            setAside(stray.key) to SET_ASIDE,
            entry(stray.key) to PENDING,
            known(stray.key) to "2 alive null null",
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        val listed = world.inStore { setAsideGrades.all() }.single()
        assertEquals(listOf(stray, "Essay", null, "Good"), listOf(listed.grade, listed.rubricName, listed.criterionName, listed.levelName))
        assertEquals(listOf("aside rubrics~r1: [0.7]"), notices())
        assertEquals(listOf("1 laptop"), storedNotices())
        assertRests()
    }

    /** The criterion can be in what the other device sent before; only a rubric that both agree on tells. */
    @Test
    fun a_grade_waits_while_its_rubric_is_not_settled() {
        val unsettled = mapOf<String, suspend PullTestDevice.() -> Unit>(
            "pending" to { edit(version(essay, 1)) },
            "failed" to {
                edit(version(essay, 1))
                world.inStore { changes.settle(essay.key, SyncableStatus.FAILED, "REFUSED") }
            },
            "parked" to {
                account.putRaw(ServerAccount.encoded(essay.key)) { JsonObject(ServerAccount.envelope(rev = 5, time = it)) }
                assertPull()
            },
            "damaged" to {
                world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r1'")
                world.inStore { changes.drop(essay.key) }
            },
        )
        unsettled.forEach { (name, makeUnsettled) ->
            syncedTest {
                makeUnsettled()
                account.put(stray, rev = 1)
                assertPull()
                assertEquals(waits(ParkReason.MISSING_PARENT, 1), snapshot()[parked(stray.key)], name)
                assertWaits(stray)
                assertEquals(emptyList(), world.inStore { setAsideGrades.all() }, name)
            }
        }
    }

    @Test
    fun after_the_rubric_has_arrived_the_grade_is_decided() = syncedTest {
        edit(version(essay, 1))
        account.put(stray, rev = 1)
        assertPull()
        push()
        assertPull(isNews = false)
        assertTrue(setAside(stray.key) in snapshot())
        assertEquals(PENDING, snapshot()[entry(stray.key)])
    }

    @Test
    fun a_grade_of_an_earlier_pull_in_the_list_is_replaced() = syncedTest {
        listOf(0.3, 0.6).forEachIndexed { index, percent ->
            account.put(stray.copy(exactPercent = percent), rev = 1L + 2 * index)
            assertPull()
            push()
        }
        assertEquals(listOf<Double?>(0.6), world.inStore { setAsideGrades.all() }.map { it.percent })
        assertEquals(listOf("2 laptop"), storedNotices(), "a new grade makes it a new notice")
    }

    /** Taken out of the class here, where the roster row had no grade; graded meanwhile on another device. */
    @Test
    fun a_grade_brings_the_roster_row_back() = listOf(false, true).forEach { isMember ->
        listOf(false, true).forEach { isSent ->
            syncedTest {
                val removed = listOf(SyncRowSamples.ungradedRosterRow.key) +
                    listOf(key(SyncCollectionType.ClassMembers, "k1", "ben")).filterNot { isMember }
                if (isSent) deleteAndPush(*removed.toTypedArray()) else delete(*removed.toTypedArray())
                val talkGrade = SyncItem.CriterionGrade("e2", "ben", "d1", "g1a")
                account.put(talkGrade, rev = 1)
                assertPull()
                assertStored(talkGrade, SyncItem.RosterRow("e2", "ben", position = 1, leftClass = !isMember))
                assertEquals(PENDING, snapshot()[entry(SyncRowSamples.ungradedRosterRow.key)])
                assertRests()

                push()
                assertFalse("deletedAt" in account.row(SyncRowSamples.ungradedRosterRow.key))
                assertRests()
            }
        }
    }

    @Test
    fun a_grade_for_a_dead_pupil_is_deleted_although_its_roster_row_could_come_back() = syncedTest {
        deleteAndPush(key(SyncCollectionType.Students, "ben"))
        val talkGrade = SyncItem.CriterionGrade("e2", "ben", "d1", "g1a")
        account.put(talkGrade, rev = 1)
        assertPull()
        assertEquals(PENDING, snapshot()[entry(talkGrade.key)])
        assertFalse(row(SyncRowSamples.ungradedRosterRow.key) in snapshot())
        assertEquals(emptyList(), world.inStore { setAsideGrades.all() })
    }

    // SQLite refuses

    /**
     * This device knows the evaluation as deleted, so only its living version in `sync_parked` keeps the rows below it alive.
     * The failed repair had taken that version over already.
     */
    @Test
    fun a_class_that_cannot_come_back_costs_no_living_row() = syncedTest {
        val chain = listOf(exam, rosterRow, grade)
        account.put(chain, rev = 1)
        assertPull()
        deleteAndPush(exam.key, club.key)
        chain.forEach { assertTrue("deletedAt" in account.row(it.key), "${it.key}") }
        account.put(chain, rev = 3)

        var hasFailed = false
        world.driver.onWrite = { _, sql ->
            if (!hasFailed && "INTO class_student" in sql) {
                hasFailed = true
                error("disk full")
            }
        }
        assertPull()
        world.driver.onWrite = { _, _ -> }
        assertTrue(hasFailed)
        assertEquals(emptyList(), world.inStore { changes.pending() }, "no tombstones")
        chain.forEach { assertEquals(waits(ParkReason.MISSING_PARENT, 3), snapshot()[parked(it.key)], "${it.key}") }

        assertPull(isNews = false)
        assertStored(club, exam, rosterRow, grade)
        push()
        chain.forEach { assertFalse("deletedAt" in account.row(it.key), "${it.key}") }
        assertRests()
    }

    /** One of each repair. Whatever write fails: the rest of the page is there, and the next pull ends as if nothing had failed. */
    @Test
    fun each_write_can_fail_alone() {
        suspend fun PullTestDevice.prepare() {
            deleteAndPush(club.key, SyncRowSamples.ungradedRosterRow.key, key(SyncCollectionType.GradeScales, "g0"))
            account.batch {
                put(SyncItem.Grade("g0z", "F", 0.1, scaleId = "g0", sortKey = 3), rev = 1)
                listOf(exam, rosterRow, grade, stray, SyncItem.CriterionGrade("e2", "ben", "d1", "g1a")).forEach { put(it, rev = 1) }
                delete(key(SyncCollectionType.Evaluations, "e3"), rev = 4)
            }
        }
        var undisturbed = emptyMap<String, String>()
        var writes = 0
        syncedTest {
            prepare()
            world.driver.writes.clear()
            assertPull()
            writes = world.driver.writes.size
            undisturbed = snapshot()
            assertTrue(row(club.key) in undisturbed && setAside(stray.key) in undisturbed)
        }
        var incomplete = 0
        (0 until writes).forEach { place ->
            syncedTest {
                prepare()
                world.driver.writes.clear()
                world.driver.onWrite = { index, sql -> if (index == place && !sql.startsWith("RELEASE")) error("disk full") }
                pull()
                world.driver.onWrite = { _, _ -> }
                assertEquals("true", snapshot()["capture"], "write $place")
                if (snapshot() != undisturbed && snapshot()["cursor"] == undisturbed["cursor"]) incomplete++
                assertTrue(pull().isRight())
                assertEquals(undisturbed, snapshot(), "write $place")
            }
        }
        assertTrue(incomplete > 30, "$incomplete of $writes undid a single row")
    }
}
