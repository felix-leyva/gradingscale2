package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.ownDeviceEntry
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.SyncRound
import de.felixlf.gradingscale2.sync.syncRound
import java.util.concurrent.atomic.AtomicInteger

private val batchNumber = AtomicInteger()

/** Never one twice, over all devices of all tests. */
internal fun newBatchId(): String = "batch-${batchNumber.incrementAndGet()}"

/** What the worker calls, new each time as after a restart of the app. */
internal fun SyncWorld.newRound(
    transport: SyncTransport = this.transport,
    appVersion: String = "7",
    rubricArrivals: RubricArrivalReport = RubricArrivalReport { },
): SyncRound = syncRound(
    uid = uid,
    deviceId = deviceId,
    store = store,
    transport = transport,
    accounts = accounts,
    appVersion = appVersion,
    onParked = { _, _ -> },
    rubricArrivals = rubricArrivals,
    ownEntry = ownDeviceEntry(),
    installationId = marker,
    newDeviceId = ::nextDeviceId,
) { newBatchId() }

internal suspend fun SyncWorld.roundWith(
    transport: SyncTransport = this.transport,
    rubricArrivals: RubricArrivalReport = RubricArrivalReport { },
): RoundResult = newRound(transport, rubricArrivals = rubricArrivals).run()
