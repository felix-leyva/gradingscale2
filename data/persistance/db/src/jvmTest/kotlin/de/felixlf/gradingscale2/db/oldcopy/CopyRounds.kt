package de.felixlf.gradingscale2.db.oldcopy

import arrow.core.getOrElse
import de.felixlf.gradingscale2.db.StoppableTransport
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.ownDeviceEntry
import de.felixlf.gradingscale2.db.restore.newBatchId
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.SyncRound
import de.felixlf.gradingscale2.sync.fake.FakeSyncTransport
import de.felixlf.gradingscale2.sync.syncRound
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** The rounds of an app whose database can get a new device id. Each one is a new worker for the id that is stored then. */
internal class CopyRounds(val world: SyncWorld, private val pageLimit: Int = Int.MAX_VALUE) {
    /** Every batch with rows that was tried, over all rounds. */
    val sent = mutableListOf<FrozenBatch>()
    var before: suspend (request: String) -> Unit = {}
    var after: suspend (request: String) -> Unit = {}

    suspend fun deviceId(): String = checkNotNull(world.inStore { state.read() }.deviceId)

    suspend fun run(): RoundResult = withRound { run() }

    suspend fun sendOnly(): RoundResult = withRound { sendOnly() }

    /** As the service does it: a round that made a new device of the copy is followed by one of that device. */
    suspend fun sync(message: String = "") {
        val first = run()
        assertEquals(RoundResult.Done, if (first == RoundResult.TryLater) run() else first, message)
    }

    /** What the start of the app does with a copy whose installation id is another one. */
    suspend fun findOut() {
        val installation = world.installation.getOrElse { fail("The marker cannot be read") }
        if (world.inStore { state.read() }.installationId == installation) fail("Not a copy")
        world.takeForOldCopy()
    }

    /** Freezes and sends what waits; the answer is lost, and with [isOnServer] false the request too. */
    suspend fun loseBatch(isOnServer: Boolean) {
        val cutLine: suspend (String) -> Unit = { if (it == PUSH) world.network.setOnline(false) }
        if (isOnServer) after = cutLine else before = cutLine
        assertTrue(run() != RoundResult.Done)
        before = {}
        after = {}
        world.network.setOnline(true)
        assertTrue(world.inStore { outbox.batch() } != null)
        sent.clear()
    }

    private suspend fun withRound(ask: suspend SyncRound.() -> RoundResult): RoundResult {
        val id = deviceId()
        val real = FakeSyncTransport(world.server, world.uid, id, world.accounts, world.network)
        val paged = object : SyncTransport by real {
            override suspend fun pull(since: Long, until: Long, limit: Int) = real.pull(since, until, minOf(limit, pageLimit))
        }
        val line = StoppableTransport(paged, before = { before(it) }, after = { after(it) })
        val round = syncRound(
            uid = world.uid,
            deviceId = id,
            store = world.store,
            transport = line,
            accounts = world.accounts,
            appVersion = "7",
            onParked = { _, _ -> },
            rubricArrivals = {},
            ownEntry = ownDeviceEntry(),
            installationId = world.marker,
            newDeviceId = world::nextDeviceId,
            newId = ::newBatchId,
        )
        return try {
            round.ask()
        } finally {
            sent += line.sent
        }
    }
}
