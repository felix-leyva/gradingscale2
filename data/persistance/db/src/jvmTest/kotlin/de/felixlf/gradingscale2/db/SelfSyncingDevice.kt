package de.felixlf.gradingscale2.db

import arrow.core.Option
import arrow.core.Some
import arrow.core.some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataDaoImpl
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataRemovalMark
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataSql
import de.felixlf.gradingscale2.entities.daos.localdata.OldCopiesLeftMark
import de.felixlf.gradingscale2.entities.daos.localdata.OldDataCopies
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import de.felixlf.gradingscale2.sync.SyncParts
import de.felixlf.gradingscale2.sync.syncService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * A [SyncWorld] whose app is open: the real service over the real feed, so that nobody calls a round. Each request takes
 * [LATENCY]. [noticesConnection]: whether the platform says that the network is back; nothing may rely on it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SelfSyncingDevice(
    val world: SyncWorld,
    private val dispatchers: DispatcherProvider,
    private val scope: TestScope,
    runsWhileHidden: Boolean,
    private val noticesConnection: Boolean,
) {
    /** The name of each request of the engine with its time; those of the doorbell are not among them. */
    val requests = mutableListOf<DeviceRequest>()
    val transport = StoppableTransport(
        delegate = world.transport,
        before = { name ->
            delay(LATENCY)
            requests += DeviceRequest(name, scope.currentTime.milliseconds)
        },
    )
    val isVisible = MutableStateFlow(true)

    /** What an open screen would have heard from the engine. */
    val arrivals = mutableListOf<RubricArrival>()
    private val visibility = object : AppVisibility {
        override val isVisible = this@SelfSyncingDevice.isVisible
        override val runsWhileHidden = runsWhileHidden
    }

    /** Every status that the UI could have seen, also one that the next replaced at once. */
    val statuses = mutableListOf<SyncStatus>()

    /** How much later than the waiting changes the owner is reported: they are flows of their own, in any order. */
    var ownerDelay = Duration.ZERO

    /** The record of an account that is being deleted on this device. */
    val pendingDeletion = MutableStateFlow<PendingAccountDeletion?>(null)
    private val deletions = object : AccountDeletionDao {
        override fun getPendingDeletion() = pendingDeletion

        override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> {
            pendingDeletion.value = pending
            return Unit.some()
        }
    }

    /** What the deletion does to the database that the engine is working on. */
    val localData: LocalDataDao = Database(world.driver).localDataQueries.let { queries ->
        LocalDataDaoImpl(
            queries,
            LocalDataSql(queries),
            LocalDataRemovalMark(world.driver),
            OldAppImportMarker(world.driver),
            OldDataCopies { Some(Unit) },
            Database(world.driver).syncLocalDataQueries,
            OldCopiesLeftMark(world.driver),
            dispatchers,
        )
    }

    /** Runs with virtual time, from any day. */
    private val wallClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_800_000_000_000 + scope.currentTime)
    }

    private var process: CoroutineScope? = null
    private var service: SyncService? = null
    private var status: (() -> SyncStatus)? = null
    private var batchCount = 0

    val syncStatus: SyncStatus get() = checkNotNull(status)()

    /** Begun rounds that came as far as the pull. */
    val pulls: List<Duration> get() = requests.filter { it.name == StoppableTransport.PULL }.map { it.at }

    /** A new process on the same database. */
    fun openApp() {
        val newProcess = CoroutineScope(scope.backgroundScope.coroutineContext + SupervisorJob(scope.backgroundScope.coroutineContext.job))
        val service = syncService(parts(), newProcess)
        this.service = service
        process = newProcess
        status = { service.status.value }
        newProcess.launch(UnconfinedTestDispatcher(scope.testScheduler)) { service.status.collect { statuses += it } }
        service.start()
    }

    suspend fun <T> withoutDeviceEntry(signOut: suspend () -> T): T = checkNotNull(service).withoutDeviceEntry(signOut)

    /** As if the system had killed it. */
    fun killApp() {
        process?.cancel()
    }

    private fun feed(): SyncFeed {
        val real = SqlSyncFeed(Database(world.driver).syncFeedQueries, dispatchers)
        return object : SyncFeed by real {
            override fun owner() = real.owner().onEach { delay(ownerDelay) }
        }
    }

    private fun parts() = SyncParts(
        store = world.store,
        feed = feed(),
        server = object : SyncServer {
            override val isConfigured = true

            override fun transport(uid: String, deviceId: String): SyncTransport = transport
        },
        accounts = world.accounts,
        deletions = deletions,
        localData = localData,
        connection = ConnectionReturns { world.network.isOnline.drop(1).filter { it && noticesConnection }.map { } },
        visibility = visibility,
        backgroundTime = BackgroundTime { it() },
        installationId = world.marker,
        ownDevice = { DeviceDescription("Model of ${world.deviceId}", DeviceKind.Computer) },
        appVersion = "7",
        onParked = { _, _ -> },
        rubricArrivals = { arrivals += it },
        newId = { "${world.deviceId}-${++batchCount}" },
        newDeviceId = world::nextDeviceId,
        timeSource = scope.testScheduler.timeSource,
        clock = wallClock,
    )

    companion object {
        val LATENCY = 200.milliseconds
    }
}
