package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.oldcopy.takeForOldCopy
import de.felixlf.gradingscale2.db.ownDeviceEntry
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.pullChanges
import de.felixlf.gradingscale2.sync.syncRound

/** One device that syncs when a test says so, over its own bad line. */
internal class ConvergenceDevice(val world: SyncWorld, val line: UnreliableTransport) {
    /** Lives here and not in a round: a repeated id would match an old ack. */
    private var batchCount = 0
    private val refused = mutableSetOf<RowKey>()

    var lastResult: RoundResult? = null
        private set

    /** What the worker calls, new each time: an app that was killed keeps only its database. */
    suspend fun round(): RoundResult {
        lastResult = null
        return syncRound(
            uid = world.uid,
            deviceId = world.currentDeviceId,
            store = world.store,
            transport = line,
            accounts = world.accounts,
            appVersion = APP_VERSION,
            onParked = { _, _ -> },
            rubricArrivals = {},
            ownEntry = ownDeviceEntry(),
            installationId = world.marker,
            newDeviceId = world::nextDeviceId,
        ) { "${world.deviceId}-${++batchCount}" }.run().also { lastResult = it }
    }

    /** As if the data was an old copy, which it is not. [transport]: an honest line for the new device id. */
    suspend fun beTakenForOldCopy(transport: (SyncWorld) -> SyncTransport) {
        world.takeForOldCopy()
        line.delegate = transport(world)
    }

    /** The first half of a round. */
    suspend fun pull(): String =
        pullChanges(world.uid, world.store, line, APP_VERSION, rubricArrivals = {}, onParked = { _, _ -> })().fold({ "$it" }, { "ok" })

    /** After a push that the server refused on purpose: what is FAILED now, because only that may be saved again. */
    suspend fun rememberRefused() {
        refused += failedKeys()
    }

    /** As if the teacher had changed the refused rows again. */
    suspend fun saveRefusedAgain() {
        val keys = failedKeys().filter { it in refused }
        world.inStore { keys.forEach { changes.mark(it) } }
    }

    private suspend fun failedKeys(): List<RowKey> =
        world.driver.rows("SELECT collection, k1, k2, k3 FROM syncable WHERE status = '${SyncableStatus.FAILED}'").map { row ->
            val collection = SyncCollectionType.entries.first { it.wireName == row["collection"] }
            SyncRowSamples.key(collection, *listOf("k1", "k2", "k3").take(collection.keySize).map { row.getValue(it)!! }.toTypedArray())
        }

    private companion object {
        const val APP_VERSION = "7"
    }
}
