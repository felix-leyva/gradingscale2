package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.AcceptedTerms.emptyAccount
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.deleteAccount
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.refuseStudents
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.ACCOUNT
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.META
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PULL
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.SyncRound
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.syncRound
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Another device has deleted the account: the server has no epoch any more. That must not end as `FullResyncNeeded`, whose
 * answer (#117) would compare the local data with an empty account.
 */
class DeletedAccountTest {
    private var batchCount = 0
    private val pushDeleted = PushResult.Paused(SyncPause.ACCOUNT_DELETED)
    private val roundDeleted = RoundResult.Paused(SyncPause.ACCOUNT_DELETED)

    private fun SyncWorld.round(transport: SyncTransport = this.transport): SyncRound =
        syncRound(
            uid = uid,
            deviceId = deviceId,
            store = store,
            transport = transport,
            accounts = accounts,
            appVersion = "7",
            onParked = { _, _ -> },
            rubricArrivals = {},
            ownEntry = ownDeviceEntry(),
            installationId = marker,
            newDeviceId = ::nextDeviceId,
        ) { "$deviceId-${++batchCount}" }

    private suspend fun SyncWorld.names(): List<String?> = driver.rows("SELECT name FROM student ORDER BY name").map { it["name"] }

    /** Ana is on the server and here. */
    private fun syncedTest(block: suspend SyncWorld.() -> Unit) = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(RoundResult.Done, round().run())
        block()
    }

    /** Ana was renamed and the batch with it got lost, or with [isArrived] only its answer. */
    private fun openBatchTest(isArrived: Boolean, block: suspend SyncWorld.() -> Unit) = syncedTest {
        saveStudent("ana", "Anna")
        val losing = StoppableTransport(transport)
        losing.beforeNext(PUSH) { if (isArrived) network.loseNextAnswer() else network.dropNextRequest() }
        assertEquals(PushResult.TryLater, worker(losing).push())
        block()
    }

    @Test
    fun every_way_to_the_server_finds_the_deletion_and_changes_nothing_here() = mapOf<String, suspend SyncWorld.() -> Any>(
        "round" to { round().run() },
        "last send" to { round().sendOnly() },
        "push" to { worker().push() },
    ).forEach { (name, call) ->
        syncedTest {
            saveStudent("ana", "Anna")
            deleteAccount()
            val before = driver.dump()

            assertEquals(if (name == "push") pushDeleted else roundDeleted, call(), name)

            assertEquals(before, driver.dump(), name)
            assertEquals(JsonNull, server.read("users/$uid"), name)
        }
    }

    @Test
    fun a_device_without_changes_finds_it_with_the_next_round() = syncedTest {
        deleteAccount()
        val before = driver.dump()
        val transport = StoppableTransport(transport)
        transport.before = { if (it == PULL || it == PUSH) error("nothing to fetch or send") }

        assertEquals(roundDeleted, round(transport).run())
        assertEquals(before, driver.dump())
    }

    @Test
    fun a_marker_that_cannot_be_read_never_ends_as_a_full_resync() = mapOf<String, Pair<suspend SyncWorld.() -> Unit, List<Any>>>(
        "offline" to Pair({ network.setOnline(false) }, listOf(PushResult.TryLater, RoundResult.Unreachable)),
        "bad answer" to Pair(
            { server.write("accountState/$uid", JsonPrimitive("gone")) },
            listOf(PushResult.TryLater, RoundResult.TryLater),
        ),
        "expired token" to Pair(
            { server.expire(assertNotNull(accounts.token.getOrNull()).value) },
            listOf(PushResult.Paused(SyncPause.SIGN_IN_EXPIRED), RoundResult.Paused(SyncPause.SIGN_IN_EXPIRED)),
        ),
    ).forEach { (name, case) ->
        val (breakLine, expected) = case
        listOf<suspend SyncWorld.(SyncTransport) -> Any>({ worker(it).push() }, { round(it).run() }).zip(expected)
            .forEach { (call, result) ->
                syncedTest {
                    saveStudent("ana", "Anna")
                    deleteAccount()
                    val before = driver.dump()
                    val transport = StoppableTransport(transport)
                    transport.beforeNext(ACCOUNT) { breakLine() }

                    assertEquals(result, call(transport), name)
                    assertEquals(before, driver.dump(), name)
                }
            }
    }

    /** With the marker of somebody else only. */
    @Test
    fun without_the_marker_it_is_a_full_resync_as_before() = syncedTest {
        saveStudent("ana", "Anna")
        server.write("accountState/uid-2/deleting", JsonPrimitive(1))
        server.emptyAccount(uid)

        assertEquals(PushResult.FullResyncNeeded, worker().push())
        assertEquals(RoundResult.FullResyncNeeded, round().run())
        assertEquals(RoundResult.FullResyncNeeded, round().sendOnly())
        assertEquals(listOf("ana: PENDING"), entries())
    }

    /** Its burn is refused like every write, so nobody knows that it can never land. */
    @Test
    fun an_open_batch_of_the_old_epoch_stays() = listOf(false, true).forEach { isArrived ->
        openBatchTest(isArrived) {
            deleteAccount()
            val before = driver.dump()

            assertEquals(pushDeleted, worker().resolve(), "arrived: $isArrived")
            assertEquals(pushDeleted, worker().push(), "arrived: $isArrived")
            assertEquals(roundDeleted, round().run(), "arrived: $isArrived")
            assertEquals(roundDeleted, round().sendOnly(), "arrived: $isArrived")

            assertEquals(listOf("ana: UNKNOWN"), entries(), "arrived: $isArrived")
            assertEquals(before, driver.dump(), "arrived: $isArrived")
        }
    }

    @Test
    fun an_open_batch_stays_while_the_marker_cannot_be_read() = openBatchTest(isArrived = false) {
        deleteAccount()
        val before = driver.dump()
        val transport = StoppableTransport(transport)
        transport.beforeNext(ACCOUNT) { network.setOnline(false) }

        assertEquals(PushResult.TryLater, worker(transport).resolve())
        assertEquals(before, driver.dump())
    }

    /** At each of the eight requests of a round that sends. */
    @Test
    fun a_deletion_in_the_middle_of_a_round_loses_nothing() = (1..8).forEach { count ->
        syncedTest {
            saveStudent("cem", "Cem")
            var seen = 0
            val transport = StoppableTransport(transport)
            transport.before = { if (++seen == count) deleteAccount() }

            val first = round(transport).run()

            assertEquals(if (count == 8) RoundResult.TryLater else roundDeleted, first, "at $count")
            assertEquals(roundDeleted, round().run(), "at $count")
            assertEquals(listOf<String?>("Ana", "Cem"), names(), "at $count")
            assertEquals(1, entries().size, "at $count")
        }
    }

    @Test
    fun a_deletion_before_the_pull_after_a_refusal_is_found() = syncedTest {
        saveStudent("ana", "Anna")
        refuseStudents(listOf("ana"))
        val transport = StoppableTransport(transport)
        // The answer to the burn has given the batch up; the next question is that of the pull
        transport.after = { if (it == META && transport.burns.size == 1) deleteAccount() }

        assertEquals(pushDeleted, worker(transport).push())

        assertEquals(listOf("ana: PENDING"), entries())
        assertEquals(listOf<String?>("Anna"), names())
    }

    /**
     * The device knows no epoch yet, but the server had one a moment ago. Deleted after the first page, the next one is empty;
     * deleted after the last one, that page has arrived and is not applied.
     */
    @Test
    fun a_deletion_during_the_first_download_is_found() = listOf(1, 2).forEach { page ->
        syncedTest {
            listOf("ben" to "Ben", "cem" to "Cem", "dea" to "Dea").forEach { (id, name) ->
                saveStudent(id, name)
                assertEquals(RoundResult.Done, round().run())
            }
            SyncWorld.open(server, uid, deviceId = "device-2").use { second ->
                val transport = PullTransport(second.transport, limit = 3)
                transport.onPageAnswered = { if (it == page) deleteAccount() }

                assertEquals(roundDeleted, second.round(transport).run(), "after page $page")
                assertEquals(2, transport.pulls.size, "after page $page")
                assertEquals(null, second.inStore { state.read() }.epoch, "after page $page")
                assertEquals(listOf<String?>("Ana", "Ben", "Cem"), second.names(), "what had come stays, after page $page")
            }
        }
    }

    /** The epoch is higher, so all would be downloaded again; but the marker is asked before anything is forgotten here. */
    @Test
    fun a_deleted_account_with_a_higher_epoch_is_not_a_restored_one() = syncedTest {
        saveStudent("ana", "Anna")
        server.write("accountState/$uid/deleting", JsonPrimitive(1))
        server.write("users/$uid/meta/epoch", JsonPrimitive(2))
        val before = driver.dump()
        val transport = StoppableTransport(transport)
        transport.before = { if (it == PULL) error("nothing to fetch") }

        assertEquals(roundDeleted, round(transport).run())

        assertEquals(before, driver.dump())
    }

    @Test
    fun a_marker_that_cannot_be_read_begins_no_complete_download() = syncedTest {
        server.write("users/$uid/meta/epoch", JsonPrimitive(2))
        val before = driver.dump()
        val transport = StoppableTransport(transport)
        transport.beforeNext(ACCOUNT) { network.setOnline(false) }

        assertEquals(RoundResult.Unreachable, round(transport).run())

        assertEquals(before, driver.dump())
    }

    /** The complete download has begun, and what it has not brought yet would be missing at its end. */
    @Test
    fun a_deletion_during_a_complete_download_deletes_nothing_here() = listOf<suspend SyncWorld.() -> Unit>(
        { deleteAccount() },
        // The data is still there: only the marker says it
        { server.write("accountState/$uid/deleting", JsonPrimitive(1)) },
    ).forEachIndexed { case, delete ->
        listOf(1, 2).forEach { page ->
            syncedTest {
                listOf("ben" to "Ben", "cem" to "Cem", "dea" to "Dea").forEach { (id, name) ->
                    saveStudent(id, name)
                    assertEquals(RoundResult.Done, round().run())
                }
                server.write("users/$uid/rows/students~ana", JsonNull)
                server.write("users/$uid/meta/epoch", JsonPrimitive(2))
                val transport = PullTransport(transport, limit = 2)
                transport.onPageAnswered = { if (it == page) delete() }

                assertEquals(roundDeleted, round(transport).run(), "$case after page $page")

                val stopped = driver.dump()
                assertEquals(listOf<String?>("Ana", "Ben", "Cem", "Dea"), names(), "$case after page $page")
                assertEquals(roundDeleted, round().run(), "$case after page $page")
                assertEquals(stopped, driver.dump(), "$case after page $page")
            }
        }
    }

    /** The deletion stopped halfway, so the account still exists (§13.3). Later the marker may be cleared by hand. */
    @Test
    fun signed_in_again_it_stays_deleted_until_the_marker_is_gone() = syncedTest {
        deleteAccount()
        accounts.token = FakeAccountService.signedIn(uid, provider = "google.com", emailVerified = null).token
        assertEquals(roundDeleted, round().run())

        server.write("accountState/$uid", JsonNull)

        assertEquals(RoundResult.FullResyncNeeded, round().run())
        assertEquals(listOf<String?>("Ana"), names())
    }
}
