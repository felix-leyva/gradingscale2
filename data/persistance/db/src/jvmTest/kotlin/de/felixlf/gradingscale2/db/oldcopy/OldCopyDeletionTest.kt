package de.felixlf.gradingscale2.db.oldcopy

import arrow.core.Some
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.db.restore.isAliveOnServer
import de.felixlf.gradingscale2.db.restore.makeUnreadable
import de.felixlf.gradingscale2.db.restore.nextRev
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the teacher deletes between the detection of an old copy (#117) and the end of its download, and what only went along. */
class OldCopyDeletionTest {
    private val gil = SyncItem.Student("gil", "Gil", sortKey = 90)

    /** This device has never synced it. */
    private val orderOfBen = SyncItem.CriterionGrade("e1", "ben", "c1b", "l2")

    private val rubricWithoutOrder = with(SyncRowSamples.rubric) {
        val content = rubric.criteria.first()
        val facts = content.subCriteria.first().copy(weight = 1.0)
        copy(rubric = rubric.copy(criteria = rubric.criteria.replacingAt(0, content.copy(subCriteria = persistentListOf(facts)))))
    }

    private fun copyTest(block: suspend PullTestDevice.(CopyRounds) -> Unit) = syncedTest {
        world.installation = Some("another phone")
        block(CopyRounds(world))
    }

    private suspend fun PullTestDevice.assertDeletedEverywhere(key: RowKey, message: String = "") {
        assertEquals(null, snapshot()[row(key)], message)
        assertFalse(isAliveOnServer(key), message)
        world.assertInSync(message)
    }

    /** No `sync_row` says that the server has it, only the old entry does. */
    @Test
    fun a_new_pupil_that_landed_without_an_answer_stays_deleted() = copyTest { rounds ->
        edit(gil)
        rounds.loseBatch(isOnServer = true)
        rounds.findOut()
        delete(gil.key)

        rounds.sync()

        assertDeletedEverywhere(gil.key)
    }

    @Test
    fun a_new_grade_that_landed_without_an_answer_goes_with_its_criterion() = copyTest { rounds ->
        edit(orderOfBen)
        rounds.loseBatch(isOnServer = true)
        rounds.findOut()
        edit(rubricWithoutOrder)
        assertEquals(null, snapshot()[row(orderOfBen.key)])

        rounds.sync()

        assertDeletedEverywhere(orderOfBen.key)
    }

    /** The original sent it, and this copy never tried to or tried with another version. */
    @Test
    fun a_new_pupil_that_the_original_sent_stays_deleted() = listOf(true, false).forEach { wasFrozen ->
        copyTest { rounds ->
            edit(gil)
            if (wasFrozen) rounds.loseBatch(isOnServer = false)
            rounds.findOut()
            account.put(version(gil, 9), nextRev(gil.key))
            delete(gil.key)

            rounds.sync("frozen: $wasFrozen")

            assertDeletedEverywhere(gil.key, "frozen: $wasFrozen")
            assertEquals(emptyList(), notices(), "frozen: $wasFrozen")
        }
    }

    /** Gil landed without an answer, the server's version cannot be taken over, and the teacher deletes him here. */
    private suspend fun PullTestDevice.deleteParkedPupil(rounds: CopyRounds) {
        edit(gil)
        rounds.loseBatch(isOnServer = true)
        rounds.findOut()
        makeUnreadable(gil.key)
        delete(gil.key)
        repeat(2) {
            assertEquals(RoundResult.Done, rounds.run(), "round $it")
            assertEquals("OLD_COPY + PENDING", snapshot()[entry(gil.key)], "round $it")
        }
        assertEquals(emptyList(), rounds.sent.toList())
    }

    @Test
    fun a_deletion_waits_while_the_servers_version_is_parked() = copyTest { rounds ->
        deleteParkedPupil(rounds)
        account.put(version(gil, 9), nextRev(gil.key))

        rounds.sync()

        assertDeletedEverywhere(gil.key)
        assertEquals(null, snapshot()[entry(gil.key)])
        assertEquals(emptyList(), notices())
    }

    @Test
    fun a_deletion_that_waited_ends_when_another_device_deletes_the_row_too() = copyTest { rounds ->
        deleteParkedPupil(rounds)
        account.delete(gil.key, nextRev(gil.key))

        rounds.sync()

        assertDeletedEverywhere(gil.key)
        assertEquals(null, snapshot()[entry(gil.key)])
        assertEquals(emptyList(), notices())
        assertEquals(emptyList(), rounds.sent.toList())
    }

    /** Whenever it was deleted here, an evaluation of another device needs the rubric. */
    @Test
    fun a_rubric_deleted_here_comes_back_for_an_evaluation_that_arrives() = listOf(true, false).forEach { isOld ->
        copyTest { rounds ->
            val debate = SyncRowSamples.debate
            val exam = SyncItem.Evaluation("e9", "r9", "New", "k1", sortKey = 30)
            val name = "deleted before the copy was found: $isOld"
            account.put(debate, rev = 3)
            assertTrue(pull().isRight())
            if (isOld) delete(debate.key)
            rounds.findOut()
            if (!isOld) delete(debate.key)
            account.put(exam, rev = 1)

            rounds.sync(name)

            assertEquals(ContentHash.of(debate), snapshot()[row(debate.key)], name)
            assertEquals(ContentHash.of(exam), snapshot()[row(exam.key)], name)
            assertTrue(isAliveOnServer(debate.key) && isAliveOnServer(exam.key), name)
            assertEquals(emptyList(), world.inStore { changes.ofOldCopy() }, name)
            world.assertInSync(name)
        }
    }

    /** Neither the server nor anybody else ever had it. */
    @Test
    fun a_new_pupil_that_was_never_sent_goes_without_a_trace() = copyTest { rounds ->
        edit(gil)
        rounds.findOut()
        delete(gil.key)

        rounds.sync()
        rounds.sync()

        assertEquals(null, snapshot()[entry(gil.key)])
        assertEquals(emptyList(), rounds.sent.toList())
        assertDeletedEverywhere(gil.key)
    }

    /** It was deleted before the detection, and a mark without a change makes no deletion of today out of it. */
    @Test
    fun an_old_deletion_that_is_marked_again_stays_old() = copyTest { rounds ->
        edit(gil)
        rounds.loseBatch(isOnServer = false)
        delete(gil.key)
        rounds.findOut()
        mark(gil.key)
        account.put(version(gil, 9), nextRev(gil.key))

        rounds.sync()

        assertTrue(isAliveOnServer(gil.key))
        world.assertInSync()
    }

    /** Saved as it was: the teacher has not deleted the member, and a third device may still bring the class back. */
    @Test
    fun a_row_that_was_saved_unchanged_and_went_with_its_parent_is_no_deletion() = copyTest { rounds ->
        val club = SyncRowSamples.all.first { it is SyncItem.SchoolClass && it.id == "k0" }
        val member = SyncRowSamples.all.first { it is SyncItem.ClassMember && it.classId == "k0" }
        edit(version(member, 1))
        rounds.findOut()
        mark(member.key)
        account.delete(club.key, nextRev(club.key), kept = club)

        assertEquals(RoundResult.Done, rounds.run())

        assertEquals(null, snapshot()[row(member.key)])
        assertEquals(null, snapshot()[entry(member.key)])
        assertTrue(isAliveOnServer(member.key))
        assertEquals(emptyList(), notices())
    }

    /** As above, while the server's own version of the member is parked: that makes no deletion of the teacher out of the mark. */
    @Test
    fun a_parked_row_that_was_saved_unchanged_and_went_with_its_parent_comes_back_with_it() = copyTest { rounds ->
        val club = SyncRowSamples.all.first { it is SyncItem.SchoolClass && it.id == "k0" }
        val member = SyncRowSamples.all.first { it is SyncItem.ClassMember && it.classId == "k0" }
        edit(version(member, 1))
        rounds.findOut()
        mark(member.key)
        makeUnreadable(member.key)
        account.delete(club.key, nextRev(club.key), kept = club)

        assertEquals(RoundResult.Done, rounds.run())
        assertEquals(null, snapshot()[row(member.key)])
        assertEquals("OLD_COPY", snapshot()[entry(member.key)])

        account.batch {
            put(club, nextRev(club.key))
            put(version(member, 9), nextRev(member.key))
        }
        assertEquals(RoundResult.Done, rounds.run())

        assertEquals(ContentHash.of(version(member, 9)), snapshot()[row(member.key)])
        assertEquals(null, snapshot()[entry(member.key)])
        assertEquals(emptyList(), rounds.sent.toList())
        world.assertInSync()
    }
}
