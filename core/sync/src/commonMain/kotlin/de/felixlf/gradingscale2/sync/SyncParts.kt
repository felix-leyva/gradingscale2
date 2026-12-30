package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * What the engine needs from the app. A class without defaults, so that a new part is a compile error where the app is put
 * together. [localData] only tells whether a stored deletion is still open. [newId] names a batch: unique for ever.
 * [newDeviceId] must never give an id twice: the server refuses the batches of one whose sequence it has seen. [installationId] is
 * asked before anything else; without an answer nothing syncs.
 * [timeSource] is `TimeSource.Monotonic` outside of tests; [clock] is the wall clock, only for what has to go on while a
 * phone sleeps.
 */
class SyncParts(
    val store: SyncStore,
    val feed: SyncFeed,
    val server: SyncServer,
    val accounts: AccountService,
    val deletions: AccountDeletionDao,
    val localData: LocalDataDao,
    val connection: ConnectionReturns,
    val visibility: AppVisibility,
    val backgroundTime: BackgroundTime,
    val ownDevice: OwnDevice,
    val installationId: InstallationId,
    val appVersion: String,
    val onParked: ParkedRowReport,
    val rubricArrivals: RubricArrivalReport,
    val newId: () -> String,
    val newDeviceId: () -> String,
    val timeSource: TimeSource,
    val clock: Clock,
)
