package de.felixlf.gradingscale2.db.oldcopy

import arrow.core.Some
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowVariants
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.db.restore.ParkedFault
import de.felixlf.gradingscale2.db.restore.isAliveOnServer
import de.felixlf.gradingscale2.db.restore.nextRev
import de.felixlf.gradingscale2.db.restore.serverRow
import de.felixlf.gradingscale2.db.restore.withChildren
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which unsent changes of an old copy (#117) survive the complete download, row by row. */
class OldCopyChangesTest {
    private val exam = SyncRowSamples.evaluation
    private val facts = SyncRowSamples.criterionGrade
    private val refusals = listOf(ParkedFault.REFUSED, ParkedFault.REFUSED_OF_NEWER_APP)
    private val gil = SyncItem.Student("gil", "Gil", sortKey = 90)

    /** A device in sync with all samples at `rev` 3, whose database is about to turn out to be a copy. */
    private fun copyTest(block: suspend PullTestDevice.(CopyRounds) -> Unit) = syncedTest {
        world.installation = Some("another phone")
        block(CopyRounds(world))
    }

    private suspend fun PullTestDevice.assertStored(item: SyncItem, message: String = "") =
        assertEquals(ContentHash.of(item), snapshot()[row(item.key)], message)

    private fun PullTestDevice.putNewer(item: SyncItem) = account.put(item, nextRev(item.key))

    private suspend fun PullTestDevice.oldEntries(): Int =
        world.inStore { changes.ofOldCopy() }.size

    @Test
    fun nothing_changed_since_means_that_an_edit_and_a_deletion_are_sent_once_by_the_new_device() = copyTest { rounds ->
        edit(version(exam, 1), gil)
        delete(facts.key)
        rounds.findOut()

        rounds.sync()
        rounds.sync()

        assertStored(version(exam, 1))
        assertEquals(1, rounds.sent.size)
        listOf(exam.key, gil.key, facts.key).forEach {
            assertEquals(JsonPrimitive("device-1-copy-1"), serverRow(it)?.get("by"), "$it")
        }
        assertFalse(isAliveOnServer(facts.key))
        world.assertInSync()
        assertEquals(emptyList(), notices())
    }

    @Test
    fun a_newer_version_on_the_server_wins_over_an_old_edit_and_an_old_deletion() = SyncRowVariants.deletable.forEach { item ->
        listOf(true, false).forEach { isEdit ->
            val case = "${item.key} edit: $isEdit"
            copyTest { rounds ->
                if (isEdit) edit(version(item, 1)) else delete(item.key)
                rounds.findOut()
                putNewer(version(item, 9))

                rounds.sync(case)

                assertStored(version(item, 9), case)
                assertTrue(rounds.sent.none { batch -> "Version 1\"" in batch.body }, case)
                assertEquals(emptyList(), notices(), case)
                world.assertInSync(case)
            }
        }
    }

    /** The teacher is not told: nearly always the original has sent the change long ago. */
    @Test
    fun a_newer_deletion_on_the_server_wins_over_an_old_edit() = SyncRowVariants.deletable.forEach { item ->
        copyTest { rounds ->
            edit(version(item, 1))
            rounds.findOut()
            withChildren(item.key).forEach { key ->
                account.delete(key, nextRev(key), kept = (item as? SyncItem.SchoolClass)?.takeIf { it.key == key })
            }

            rounds.sync("${item.key}")

            assertEquals(null, snapshot()[row(item.key)], "${item.key}")
            assertFalse(isAliveOnServer(item.key), "${item.key}")
            assertEquals(emptyList(), notices(), "${item.key}")
            world.assertInSync("${item.key}")
        }
    }

    /** The teacher has not deleted the member. A third device may still bring the class back, so nobody sends a tombstone yet. */
    @Test
    fun an_old_change_that_went_with_its_parent_is_no_deletion() = copyTest { rounds ->
        val club = SyncRowSamples.all.first { it is SyncItem.SchoolClass && it.id == "k0" }
        val member = SyncRowSamples.all.first { it is SyncItem.ClassMember && it.classId == "k0" }
        edit(version(member, 1))
        rounds.findOut()
        account.delete(club.key, nextRev(club.key), kept = club)

        assertEquals(RoundResult.Done, rounds.run())

        assertEquals(null, snapshot()[row(member.key)])
        assertEquals(null, snapshot()[entry(member.key)])
        assertTrue(isAliveOnServer(member.key))
        assertEquals(emptyList(), notices())
    }

    /** The refusal was about the old device. */
    @Test
    fun a_refused_change_is_tried_again() = copyTest { rounds ->
        edit(version(exam, 1), version(facts, 1))
        world.inStore { changes.settle(exam.key, SyncableStatus.FAILED, "REFUSED") }
        rounds.findOut()
        rounds.sync()
        assertTrue(isAliveOnServer(exam.key))
        assertStored(version(exam, 1))
        world.assertInSync()
    }

    /** Each edit after the detection is one of today, on a row with an old change and on any other. */
    @Test
    fun an_edit_after_the_detection_is_a_normal_change() = copyTest { rounds ->
        edit(version(exam, 1))
        rounds.findOut()
        edit(version(exam, 2), version(facts, 2))
        putNewer(version(exam, 9))
        putNewer(version(facts, 9))

        rounds.sync()

        assertStored(version(exam, 2))
        assertStored(version(facts, 2))
        world.assertInSync()
    }

    @Test
    fun a_deletion_after_the_detection_is_sent() = copyTest { rounds ->
        edit(version(facts, 1))
        rounds.findOut()
        delete(facts.key)

        rounds.sync()

        assertFalse(isAliveOnServer(facts.key))
        world.assertInSync()
    }

    /** Some screens save rows without a change. That must not make a change of today out of an old one. */
    @Test
    fun a_row_that_is_saved_unchanged_after_the_detection_stays_old() = listOf(exam, facts, SyncRowSamples.rubric).forEach { item ->
        copyTest { rounds ->
            edit(version(item, 1))
            rounds.findOut()
            mark(item.key)
            putNewer(version(item, 9))

            rounds.sync("${item.key}")

            assertStored(version(item, 9), "${item.key}")
            world.assertInSync("${item.key}")
        }
    }

    /** With the same number of entries as rows, whatever the change went through before. */
    @Test
    fun a_frozen_row_that_was_edited_deleted_or_refused_again_has_one_entry() =
        listOf<suspend PullTestDevice.() -> Unit>(
            { edit(version(facts, 2)) },
            { delete(facts.key) },
            {
                edit(version(facts, 2))
                world.inStore { changes.settle(facts.key, SyncableStatus.FAILED, "REFUSED") }
            },
        ).forEachIndexed { case, again ->
            copyTest { rounds ->
                edit(version(facts, 1))
                loseBatch(rounds, isOnServer = false)
                again()
                rounds.findOut()
                assertEquals(1, oldEntries(), "$case")

                rounds.sync("$case")

                assertEquals(case != 1, isAliveOnServer(facts.key), "$case")
                world.assertInSync("$case")
            }
        }

    /** The later edit was based on the version that the server has, because this device had sent it. */
    @Test
    fun a_change_on_top_of_the_own_version_that_landed_survives() = listOf(facts, SyncRowSamples.rubric).forEach { item ->
        copyTest { rounds ->
            edit(version(item, 1))
            loseBatch(rounds, isOnServer = true)
            edit(version(item, 2))
            rounds.findOut()

            rounds.sync("${item.key}")

            assertStored(version(item, 2), "${item.key}")
            assertEquals(emptyList(), notices(), "${item.key}")
            world.assertInSync("${item.key}")
        }
    }

    @Test
    fun a_grade_made_again_after_its_own_deletion_landed_survives() = copyTest { rounds ->
        delete(facts.key)
        loseBatch(rounds, isOnServer = true)
        edit(version(facts, 2))
        rounds.findOut()

        rounds.sync()

        assertStored(version(facts, 2))
        world.assertInSync()
    }

    /** The number alone proves nothing: another device can have made the same revision. */
    @Test
    fun another_devices_version_with_the_same_revision_wins() = copyTest { rounds ->
        edit(version(facts, 1))
        loseBatch(rounds, isOnServer = false)
        edit(version(facts, 2))
        rounds.findOut()
        account.put(version(facts, 9), rev = 4)

        rounds.sync()

        assertStored(version(facts, 9))
        world.assertInSync()
    }

    /** As `PENDING` the old value would win once this app can take the row over. */
    @Test
    fun the_old_change_of_a_parked_row_waits_and_then_goes() = refusals.forEach { fault ->
        copyTest { rounds ->
            edit(version(exam, 1))
            rounds.findOut()
            fault.writeTo(this)
            fault.during(this) { assertEquals(RoundResult.Done, rounds.run(), "$fault") }

            assertEquals("OLD_COPY", snapshot()[entry(exam.key)], "$fault")
            assertStored(version(exam, 1), "$fault")
            assertEquals(emptyList(), rounds.sent.toList(), "$fault")

            rounds.sync("$fault")

            assertStored(ParkedFault.restored, "$fault")
            assertEquals(null, snapshot()[entry(exam.key)], "$fault")
            assertEquals(emptyList(), rounds.sent.toList(), "$fault")
        }
    }

    /** Taken over, but held: a newer app wrote more than this one can send back. The old value is gone all the same. */
    @Test
    fun a_row_of_a_newer_app_that_was_taken_over_replaces_the_old_change() = copyTest { rounds ->
        edit(version(facts, 1))
        rounds.findOut()
        account.put(version(facts, 9), rev = 4, schema = 2, extra = mapOf("colour" to JsonPrimitive("red")))

        rounds.sync()

        val end = snapshot()
        assertStored(version(facts, 9))
        assertEquals(null, end[entry(facts.key)])
        assertEquals("NEWER_SCHEMA 4", end[parked(facts.key)])
        assertTrue(end.getValue(known(facts.key)).startsWith("4 alive"))
        assertEquals(emptyList(), rounds.sent.toList())
    }

    /** Freezes and sends what waits; the answer is lost, and with [isOnServer] false the request too. */
    private suspend fun PullTestDevice.loseBatch(rounds: CopyRounds, isOnServer: Boolean) {
        val cutLine: suspend (String) -> Unit = { if (it == PUSH) world.network.setOnline(false) }
        if (isOnServer) {
            rounds.after = cutLine
        } else {
            rounds.before = cutLine
        }
        assertTrue(rounds.run() != RoundResult.Done)
        rounds.before = {}
        rounds.after = {}
        world.network.setOnline(true)
        assertTrue(world.inStore { outbox.batch() } != null)
        rounds.sent.clear()
    }
}
