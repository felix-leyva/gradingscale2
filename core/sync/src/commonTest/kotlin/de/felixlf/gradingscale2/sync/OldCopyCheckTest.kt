package de.felixlf.gradingscale2.sync

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.some
import de.felixlf.gradingscale2.entities.sync.store.Resync
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whether the data belongs to this installation, by the installation id alone (#117). */
class OldCopyCheckTest {
    private class CheckRun(stored: SyncState) {
        val store = StartStore(stored)
        var installation: Option<String> = "here".some()
        var reads = 0
        var devices = 0

        /** A new one stands for a new process. */
        fun check() = OldCopyCheck(
            store = store,
            installationId = {
                reads++
                installation
            },
            newDeviceId = { "new-${++devices}" },
        )
    }

    private fun checkTest(stored: SyncState, block: suspend CheckRun.() -> Unit) = runTest { CheckRun(stored).block() }

    @Test
    fun data_of_this_installation_stays_as_it_is() = checkTest(StartStore.OWNED) {
        assertTrue(check().pass())
        assertEquals(StartStore.OWNED, store.stored)
        assertEquals(emptyList(), store.log)
    }

    /** Without an id it was written before there was one, so nobody knows where it comes from. */
    @Test
    fun data_of_another_or_an_unknown_installation_gets_a_new_device() = listOf("elsewhere", null).forEach { id ->
        checkTest(StartStore.OWNED.copy(installationId = id)) {
            assertTrue(check().pass())
            assertEquals(listOf("changes", "reset"), store.log, "The entries go first, or the batch would be left")
            assertEquals("new-1" to "here", store.stored.deviceId to store.stored.installationId)
            assertEquals(Resync(ResyncReason.OLD_COPY, epoch = 4), store.stored.resync)
        }
    }

    @Test
    fun two_starts_in_a_row_reset_once() = checkTest(StartStore.OWNED.copy(installationId = "elsewhere")) {
        assertTrue(check().pass())
        assertTrue(check().pass())
        assertEquals("new-1", store.stored.deviceId)
        assertEquals(1, devices)
    }

    @Test
    fun one_process_asks_once() = checkTest(StartStore.OWNED) {
        val check = check()
        assertTrue(check.pass())
        store.stored = StartStore.OWNED.copy(installationId = "elsewhere")
        assertTrue(check.pass())
        assertEquals(1, reads)
        assertEquals(emptyList(), store.log)
    }

    @Test
    fun without_an_owner_nothing_is_written() = checkTest(StartStore.NO_OWNER.copy(installationId = "elsewhere")) {
        assertTrue(check().pass())
        assertEquals(emptyList(), store.log)
    }

    /** A locked device is no copy. */
    @Test
    fun an_unreadable_id_is_asked_again_and_never_resets() = checkTest(StartStore.OWNED.copy(installationId = "elsewhere")) {
        installation = None
        val check = check()
        repeat(3) { assertFalse(check.pass()) }
        assertEquals(emptyList(), store.log)
        installation = Some("elsewhere")
        assertTrue(check.pass())
        assertEquals(emptyList(), store.log)
    }

    @Test
    fun a_busy_database_is_asked_again() = checkTest(StartStore.OWNED.copy(installationId = "elsewhere")) {
        store.isBusy = true
        val check = check()
        assertFalse(check.pass())
        store.isBusy = false
        assertTrue(check.pass())
        assertEquals(listOf("changes", "reset"), store.log)
    }

    /** A sign-out or a take-over between the two reads: what counts is what is stored when the data would be reset. */
    @Test
    fun an_owner_that_goes_or_changes_meanwhile_is_left_alone() =
        listOf(StartStore.NO_OWNER, StartStore.OWNED.copy(uid = "b")).forEach { meanwhile ->
            checkTest(StartStore.OWNED.copy(installationId = "elsewhere")) {
                store.beforeTransaction = { store.stored = meanwhile }
                assertTrue(check().pass())
                assertEquals(meanwhile, store.stored)
                assertEquals(emptyList(), store.log)
            }
        }
}
