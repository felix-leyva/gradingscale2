package de.felixlf.gradingscale2.db

import arrow.core.left
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.puller
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.sync.PullProblem
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** A full download (#117) that has begun and not ended: nothing is sent, and an emptied account is no new one. */
class RunningResyncTest {
    private fun syncedTest(block: suspend SyncWorld.() -> Unit) = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(PushResult.Done, worker().push())
        saveStudent("ana", "Anna")
        block()
    }

    private suspend fun SyncWorld.beginOldCopy() = inStore {
        changes.setAsOldCopy()
        state.beginOldCopy("device-1-new", "installation")
    }

    private suspend fun SyncWorld.beginOtherEpoch(epoch: Long) = inStore {
        knownRows.forgetRevisions()
        state.beginOtherEpoch(epoch)
    }

    @Test
    fun nothing_is_sent_although_the_epoch_is_the_right_one() = syncedTest {
        beginOtherEpoch(1)
        val before = driver.dump()

        assertEquals(PushResult.FullResyncNeeded, worker().push())

        assertEquals(before, driver.dump())
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
    }

    /** With no epoch on either side it would else make the first one, before the old changes are looked at. */
    @Test
    fun an_old_copy_that_never_synced_sends_nothing_to_an_account_without_an_epoch() = syncTest {
        beginOldCopy()
        saveStudent("ana", "Ana")

        assertEquals(PushResult.FullResyncNeeded, worker(deviceId = "device-1-new").push())

        assertEquals(AcceptedTerms.emptied, server.read("users/$uid"))
    }

    @Test
    fun an_emptied_or_changed_account_is_not_taken_for_a_new_one() =
        listOf(JsonNull, JsonPrimitive(1), JsonPrimitive(3)).forEach { epoch ->
            syncedTest {
                beginOtherEpoch(2)
                server.write("users/$uid/meta/epoch", epoch)
                val before = driver.dump()

                assertEquals(PullProblem.EpochChanged.left(), puller().invoke(), "$epoch")
                assertEquals(PushResult.FullResyncNeeded, worker().push(), "$epoch")

                assertEquals(before, driver.dump(), "$epoch")
                assertEquals(mapOf("students~ana" to 1L), serverRevs(), "$epoch")
            }
        }

    @Test
    fun a_complete_download_ends_it_and_the_change_is_sent_on_the_new_revision() = syncedTest {
        server.write("users/$uid/meta/epoch", JsonPrimitive(2))
        server.write("users/$uid/rows/students~ana/rev", JsonPrimitive(6))
        beginOtherEpoch(2)

        assertEquals(true, puller().invoke().getOrNull())
        assertEquals(2L to null, inStore { state.read() }.let { it.epoch to it.resync })
        assertEquals(PushResult.Done, worker().push())

        assertInSync()
        assertEquals(mapOf("students~ana" to 7L), serverRevs())
    }
}
