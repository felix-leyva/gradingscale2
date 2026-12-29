package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PullTransport
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Something was deleted, the server knows it, and the teacher made it again without a connection. The restore raises the
 * tombstone, which says nothing new: it must not take the new one, as it would an unsent change of a row that was alive.
 */
class MadeAgainTest {
    private val facts = SyncRowSamples.criterionGrade
    private val member = SyncItem.ClassMember("k0", "ben", position = 0)
    private val ada = SyncRowSamples.student

    /** [items] are deleted on both sides, and made again here only. */
    private suspend fun PullTestDevice.madeAgain(vararg items: SyncItem) {
        delete(*items.map { it.key }.toTypedArray())
        assertRound()
        items.forEach { assertFalse(isAliveOnServer(it.key), "${it.key}") }
        edit(*items)
    }

    /** With small pages the tombstone of a grade is on an earlier page than the last. */
    @Test
    fun it_stays_and_is_sent_on_the_new_revision() = listOf<SyncItem>(version(facts, 1), version(member, 1)).forEach { item ->
        listOf(8, Int.MAX_VALUE).forEach { limit ->
            syncedTest {
                madeAgain(item)
                restore(deleted = listOf(item.key))
                val revision = nextRev(item.key)
                val transport = PullTransport(world.transport, limit)

                world.roundWith(transport)

                assertTrue(limit > 8 || transport.pulls.size > 2, "one page only")
                assertEquals(ContentHash.of(item), snapshot()[row(item.key)], "${item.key}")
                assertTrue(isAliveOnServer(item.key), "${item.key}")
                assertEquals(revision, serverRow(item.key)!!.getValue("rev").jsonPrimitive.long)
                assertEquals(emptyList(), notices())
                world.assertInSync()
                SyncWorld.open(account.server, world.uid, deviceId = "laptop").use { laptop ->
                    laptop.roundWith()
                    laptop.assertInSync("on another device")
                }
            }
        }
    }

    /** The rubric may have lost the criterion, so the tombstone waits until it can be read. */
    @Test
    fun it_stays_after_waiting_for_a_rubric_that_could_not_be_read() = syncedTest {
        madeAgain(version(facts, 1))
        restore(deleted = listOf(facts.key))
        val rubric = SyncRowSamples.rubric
        makeUnreadable(rubric.key)

        assertRound()

        assertEquals(waits(ParkReason.IN_USE, 5), snapshot()[parked(facts.key)])
        assertFalse(isAliveOnServer(facts.key))
        account.put(rubric, rev = 6)
        assertRound()

        assertEquals(ContentHash.of(version(facts, 1)), snapshot()[row(facts.key)])
        assertTrue(isAliveOnServer(facts.key))
        assertEquals(emptyList(), notices())
        world.assertInSync()
    }

    /** Distractor: it was not deleted before the restore, so the tombstone is news and wins. */
    @Test
    fun a_change_of_a_row_that_was_alive_goes_with_a_notice() = syncedTest {
        edit(version(facts, 1))
        restore(deleted = listOf(facts.key))

        assertRound()

        assertFalse(row(facts.key) in snapshot())
        assertTrue(notices().single().endsWith("1 grades, 0 other"), "${notices()}")
        assertInSyncAfterNotice()
    }

    /** The pupil was alive, and with her goes everything of hers. */
    @Test
    fun it_goes_with_a_parent_that_the_restore_deletes() = syncedTest {
        madeAgain(version(facts, 1))
        restore(deleted = withChildren(ada.key).toList())

        assertRound()

        assertFalse(row(facts.key) in snapshot())
        assertFalse(isAliveOnServer(facts.key))
        assertEquals(1, notices().size, "${notices()}")
        assertInSyncAfterNotice()
    }

    /** Both were deleted and made again. */
    @Test
    fun a_pupil_who_was_made_again_keeps_what_is_hers() = syncedTest {
        val gil = SyncItem.Student("gil", "Gil", sortKey = 90)
        val inClub = SyncItem.ClassMember("k0", "gil", position = 5)
        edit(gil, inClub)
        assertRound()
        delete(gil.key)
        assertRound()
        edit(gil, inClub)
        restore(deleted = listOf(gil.key, inClub.key))

        assertRound()

        listOf(gil, inClub).forEach {
            assertEquals(ContentHash.of(it), snapshot()[row(it.key)], "${it.key}")
            assertTrue(isAliveOnServer(it.key), "${it.key}")
        }
        assertEquals(emptyList(), notices())
        assertTrue(row(key(SyncCollectionType.ClassMembers, "k0", "ben")) in snapshot())
        world.assertInSync()
    }

    /** The grades of a deleted scale wait for it, but this scale stays. */
    @Test
    fun a_scale_that_was_made_again_keeps_its_grades() = syncedTest {
        val scale = SyncRowSamples.all.first { it.key == key(SyncCollectionType.GradeScales, "g0") }
        val grade = SyncRowSamples.all.first { it.key == key(SyncCollectionType.Grades, "g0a") }
        delete(scale.key)
        assertRound()
        edit(scale, version(grade, 1))
        restore(deleted = listOf(scale.key, grade.key))

        assertRound()

        assertEquals(emptyMap(), snapshot().filterKeys { it.startsWith("parked") })
        listOf(scale, version(grade, 1)).forEach { assertEquals(ContentHash.of(it), snapshot()[row(it.key)], "${it.key}") }
        world.assertInSync()
    }
}
