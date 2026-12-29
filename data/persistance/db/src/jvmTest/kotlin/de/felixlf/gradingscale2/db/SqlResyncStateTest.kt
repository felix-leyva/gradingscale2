package de.felixlf.gradingscale2.db

import arrow.core.None
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.Resync
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the database keeps of a full download (#117): beginning, going on after a restart, and ending. */
class SqlResyncStateTest {
    private val ana = RowKey(SyncCollectionType.Students, persistentListOf("ana"))
    private val member = RowKey(SyncCollectionType.ClassMembers, persistentListOf("k1", "ana"))
    private val rubric = RowKey(SyncCollectionType.Rubrics, persistentListOf("r1"))

    private suspend fun SyncWorld.state(): SyncState = inStore { state.read() }

    private suspend fun SyncWorld.assertRefused(message: String, block: suspend SyncTransaction.() -> Unit) {
        val before = driver.dump()
        assertEquals(None, store.transaction(block), message)
        assertEquals(before, driver.dump(), message)
    }

    private fun syncedTest(block: suspend SyncWorld.() -> Unit) = syncTest {
        driver.sql(
            "UPDATE sync_state SET next_seq = 8, epoch = 3, cursor = 17, account_email = 'a@school.test', first_sync_done = 1, " +
                "installation_id = 'first'",
        )
        block()
    }

    @Test
    fun an_old_copy_is_a_new_device_of_the_same_owner() = syncedTest {
        val before = state()
        inStore { state.beginOldCopy("device-2", "second") }

        val expected = before.copy(
            deviceId = "device-2",
            installationId = "second",
            nextSeq = 1,
            cursor = 0,
            epoch = null,
            resync = Resync(ResyncReason.OLD_COPY, epoch = 3),
        )
        assertEquals(expected, state())
    }

    @Test
    fun another_epoch_keeps_the_device_and_its_sequence() = syncedTest {
        val before = state()
        inStore { state.beginOtherEpoch(5) }
        assertEquals(before.copy(cursor = 0, epoch = null, resync = Resync(ResyncReason.OTHER_EPOCH, epoch = 5)), state())
    }

    /** The epoch column is empty then, and the last known one must not be lost with it. */
    @Test
    fun a_copy_found_during_a_full_download_keeps_its_epoch() = syncedTest {
        inStore { state.beginOtherEpoch(5) }
        inStore { state.beginOldCopy("device-2", "second") }
        assertEquals(Resync(ResyncReason.OLD_COPY, epoch = 5), state().resync)

        inStore { state.beginOldCopy("device-3", "third") }
        assertEquals(Resync(ResyncReason.OLD_COPY, epoch = 5), state().resync)
    }

    @Test
    fun a_download_can_start_again_with_a_newer_epoch() = syncedTest {
        inStore {
            state.beginOldCopy("device-2", "second")
            state.setCursor(9)
            state.beginOtherEpoch(6)
        }
        assertEquals(Resync(ResyncReason.OTHER_EPOCH, epoch = 6), state().resync)
        assertEquals(0L to "device-2", state().let { it.cursor to it.deviceId })
    }

    @Test
    fun a_copy_of_a_device_that_never_synced_knows_no_epoch() = syncTest {
        inStore { state.beginOldCopy("device-2", "second") }
        assertEquals(Resync(ResyncReason.OLD_COPY, epoch = null), state().resync)
    }

    @Test
    fun the_epoch_of_a_complete_download_ends_it() = syncedTest {
        listOf<suspend SyncTransaction.() -> Unit>({ state.beginOldCopy("device-2", "second") }, { state.beginOtherEpoch(5) }).forEach {
            inStore(it)
            inStore { state.setEpoch(5) }
            assertEquals(5L to null, state().let { state -> state.epoch to state.resync })
            assertRefused("nothing is left of the old epoch") { state.endResync() }
        }
    }

    @Test
    fun only_a_download_without_any_epoch_ends_without_one() = syncTest {
        assertRefused("none runs") { state.endResync() }
        inStore { state.beginOtherEpoch(5) }
        assertRefused("an epoch is known") { state.endResync() }
        driver.sql("UPDATE sync_state SET resync_epoch = NULL")

        inStore { state.endResync() }

        assertEquals(null to null, state().let { it.epoch to it.resync })
    }

    @Test
    fun without_an_owner_nothing_is_downloaded_again() = syncTest {
        inStore { localData.forgetAccount() }
        assertRefused("old copy") { state.beginOldCopy("device-2", "second") }
        assertRefused("other epoch") { state.beginOtherEpoch(5) }
    }

    /** Under the new device id no ack could ever name it. */
    @Test
    fun a_batch_in_flight_has_to_be_ended_first() = syncedTest {
        inStore {
            changes.mark(ana)
            outbox.freeze(FrozenBatch("b1", 4, "{}"), persistentListOf(FrozenRow(ana, rev = 2, hash = "h")))
        }
        assertRefused("old copy") { state.beginOldCopy("device-2", "second") }
        assertRefused("other epoch") { state.beginOtherEpoch(5) }

        inStore {
            changes.setAsOldCopy()
            state.beginOldCopy("device-2", "second")
        }
        assertEquals("device-2", state().deviceId)
    }

    @Test
    fun a_device_id_the_server_would_refuse_is_none() = syncedTest {
        listOf("", "42", "a/b").forEach { assertRefused(it) { state.beginOldCopy(it, "second") } }
    }

    @Test
    fun forgotten_revisions_leave_everything_else_that_was_known() = syncTest {
        inStore {
            knownRows.put(KnownRow(rubric, rev = 7, isDeleted = false, hash = "h", base = "base"))
            knownRows.put(KnownRow(member, rev = 2, isDeleted = true, hash = null, base = null))
            assertEquals(emptyList(), knownRows.withoutRevision())

            knownRows.forgetRevisions()

            assertEquals(listOf(member, rubric), knownRows.withoutRevision().map { it.key })
            val (deleted, alive) = knownRows.withoutRevision()
            assertEquals(listOf(0L, true, null, null), listOf(deleted.rev, deleted.isDeleted, deleted.hash, deleted.base))
            assertEquals(listOf(0L, false, "h", "base"), listOf(alive.rev, alive.isDeleted, alive.hash, alive.base))
        }
    }

    @Test
    fun a_row_that_was_taken_over_again_has_its_revision() = syncTest {
        inStore {
            listOf(ana, member).forEach { knownRows.put(KnownRow(it, rev = 7, isDeleted = false, hash = "h", base = null)) }
            knownRows.forgetRevisions()
            knownRows.put(KnownRow(ana, rev = 1, isDeleted = false, hash = "h", base = null))
            assertEquals(listOf(member), knownRows.withoutRevision().map { it.key })
        }
    }

    @Test
    fun a_removed_row_is_known_no_more_and_the_others_are() = syncTest {
        inStore {
            listOf(ana, member, rubric).forEach { knownRows.put(KnownRow(it, rev = 7, isDeleted = false, hash = "h", base = null)) }
            knownRows.remove(member)
            assertEquals(listOf(true, false, true), listOf(ana, member, rubric).map { knownRows.find(it) != null })
        }
    }
}
