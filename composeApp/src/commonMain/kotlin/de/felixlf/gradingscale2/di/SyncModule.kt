package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.examples.ShippedExamples
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.sync.SyncParts
import de.felixlf.gradingscale2.sync.setup.syncSetup
import de.felixlf.gradingscale2.sync.syncService
import de.felixlf.gradingscale2.synchost.RubricArrivalBus
import de.felixlf.gradingscale2.synchost.SyncOff
import de.felixlf.gradingscale2.synchost.SyncSetupOff
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single
import kotlin.time.Clock
import kotlin.time.TimeSource
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** The only file that may use `:core:sync` (`ReleaseSwitchTest`). */
internal val syncModule = module {
    // In every build: whoever listens needs one also without sync, where nobody reports.
    single<RubricArrivalBus>() binds arrayOf(RubricArrivals::class, RubricArrivalReport::class)
    single { create(::provideSyncParts) }
    single { create(::provideSyncService) }
    single { create(::provideSyncSetup) }
}

internal fun provideSyncService(features: AccountFeatures, server: Lazy<SyncServer>, parts: Lazy<SyncParts>): SyncService =
    if (isSyncOn(features, server)) syncService(parts.value, processScope()) else SyncOff

/** The first sign-in (#116): it gives the data of this device its owner, without which the service does nothing. */
internal fun provideSyncSetup(
    features: AccountFeatures,
    server: Lazy<SyncServer>,
    parts: Lazy<SyncParts>,
    builtInScales: Lazy<GradeScaleGenerator>,
    examples: Lazy<ShippedExamples>,
    preferences: Lazy<PreferencesDao>,
): SyncSetup = if (isSyncOn(features, server)) {
    syncSetup(parts.value, builtInScales.value, examples.value, preferences.value, processScope())
} else {
    SyncSetupOff
}

/** Never one twice: the server refuses the batches of a device id whose sequence it has seen. */
@OptIn(ExperimentalUuidApi::class)
internal fun newDeviceId(): String = Uuid.random().toString()

/**
 * The release switch (#225) is asked here, where the services are made, so no caller can get around it. It is asked first:
 * already the server needs the account service, which a build without accounts never creates.
 */
private fun isSyncOn(features: AccountFeatures, server: Lazy<SyncServer>): Boolean =
    features.isEnabled && server.value.isConfigured

@OptIn(ExperimentalUuidApi::class)
private fun provideSyncParts(
    store: SyncStore,
    feed: SyncFeed,
    server: SyncServer,
    accounts: AccountService,
    deletions: AccountDeletionDao,
    localData: LocalDataDao,
    connection: ConnectionReturns,
    visibility: AppVisibility,
    backgroundTime: BackgroundTime,
    ownDevice: OwnDevice,
    installationId: InstallationId,
    rubricArrivals: RubricArrivalReport,
): SyncParts = SyncParts(
    store = store,
    feed = feed,
    server = server,
    accounts = accounts,
    deletions = deletions,
    localData = localData,
    connection = connection,
    visibility = visibility,
    backgroundTime = backgroundTime,
    ownDevice = ownDevice,
    installationId = installationId,
    appVersion = BuildConfigs.VERSION_CODE,
    onParked = { collection, reason -> Napier.w { "A synced row was not taken over: $collection, $reason" } },
    rubricArrivals = rubricArrivals,
    newId = { Uuid.random().toString() },
    newDeviceId = ::newDeviceId,
    timeSource = TimeSource.Monotonic,
    clock = Clock.System,
)

/** Never cancelled: sync ends with the process, not with a screen. */
private fun processScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
