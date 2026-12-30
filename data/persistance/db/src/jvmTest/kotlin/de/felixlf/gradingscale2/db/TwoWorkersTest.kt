package de.felixlf.gradingscale2.db

import arrow.core.Option
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.CONFIG
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.META
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/** Two workers on one database: the late one acts on an answer whose batch is gone. */
class TwoWorkersTest {

    private suspend fun SyncWorld.leaveBatchOpen(isOnServer: Boolean) {
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { if (isOnServer) network.loseNextAnswer() else network.dropNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())
    }

    /** While the late worker holds its answer, the other one settles batch 1 and opens batch 2 with a new edit of the row. */
    private suspend fun SyncWorld.assertLateWorkerChangesNothing() {
        val late = StoppableTransport(transport)
        var afterOther = emptyMap<String, List<Map<String, String?>>>()
        late.afterNext(META) {
            assertEquals(PushResult.Done, worker().resolve())
            saveStudent("ana", "New edit")
            leaveBatchOpen(isOnServer = false)
            afterOther = driver.dump()
        }

        assertEquals(PushResult.TryLater, worker(late).resolve())

        assertEquals(afterOther, driver.dump())
        assertEquals(listOf("ana: UNKNOWN"), entries())
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }

    @Test
    fun a_late_confirmation_does_not_touch_the_next_batch() = syncTest {
        saveStudent("ana", "Ana")
        leaveBatchOpen(isOnServer = true)

        assertLateWorkerChangesNothing()

        assertEquals(mapOf("students~ana" to 2L), serverRevs())
    }

    @Test
    fun a_late_release_does_not_touch_the_next_batch() = syncTest {
        saveStudent("ana", "Ana")
        leaveBatchOpen(isOnServer = false)
        val spent = buildJsonObject {
            put("seq", 1)
            put("batch", "burn-${driver.value("SELECT id FROM sync_batch")}")
            put("at", 1)
        }
        server.write("users/$uid/meta/acks/$deviceId", spent)

        assertLateWorkerChangesNothing()

        assertEquals(mapOf("students~ana" to 1L), serverRevs(), "batch 1 never arrived")
    }

    @Test
    fun only_one_of_two_freezes() = syncTest {
        saveStudent("ana", "Ana")
        val late = StoppableTransport(transport)
        late.afterNext(CONFIG) { leaveBatchOpen(isOnServer = false) }

        assertEquals(PushResult.TryLater, worker(late).push())

        assertEquals(emptyList(), late.sent)
        assertEquals(listOf("ana: UNKNOWN"), entries())
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
    }

    /** The epoch that the late one read is older than the one the other stored, which is no reason for a full download. */
    @Test
    fun two_workers_on_a_first_upload_share_the_new_epoch() = syncTest {
        saveStudent("ana", "Ana")
        val late = StoppableTransport(transport)
        late.afterNext(CONFIG) {
            assertEquals(PushResult.Done, worker().push())
            saveStudent("ben", "Ben")
        }

        assertEquals(PushResult.Done, worker(late).push())

        assertInSync()
        assertEquals(mapOf("students~ana" to 1L, "students~ben" to 1L), serverRevs())
    }

    /** The deletion looks like nothing to send, because `sync_row` does not know yet that the row is on its way. */
    @Test
    fun a_batch_frozen_while_the_other_drops_unchanged_rows_loses_no_change() = syncTest {
        saveStudent("ana", "Ana")
        var transactions = 0
        val slowStore = object : SyncStore {
            override suspend fun <T> transaction(block: suspend SyncTransaction.() -> T): Option<T> {
                if (++transactions == 3) {
                    leaveBatchOpen(isOnServer = true)
                    daos.studentDao.deleteStudent("ana").assertWritten()
                }
                return store.transaction(block)
            }
        }

        assertEquals(PushResult.TryLater, worker(store = slowStore).push())

        assertEquals(listOf("ana: UNKNOWN", "ana: PENDING"), entries())
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 2L), serverRevs())
    }

    @Test
    fun two_calls_on_one_worker_wait_for_each_other() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport)
        val mayAnswer = CompletableDeferred<Unit>()
        transport.beforeNext(PUSH) { mayAnswer.await() }
        val sut = worker(transport)

        coroutineScope {
            val calls = listOf(async { sut.push() }, async { sut.push() }, async { sut.resolve() })
            while (entries() != listOf("ana: SENDING")) yield()
            val requests = network.requestCount
            repeat(100) { yield() }
            assertEquals(requests, network.requestCount, "nobody else asks the server")
            mayAnswer.complete(Unit)
            calls.forEach { assertEquals(PushResult.Done, it.await()) }
        }

        assertEquals(1, transport.sent.size)
        assertInSync()
    }

    @Test
    fun a_cancelled_call_leaves_the_worker_usable() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport)
        val isSending = CompletableDeferred<Unit>()
        transport.beforeNext(PUSH) {
            isSending.complete(Unit)
            CompletableDeferred<Unit>().await()
        }
        val sut = worker(transport)
        coroutineScope {
            val call = launch { sut.push() }
            isSending.await()
            call.cancelAndJoin()
        }

        assertEquals(PushResult.Done, sut.push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
    }
}
