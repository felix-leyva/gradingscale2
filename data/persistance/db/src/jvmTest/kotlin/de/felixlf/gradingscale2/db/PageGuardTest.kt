package de.felixlf.gradingscale2.db

import arrow.core.left
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.PullProblem
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What can happen here while an answer of the server is on its way. */
class PageGuardTest {
    private val ada = SyncRowSamples.student
    private val otherAccount = PullProblem.Server(TransportError.OtherAccount)

    /** [meanwhile] comes between the request for the page and its answer. */
    private fun assertNotApplied(problem: PullProblem, name: String, meanwhile: suspend SyncWorld.() -> Unit) = syncedTest {
        account.put(version(ada, 1), rev = 4)
        val transport = PullTransport(world.transport)
        var before = emptyMap<String, List<Map<String, String?>>>()
        transport.onPageAnswered = {
            world.meanwhile()
            before = world.driver.dump()
        }
        assertEquals(problem.left(), pull(transport = transport), name)
        assertEquals(1, transport.pulls.size)
        assertEquals(before, world.driver.dump(), name)
    }

    @Test
    fun a_page_for_another_account_is_not_applied() {
        assertNotApplied(otherAccount, "signed in as someone else") { driver.sql("UPDATE sync_state SET uid = 'uid-2'") }
        assertNotApplied(otherAccount, "signed out") { driver.sql("UPDATE sync_state SET uid = NULL") }
        assertNotApplied(otherAccount, "and reset") { driver.sql("UPDATE sync_state SET uid = NULL, epoch = NULL, cursor = 0") }
    }

    /** The page would move the cursor forward again, and everything before it would be missing for ever. */
    @Test
    fun a_page_from_before_a_reset_is_not_applied() {
        assertNotApplied(PullProblem.StateChanged, "cursor reset") { inStore { state.setCursor(0) } }
        assertNotApplied(PullProblem.StateChanged, "cursor moved") { inStore { state.setCursor(state.read().cursor + 1) } }
        assertNotApplied(PullProblem.StateChanged, "epoch raised") { inStore { state.setEpoch(2) } }
        assertNotApplied(PullProblem.StateChanged, "epoch cleared") { driver.sql("UPDATE sync_state SET epoch = NULL") }
    }

    /** During a complete download the epoch is null and the cursor can be 0, so neither shows that another one has begun. */
    @Test
    fun a_page_of_an_earlier_complete_download_is_not_applied() = mapOf<String, suspend SyncTransaction.() -> Unit>(
        "epoch raised again" to { state.beginOtherEpoch(3) },
        "an old copy" to { state.beginOldCopy("device-1", "installation") },
        "another device id" to { state.beginOldCopy("device-2", "installation").also { state.beginOtherEpoch(2) } },
        "ended by another worker" to { state.setEpoch(2) },
    ).forEach { (name, meanwhile) ->
        syncedTest {
            account.setEpoch(2)
            world.inStore { state.beginOtherEpoch(2) }
            val transport = PullTransport(world.transport)
            var before = emptyMap<String, List<Map<String, String?>>>()
            transport.onPageAnswered = {
                world.inStore(meanwhile)
                before = world.driver.dump()
            }
            assertEquals(PullProblem.StateChanged.left(), pull(transport = transport), name)
            assertEquals(before, world.driver.dump(), name)
        }
    }

    @Test
    fun nothing_is_applied_over_a_batch_in_flight() = assertNotApplied(PullProblem.BatchInFlight, "a push has started") {
        inStore {
            changes.mark(ada.key)
            outbox.freeze(FrozenBatch("b1", 1, "{}"), persistentListOf(FrozenRow(ada.key, rev = 4, hash = "h")))
        }
    }

    @Test
    fun a_pull_for_an_account_that_is_not_the_one_of_the_data_asks_nothing() = syncedTest {
        listOf("'uid-2'", "NULL").forEach { uid ->
            world.driver.sql("UPDATE sync_state SET uid = $uid")
            val transport = PullTransport(world.transport)
            assertEquals(otherAccount.left(), pull(transport = transport), uid)
            assertEquals(0, transport.metaRequests)
        }
    }

    @Test
    fun capture_is_as_it_was_before() = listOf(true, false).forEach { isCapturing ->
        syncedTest {
            world.inStore { state.setCapture(isCapturing) }
            account.put(version(ada, 1), rev = 4)
            assertPull()
            assertEquals("$isCapturing", snapshot()["capture"])
            assertEquals(ContentHash.of(version(ada, 1)), snapshot()[row(ada.key)])
            assertTrue(snapshot().keys.none { it.startsWith("entry") }, "what came from the server is no local change")
        }
    }

    @Test
    fun an_edit_while_the_answer_is_on_its_way_is_kept() = syncedTest {
        account.put(version(ada, 1), rev = 4)
        val transport = PullTransport(world.transport)
        transport.onPageAnswered = { edit(version(ada, 2)) }
        assertTrue(pull(transport = transport).isRight())
        assertEquals(ContentHash.of(version(ada, 2)), snapshot()[row(ada.key)])
        assertEquals(PENDING, snapshot()[entry(ada.key)])
    }
}
