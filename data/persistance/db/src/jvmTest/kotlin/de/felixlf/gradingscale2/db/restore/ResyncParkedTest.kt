package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTransport
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A row that came and could not be taken over still has the revision 0 of a row that did not come. It must not be deleted for
 * that: with an evaluation the rosters and grades of a whole class would go, on all devices.
 */
class ResyncParkedTest {
    private val exam = ParkedFault.exam
    private val edited = version(exam, 1)

    /** Has no tombstone and is below another evaluation. */
    private val missing = key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b")
    private val children: Set<RowKey> = withChildren(exam.key) - exam.key

    /** What the teacher has not sent, and what is right in the end. */
    private enum class Unsent { NOTHING, EDIT, DELETION }

    private suspend fun PullTestDevice.parkedReason(): String? = snapshot()[parked(exam.key)]?.substringBefore(' ')

    /** The parked row comes first or last, so it is tried on an earlier page or on the last one only. */
    private suspend fun PullTestDevice.restoreWith(fault: ParkedFault, isOnLastPage: Boolean) {
        restore()
        fault.writeTo(this)
        if (!isOnLastPage) {
            (SyncRowSamples.all - exam).chunked(5).forEach { part -> account.batch { part.forEach { put(it, nextRev(it.key)) } } }
        }
        forgetOnServer(listOf(missing))
    }

    private suspend fun PullTestDevice.assertDownloaded(what: String) {
        assertEquals(2L to null, epochAndResync(), what)
        assertFalse(row(missing) in snapshot(), "$what: this one really is missing")
    }

    @Test
    fun it_is_neither_removed_nor_sent_and_a_later_pull_decides() = cases { fault, unsent, isOnLastPage, what ->
        when (unsent) {
            Unsent.NOTHING -> Unit
            Unsent.EDIT -> edit(edited)
            Unsent.DELETION -> delete(exam.key)
        }
        restoreWith(fault, isOnLastPage)
        val onServer = account.row(exam.key)
        val transport = PullTransport(world.transport, limit = 8)

        fault.during(this) { round(transport) }

        assertTrue(transport.pulls.size > 2, what)
        assertDownloaded(what)
        assertEquals(fault.reason.name, parkedReason(), what)
        assertEquals(unsent != Unsent.DELETION, row(exam.key) in snapshot(), what)
        assertEquals(onServer, account.row(exam.key), what)
        if (unsent != Unsent.DELETION) {
            children.forEach {
                assertTrue(row(it) in snapshot(), "$what: $it")
                assertTrue(isAliveOnServer(it), "$what: $it")
            }
        }

        account.put(ParkedFault.restored, nextRev(exam.key))
        assertRound(what)

        val expected = mapOf(
            Unsent.NOTHING to ContentHash.of(ParkedFault.restored),
            Unsent.EDIT to ContentHash.of(edited),
            Unsent.DELETION to null,
        )
        assertEquals(expected[unsent], snapshot()[row(exam.key)], what)
        assertEquals(unsent != Unsent.DELETION, isAliveOnServer(exam.key), what)
        assertEquals(emptyList(), notices(), what)
        world.assertInSync(what)
    }

    private fun cases(block: suspend PullTestDevice.(ParkedFault, Unsent, isOnLastPage: Boolean, what: String) -> Unit) {
        ParkedFault.entries.forEach { fault ->
            unsentWith(fault).forEach { unsent ->
                listOf(true, false).forEach { isOnLastPage ->
                    syncedTest { block(fault, unsent, isOnLastPage, "$fault, $unsent, last page: $isOnLastPage") }
                }
            }
        }
    }

    /** An unsent change wins over the server's row, so the parent which that row names is not needed. */
    private fun unsentWith(fault: ParkedFault) = if (fault == ParkedFault.MISSING_PARENT) listOf(Unsent.NOTHING) else Unsent.entries

    /** The content of a newer app that this one could write. It is held for its schema, and it did come. */
    @Test
    fun a_row_of_a_newer_app_that_was_taken_over_stays_and_waits() = listOf(false, true).forEach { isEdited ->
        syncedTest {
            if (isEdited) edit(edited)
            restore()
            account.put(ParkedFault.restored, nextRev(exam.key), schema = 2)
            val onServer = account.row(exam.key)

            assertRound()

            assertEquals(ParkReason.NEWER_SCHEMA.name, parkedReason())
            assertEquals(ContentHash.of(if (isEdited) edited else ParkedFault.restored), snapshot()[row(exam.key)])
            assertEquals(onServer, account.row(exam.key))
            children.forEach { assertTrue(isAliveOnServer(it), "$it") }
        }
    }

    /** The class is deleted, and an evaluation that is parked may still need it. The class then comes back or goes. */
    @Test
    fun a_tombstone_that_waits_for_a_parked_row_deletes_nothing_yet() = listOf(false, true).forEach { isNeeded ->
        syncedTest {
            val club = SyncRowSamples.all.first { it.key == key(SyncCollectionType.Classes, "k0") }
            val member = key(SyncCollectionType.ClassMembers, "k0", "ben")
            val stray = SyncItem.Evaluation("e9", "r9", "New", "k0", sortKey = 30)
            restore(deleted = listOf(member, club.key))
            account.put(stray, rev = 1)

            assertRound()

            assertEquals(ParkReason.IN_USE.name, snapshot()[parked(club.key)]?.substringBefore(' '))
            assertTrue(row(club.key) in snapshot())
            assertFalse(isAliveOnServer(club.key))
            if (isNeeded) account.put(stray.copy(rubricId = "r1"), rev = 2) else account.delete(stray.key, rev = 2)
            assertRound()

            assertEquals(isNeeded, row(club.key) in snapshot())
            assertEquals(isNeeded, isAliveOnServer(club.key))
            world.assertInSync("needed: $isNeeded")
        }
    }
}
