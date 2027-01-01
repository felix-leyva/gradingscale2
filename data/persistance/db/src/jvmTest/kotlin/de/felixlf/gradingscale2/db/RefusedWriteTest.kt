package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * SQLite refuses one write of a pull. A row whose parent is missing only for that must never be taken for an orphan: its
 * tombstone would delete it on every device.
 */
class RefusedWriteTest {
    private val club = SyncItem.SchoolClass("k0", "Club", archived = false, sortKey = 1)
    private val ben = SyncItem.ClassMember("k0", "ben", position = 0)

    /** On no roster, so nothing but her membership tells that she belongs to the class. */
    private val ada = SyncItem.ClassMember("k0", ADA, position = 7)
    private val exam = SyncItem.Evaluation("e9", "r1", "New", "k0", sortKey = 30)
    private val rosterRow = SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false)
    private val grade = SyncItem.CriterionGrade("e9", "ben", "c2", "l1")
    private val examRows = listOf(exam, rosterRow, grade)

    private val newRubric = SyncItem.Rubric(
        SyncRowSamples.rubric1.copy(id = "r9", criteria = persistentListOf(Criterion("n1", "New", 1.0)), descriptors = persistentListOf()),
        sortKey = 60,
    )

    private suspend fun PullTestDevice.push() = assertEquals(PushResult.Done, world.worker().push())

    private suspend fun PullTestDevice.markedDeletions(): List<RowKey> =
        world.inStore { changes.pending().filter { localRows.read(it) == LocalRow.Gone } }

    /** Fails the first write that [isRefused] names. True if there was one. */
    private suspend fun PullTestDevice.pullRefusing(isRefused: (index: Int, sql: String) -> Boolean): Boolean {
        var hasFailed = false
        world.driver.writes.clear()
        world.driver.onWrite = { index, sql ->
            if (!hasFailed && !sql.startsWith("RELEASE") && isRefused(index, sql)) {
                hasFailed = true
                error("disk full")
            }
        }
        pull()
        world.driver.onWrite = { _, _ -> }
        return hasFailed
    }

    /** The deletion was made here and pushed. The other device knew nothing of it when it sent the rows. */
    private suspend fun PullTestDevice.classDeletedHere() {
        delete(club.key)
        push()
        leaveOverlap()
        account.batch { (listOf(ada) + examRows).forEach { put(it, rev = 1) } }
    }

    /** A third device deleted the class one pull before, and did not know its members. */
    private suspend fun PullTestDevice.classDeletedInAnEarlierPull() {
        account.put(ada, rev = 1)
        assertPull()
        account.delete(club.key, rev = 4, kept = club)
        assertPull()
        assertEquals(emptyList(), markedDeletions())
        account.batch { examRows.forEach { put(it, rev = 1) } }
    }

    private suspend fun PullTestDevice.classDeletedInThisPull() {
        account.put(ada, rev = 1)
        assertPull()
        account.batch {
            examRows.forEach { put(it, rev = 1) }
            delete(club.key, rev = 4, kept = club)
            delete(ben.key, rev = 4)
            delete(ada.key, rev = 4)
        }
    }

    /** Another device needed the class and has sent it again. */
    private suspend fun PullTestDevice.classRestoredByAnotherDevice() {
        account.put(ada, rev = 1)
        assertPull()
        account.delete(club.key, rev = 4, kept = club)
        assertPull()
        account.batch {
            put(club, rev = 5)
            put(ben, rev = 4)
            put(ada, rev = 2)
            examRows.forEach { put(it, rev = 1) }
        }
    }

    private suspend fun PullTestDevice.withNewRubric(deleteClass: suspend PullTestDevice.() -> Unit) {
        deleteClass()
        account.batch {
            put(newRubric, rev = 1)
            put(exam.copy(rubricId = "r9"), rev = 2)
            put(grade.copy(criterionId = "n1"), rev = 1)
            delete(grade.key, rev = 2)
        }
    }

    /** The rubric went here too, and the other device has saved it again. */
    private suspend fun PullTestDevice.rubricAndClassDeletedHere() {
        delete(SyncRowSamples.rubric.key)
        classDeletedHere()
        account.put(SyncRowSamples.rubric, rev = 5)
    }

    /** The rubric that the evaluation names on the server. */
    private fun PullTestDevice.rubricRow(): JsonObject =
        account.server.read("users/${world.uid}/rows/${account.row(exam.key).getValue("p1").jsonPrimitive.content}") as JsonObject

    private val scenarios = mapOf<String, suspend PullTestDevice.() -> Unit>(
        "deleted here" to { classDeletedHere() },
        "deleted here with the rubric" to { rubricAndClassDeletedHere() },
        "deleted in an earlier pull" to { classDeletedInAnEarlierPull() },
        "deleted in this pull" to { classDeletedInThisPull() },
        "restored by another device" to { classRestoredByAnotherDevice() },
        "deleted here, new rubric" to { withNewRubric { classDeletedHere() } },
        "deleted in an earlier pull, new rubric" to { withNewRubric { classDeletedInAnEarlierPull() } },
        "deleted in this pull, new rubric" to { withNewRubric { classDeletedInThisPull() } },
        "rubric deleted here" to { rubricDeletedHere(isSent = true) },
        "rubric deleted here, not sent" to { rubricDeletedHere(isSent = false) },
        "rubric deleted in this pull" to { rubricDeletedInThisPull() },
        "evaluation gets another rubric" to { evaluationGetsAnotherRubric() },
    )

    // The class stays, and only the rubric is missing. The evaluation is the first one with it.

    private suspend fun PullTestDevice.rubricDeleted(deleteRubric: suspend PullTestDevice.() -> Unit) {
        account.put(listOf(ada, newRubric), rev = 1)
        assertPull()
        deleteRubric()
    }

    private fun ServerAccount.putExamWithNewRubric() =
        listOf(exam.copy(rubricId = "r9"), rosterRow, grade.copy(criterionId = "n1")).forEach { put(it, rev = 1) }

    private suspend fun PullTestDevice.rubricDeletedHere(isSent: Boolean) = rubricDeleted {
        delete(newRubric.key)
        if (isSent) push()
        leaveOverlap()
        account.batch { putExamWithNewRubric() }
    }

    private suspend fun PullTestDevice.rubricDeletedInThisPull() = rubricDeleted {
        account.batch {
            putExamWithNewRubric()
            delete(newRubric.key, rev = 2, kept = newRubric.copy(sortKey = 61))
        }
    }

    /** The other device deleted the old grade itself, so nothing is left to mark. */
    private suspend fun PullTestDevice.evaluationGetsAnotherRubric() {
        account.batch { (listOf(ada) + examRows).forEach { put(it, rev = 1) } }
        assertPull()
        account.batch {
            put(newRubric, rev = 1)
            put(exam.copy(rubricId = "r9"), rev = 2)
            delete(grade.key, rev = 2)
            put(grade.copy(criterionId = "n1"), rev = 1)
        }
    }

    /** Whatever write fails: nothing is marked for deletion, and the next pull ends as if nothing had failed. */
    @Test
    fun a_refused_write_never_deletes_a_living_row() = scenarios.forEach { (name, prepare) ->
        var writes = 0
        var undisturbed = emptyMap<String, String>()
        syncedTest {
            prepare()
            pullRefusing { _, _ -> false }
            writes = world.driver.writes.size
            assertEquals(emptyList(), markedDeletions(), name)
            assertTrue(row(club.key) in snapshot() && row(exam.key) in snapshot(), name)
            pull()
            undisturbed = snapshotWithoutPlaces()
        }
        val undone = (0 until writes).count { place ->
            var isIncomplete = false
            syncedTest {
                prepare()
                // The teacher's own, which is not sent yet: without the page it stays
                val ownDeletions = markedDeletions()
                pullRefusing { index, _ -> index == place }
                val case = "$name, write $place: ${world.driver.writes[place]}"
                assertEquals(emptyList(), markedDeletions() - ownDeletions, case)
                val afterRefusal = snapshotWithoutPlaces()
                isIncomplete = afterRefusal["cursor"] == undisturbed["cursor"] && afterRefusal != undisturbed

                assertTrue(pull().isRight())
                assertEquals(undisturbed, snapshotWithoutPlaces(), case)
                assertEquals(emptyList(), markedDeletions(), case)
                push()
                (listOf(club, exam, rosterRow, ben)).forEach { assertFalse("deletedAt" in account.row(it.key), "$case ${it.key}") }
                assertFalse("deletedAt" in account.row(ada.key), case)
                assertFalse("deletedAt" in rubricRow(), case)
            }
            isIncomplete
        }
        assertTrue(undone > 10, "$name: $undone of $writes undid a single row")
    }

    /** A push after the refusal, before the next pull, is what makes a wrong mark final. */
    @Test
    fun a_push_after_the_refusal_deletes_nothing_either() = scenarios.forEach { (name, prepare) ->
        val tables = listOf("INTO school_class", "INTO evaluation (", "INTO rubric (", "INTO class_student")
        val failed = tables.count { refused ->
            var hasFailed = false
            syncedTest {
                prepare()
                hasFailed = pullRefusing { _, sql -> refused in sql }
                push()
                assertTrue(pull().isRight())
                push()
                assertTrue(pull().isRight())
                listOf(club, ada, exam, rosterRow).forEach {
                    assertFalse("deletedAt" in account.row(it.key), "$name, $refused, ${it.key}")
                }
                assertFalse("deletedAt" in rubricRow(), "$name, $refused")
                assertEquals(emptyList(), world.inStore { parkedRows.all() }, "$name, $refused")
            }
            hasFailed
        }
        assertTrue(failed > 0, name)
    }

    @Test
    fun a_member_waits_with_the_class_whose_return_was_refused() = syncedTest {
        classDeletedHere()
        assertTrue(pullRefusing { _, sql -> "INTO school_class" in sql })
        val after = snapshot()
        (listOf(ada) + examRows).forEach { assertEquals(waits(ParkReason.MISSING_PARENT, 1), after[parked(it.key)], "${it.key}") }
        assertEquals(emptyList(), world.inStore { changes.pending() })

        assertPull(isNews = false)
        (listOf(club, ada, ben) + examRows).forEach { assertTrue(row(it.key) in snapshot(), "${it.key}") }
    }

    /** Whatever write fails: the rows of Ben may go, those of Ada never. */
    @Test
    fun only_the_rows_of_a_deleted_pupil_are_marked_when_a_parent_is_refused() =
        listOf("INTO school_class", "INTO rubric (", "INTO evaluation (").forEach { refused ->
            syncedTest {
                val rowsOfAda = listOf(ada, rosterRow.copy(studentId = ADA), grade.copy(studentId = ADA))
                val rowsOfBen = listOf(rosterRow, grade)
                delete(key(SyncCollectionType.Students, "ben"), club.key, SyncRowSamples.rubric.key)
                push()
                leaveOverlap()
                account.batch { (rowsOfAda + rowsOfBen + exam).forEach { put(it, rev = 1) } }
                assertTrue(pullRefusing { _, sql -> refused in sql }, refused)
                assertEquals(rowsOfBen.map { it.key }.toSet(), markedDeletions().toSet(), refused)
                push()
                assertTrue(pull().isRight())
                push()
                (rowsOfAda + club + exam).forEach {
                    assertTrue(row(it.key) in snapshot(), "$refused ${it.key}")
                    assertFalse("deletedAt" in account.row(it.key), "$refused ${it.key}")
                }
                rowsOfBen.forEach { assertTrue("deletedAt" in account.row(it.key), "$refused ${it.key}") }
            }
        }

    /** Else he would be missing in the class: his membership is deleted on the server, and only the roster names him. */
    @Test
    fun a_refused_name_of_a_pupil_does_not_keep_him_out_of_the_returning_class() = syncedTest {
        classDeletedHere()
        account.put(SyncItem.Student("ben", "Benjamin", sortKey = 1), rev = 4)
        assertTrue(pullRefusing { _, sql -> "UPDATE student" in sql })
        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(key(SyncCollectionType.Students, "ben"))])
        listOf(club, ben, rosterRow).forEach { assertTrue(row(it.key) in snapshot(), "${it.key}") }
    }

    /** The class is back on the server, and no evaluation says so here. Its members were not sent again. */
    @Test
    fun the_members_of_a_class_whose_new_version_was_refused_are_no_orphans() = syncedTest {
        account.delete(club.key, rev = 4, kept = club)
        assertPull()
        account.put(club, rev = 5)
        assertTrue(pullRefusing { _, sql -> "INTO school_class" in sql })
        assertEquals(waits(ParkReason.REFUSED, 5), snapshot()[parked(club.key)])
        assertEquals(emptyList(), world.inStore { changes.pending() })
    }

    /** A refused name of the class is no doubt about the pupil, who is deleted. */
    @Test
    fun a_stored_parent_with_a_refused_version_keeps_no_orphan() = syncedTest {
        account.batch {
            put(SyncRowSamples.schoolClass.copy(name = "10b"), rev = 4)
            delete(SyncRowSamples.student.key, rev = 4)
        }
        assertTrue(pullRefusing { _, sql -> "UPDATE school_class" in sql })
        assertTrue(SyncRowSamples.member.key in markedDeletions())
    }

    @Test
    fun a_member_stays_if_the_rubric_of_the_waiting_evaluation_was_deleted_too() = syncedTest {
        delete(SyncRowSamples.rubric.key)
        classDeletedHere()
        assertPull()
        (listOf(SyncRowSamples.rubric, club, ada, ben) + examRows).forEach { assertTrue(row(it.key) in snapshot(), "${it.key}") }
        assertEquals(emptyList(), markedDeletions())
    }

    /** The class would be gone with the member that no roster names. */
    @Test
    fun a_deleted_class_waits_for_the_evaluation_that_was_refused() = syncedTest {
        classDeletedInThisPull()
        assertTrue(pullRefusing { _, sql -> "INTO evaluation (" in sql })
        val after = snapshot()
        listOf(club, ben, ada).forEach {
            assertTrue(row(it.key) in after, "${it.key}")
            assertEquals(waits(ParkReason.IN_USE, 4), after[parked(it.key)], "${it.key}")
        }
        account.delete(exam.key, rev = 2)
        assertPull()
        listOf(club, ben, ada).forEach { assertFalse(row(it.key) in snapshot(), "${it.key}") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    /** An app that knows a later format wrote the evaluation. This one reads only its parents. */
    private fun PullTestDevice.putUnreadableExam(rubricKey: String = "rubrics~r1") = account.putRaw(ServerAccount.encoded(exam.key)) {
        val parents = mapOf("p1" to JsonPrimitive(rubricKey), "p2" to JsonPrimitive("classes~k0"))
        JsonObject(ServerAccount.envelope(rev = 2, time = it) + parents + ("c" to JsonPrimitive("evaluations")))
    }

    @Test
    fun a_deleted_class_waits_for_an_evaluation_that_this_app_cannot_read() = syncedTest {
        account.put(ada, rev = 1)
        assertPull()
        val other = SyncItem.SchoolClass("k9", "Other", archived = false, sortKey = 60)
        val otherMember = SyncItem.ClassMember("k9", "ben", position = 0)
        account.batch { listOf(other, otherMember).forEach { put(it, rev = 1) } }
        assertPull()
        account.batch {
            putUnreadableExam()
            listOf(club, ben, ada).forEach { delete(it.key, rev = 4) }
            listOf(other, otherMember).forEach { delete(it.key, rev = 2) }
        }
        repeat(2) { assertTrue(pull().isRight()) }
        val after = snapshot()
        assertEquals(waits(ParkReason.UNDECODABLE, 2), after[parked(exam.key)])
        listOf(club, ben, ada).forEach {
            assertTrue(row(it.key) in after, "${it.key}")
            assertEquals(waits(ParkReason.IN_USE, 4), after[parked(it.key)], "${it.key}")
        }
        listOf(other, otherMember).forEach { assertFalse(row(it.key) in after, "nobody wants ${it.key}") }
        assertEquals(emptyList(), world.inStore { changes.pending() })

        account.batch { examRows.forEach { put(it, rev = 3) } }
        assertPull()
        push()
        listOf(club, ben, ada, exam, rosterRow).forEach { assertTrue(row(it.key) in snapshot(), "${it.key}") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    /** The class went here before; the evaluation that wants it back cannot be read yet, and nothing else names Ada. */
    @Test
    fun a_member_of_a_deleted_class_waits_for_an_evaluation_that_this_app_cannot_read() =
        listOf("rubrics~r1", "rubrics~r2", "broken").forEach { rubricKey ->
            syncedTest {
                delete(key(SyncCollectionType.Rubrics, "r2"), club.key)
                push()
                leaveOverlap()
                account.batch {
                    put(ada, rev = 1)
                    putUnreadableExam(rubricKey)
                }
                repeat(2) { assertTrue(pull().isRight()) }
                assertEquals(emptyList(), world.inStore { changes.pending() }, rubricKey)
                assertTrue(parked(ada.key) in snapshot(), rubricKey)
            }
        }

    /** Graded elsewhere after he left the list here; his membership is refused in the same pull, but he is a member. */
    @Test
    fun a_roster_row_that_comes_back_knows_a_member_who_waits() = syncedTest {
        val member = key(SyncCollectionType.ClassMembers, "k1", "ben")
        val talkRow = SyncRowSamples.ungradedRosterRow
        delete(talkRow.key, member)
        push()
        leaveOverlap()
        account.batch {
            put(SyncItem.ClassMember("k1", "ben", position = 2), rev = 5)
            put(SyncItem.CriterionGrade("e2", "ben", "d1", "g1a"), rev = 1)
        }
        assertTrue(pullRefusing { _, sql -> "INTO class_student" in sql })
        assertEquals(waits(ParkReason.REFUSED, 5), snapshot()[parked(member)])
        assertEquals(ContentHash.of(talkRow), snapshot()[row(talkRow.key)])
    }
}
