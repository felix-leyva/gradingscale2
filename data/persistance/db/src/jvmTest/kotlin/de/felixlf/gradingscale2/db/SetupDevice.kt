package de.felixlf.gradingscale2.db

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.core.usecases.di.usecasesModule
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataDaoImpl
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataRemovalMark
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataSql
import de.felixlf.gradingscale2.entities.daos.localdata.OldCopiesLeftMark
import de.felixlf.gradingscale2.entities.daos.localdata.OldDataCopies
import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.BundledExampleRubric
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncFeed
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import de.felixlf.gradingscale2.sync.SyncParts
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import de.felixlf.gradingscale2.sync.fake.FakeSyncTransport
import de.felixlf.gradingscale2.sync.setup.syncSetup
import de.felixlf.gradingscale2.sync.syncService
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.koin.core.Koin
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.fail
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * A device on which nobody has signed in yet: a [SyncWorld] without an owner, with the real first sign-in and the real sync
 * service over the real feed, in virtual time. `world.accounts` says who is signed in; at first the account of the world.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SetupDevice(
    val world: SyncWorld,
    val dispatchers: DispatcherProvider,
    private val scope: TestScope,
) {
    private val others = mutableListOf<SyncWorld>()

    val accounts = world.accounts

    /** `uid request` of each request of the setup and the engine, without the doorbell. */
    val requests = mutableListOf<String>()

    /** Run around each request, with its name. What throws or never returns stops whoever asked. */
    var before: suspend (request: String) -> Unit = {}
    var after: suspend (request: String) -> Unit = {}

    /** Rows per page at most. */
    var pageLimit = Int.MAX_VALUE
    var shipped: ImmutableList<GradeScale> = SHIPPED

    /** The example of a new install in each language. It is not in the database by itself. */
    var shippedExamples: ImmutableList<BundledExample> = persistentListOf()

    /** The file with the examples cannot be read, and whoever reads it is told by an exception. */
    var areExamplesUnreadable = false
    val isVisible = MutableStateFlow(true)
    val connection = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val pendingDeletion = MutableStateFlow<PendingAccountDeletion?>(null)
    var isRecordUnreadable = false

    /** Whether the platform says that the network is back; nothing may rely on it. */
    var noticesConnection = true
    val selectedScale = MutableStateFlow<String?>(null)

    /** What earlier versions left outside the database cannot be deleted now. */
    var areOldCopiesStuck = false
    var oldCopyRemovals = 0

    /** The database of the replaced Android app is here; whether it was imported says its marker. */
    var hasOldApp = false

    /** Every state the first sign-in of the open app has shown, in order. */
    val shown = mutableListOf<SyncSetupState>()

    private val database = Database(world.driver)
    private val oldCopies = object : OldDataCopies {
        override suspend fun remove(): Option<Unit> {
            if (areOldCopiesStuck) return None
            oldCopyRemovals++
            hasOldApp = false
            return Some(Unit)
        }

        override fun hasOldAppDatabase() = hasOldApp
    }
    private var process: CoroutineScope? = null
    private var currentSetup: SyncSetup? = null
    private var service: SyncService? = null
    private var ids = 0
    private var deviceIds = 0

    val setup: SyncSetup get() = checkNotNull(currentSetup)
    val state: SyncSetupState get() = setup.state.value

    private val deletions = object : AccountDeletionDao {
        override fun getPendingDeletion() = pendingDeletion.onEach { check(!isRecordUnreadable) { "unreadable" } }

        override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> {
            pendingDeletion.value = pending
            return Unit.some()
        }
    }

    val localData: LocalDataDao = LocalDataDaoImpl(
        database.localDataQueries,
        LocalDataSql(database.localDataQueries),
        LocalDataRemovalMark(world.driver),
        OldAppImportMarker(world.driver),
        oldCopies,
        database.syncLocalDataQueries,
        OldCopiesLeftMark(world.driver),
        dispatchers,
    )

    private val preferences = object : PreferencesDao {
        override fun getLastSelectedGradeScaleId() = selectedScale

        override suspend fun setLastSelectedGradeScaleId(gradeScaleId: String?): Option<Unit> {
            selectedScale.value = gradeScaleId
            return Unit.some()
        }

        override fun getGradingAutoAdvance() = MutableStateFlow(true)
        override suspend fun setGradingAutoAdvance(enabled: Boolean) = Unit.some()
        override fun getGradingAxesSwapped() = MutableStateFlow(false)
        override suspend fun setGradingAxesSwapped(swapped: Boolean) = Unit.some()
        override fun getAcceptedSharingRules() = MutableStateFlow<Int?>(null)
        override suspend fun setAcceptedSharingRules(version: Int) = Unit.some()
        override fun getCalculationSettings() = MutableStateFlow(CalculationSettings())
        override suspend fun setChosenGradePercentage(option: ChosenGradePercentage) = Unit.some()
        override suspend fun setShownDecimals(option: ShownDecimals) = Unit.some()
    }

    private val shippedScales = object : GradeScaleGenerator {
        override suspend fun getGradeScales() = shipped
    }

    private val visibility = object : AppVisibility {
        override val isVisible = this@SetupDevice.isVisible
        override val runsWhileHidden = true
    }

    private val wallClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_800_000_000_000 + scope.testScheduler.currentTime)
    }

    /** A new process on the same database. [withSync]: whether the sync service runs beside the first sign-in. */
    fun openApp(withSync: Boolean = true) {
        val newProcess = CoroutineScope(scope.backgroundScope.coroutineContext + SupervisorJob(scope.backgroundScope.coroutineContext.job))
        process = newProcess
        val parts = parts()
        service = if (withSync) syncService(parts, newProcess).also { it.start() } else null
        currentSetup = syncSetup(
            parts = parts,
            builtInScales = shippedScales,
            examples = { if (areExamplesUnreadable) error("unreadable") else shippedExamples },
            preferences = preferences,
            scope = newProcess,
        ).also { setup ->
            shown.clear()
            newProcess.launch { setup.state.collect { shown += it } }
            setup.start()
        }
        pass()
    }

    /** Another device of the teacher, which already belongs to the account [uid]. */
    suspend fun otherDevice(uid: String = "uid-1", name: String = "laptop-${others.size}"): SyncWorld =
        SyncWorld.open(world.server, uid, name, dispatcherProvider = dispatchers).also { others += it }

    fun closeOthers() = others.forEach { it.close() }

    /** As if the system had killed it. */
    fun killApp() {
        process?.cancel()
    }

    val isRunning: Boolean get() = process?.coroutineContext?.job?.isActive == true

    /** An answer of the teacher while the test goes on, which may be killed with the app. */
    fun answer(block: suspend SyncSetup.() -> Unit) {
        val current = setup
        scope.backgroundScope.launch { current.block() }
    }

    /** The sign-out of a teacher who keeps the data, in the order of `SignOutOfDeviceUseCase` but without its wait for sending. */
    suspend fun signOutOfDevice() = checkNotNull(service) { "No sync" }.withoutDeviceEntry { accounts.signOut() }

    /** [signOutOfDevice] of a teacher who removes the data of [uid] and agreed to lose [confirmedUnsent] changes. */
    suspend fun signOutAndRemove(uid: String = "uid-1", confirmedUnsent: Int = 0): Option<SignedOutRemoval> {
        signOutOfDevice()
        return localData.removeAfterSignOut(uid, confirmedUnsent, losesOldData = false)
    }

    /**
     * The sign-out of the app, with its use cases as they are wired there, over the open app of this device.
     * No `koinApplication`: with one the Koin compiler plugin asks for the parts of all other use cases too.
     */
    suspend fun useSignOut(data: SignOutData): Either<SignOutProblem, SignOutResult> {
        val koin = Koin().apply { loadModules(listOf(usecasesModule, partsOfSignOut())) }
        return try {
            koin.get<SignOutOfDeviceUseCase>()(data)
        } finally {
            // The module keeps its singletons, so the next device would get the use cases of this one
            koin.close()
        }
    }

    private fun partsOfSignOut() = module {
        single<SyncService> { checkNotNull(service) { "No sync" } }
        single<AccountService> { accounts }
        single<AccountDeletionDao> { deletions }
        single<LocalDataDao> { localData }
        single<GradeScaleDao> { world.scaleDao }
        single<RubricDao> { world.daos.rubricDao }
        single<DispatcherProvider> { dispatchers }
        single<PreferencesDao> { preferences }
        single<GradeScaleGenerator> { shippedScales }
        single<BundledExampleRubric> { BundledExampleRubric { None } }
    }

    /** [block] beside the test, which goes on. */
    fun launch(block: suspend SetupDevice.() -> Unit) {
        scope.backgroundScope.launch { block() }
    }

    /** Kills the app where this is called, which never returns. */
    suspend fun dieHere(): Nothing {
        killApp()
        awaitCancellation()
    }

    fun pass(duration: Duration = 1.seconds) {
        scope.advanceTimeBy(duration)
        scope.runCurrent()
    }

    /** The question which is open now. */
    inline fun <reified Question : SyncSetupQuestion> question(): Question =
        assertIs<Question>(assertIs<SyncSetupState.Asks>(state, "No question is open").question)

    suspend fun ownerUid(): String? = world.inStore { state.read().uid }

    suspend fun deviceId(): String? = world.inStore { state.read().deviceId }

    /** Data and sync tables as they are, for "nothing was written". */
    suspend fun dump() = world.driver.dump()

    /** A line to [uid] for the look of a test at the server. */
    fun lineTo(uid: String): SyncTransport =
        FakeSyncTransport(world.server, uid, "test-reader", FakeAccountService.signedIn(uid), world.network)

    suspend fun assertInSync(uid: String, message: String = "") = with(PushSupport) {
        world.assertInSync(message, lineTo(uid))
        assertEquals(emptyList(), world.driver.rows("SELECT row_key FROM sync_parked"), message)
        assertEquals(0, world.daos.foreignKeyViolations(), message)
    }

    /** Waits until setting up is over, then for one round without news. */
    suspend fun settle(limit: Int = 60) {
        repeat(limit) {
            if (state == SyncSetupState.Done) return pass(30.seconds)
            pass()
        }
        fail(
            "Not done, but $state; owner ${ownerUid()}; sync ${world.driver.rows(
                "SELECT collection, k1, status, last_error FROM syncable LIMIT 5",
            )}",
        )
    }

    private fun parts() = SyncParts(
        store = world.store,
        feed = SqlSyncFeed(database.syncFeedQueries, dispatchers),
        server = object : SyncServer {
            override val isConfigured = true

            override fun transport(uid: String, deviceId: String): SyncTransport = line(uid, deviceId)
        },
        accounts = accounts,
        deletions = deletions,
        localData = localData,
        connection = ConnectionReturns { networkReturns() },
        visibility = visibility,
        backgroundTime = BackgroundTime { it() },
        installationId = world.marker,
        ownDevice = { DeviceDescription("Model of ${world.deviceId}", DeviceKind.Computer) },
        appVersion = "7",
        onParked = { _, _ -> },
        rubricArrivals = {},
        newId = { "${world.deviceId}-row-${++ids}" },
        newDeviceId = { "${world.deviceId}-${++deviceIds}" },
        timeSource = scope.testScheduler.timeSource,
        clock = wallClock,
    )

    private fun networkReturns() = merge(connection, world.network.isOnline.drop(1).filter { it && noticesConnection }.map { })

    private fun line(uid: String, deviceId: String): SyncTransport {
        val real = FakeSyncTransport(world.server, uid, deviceId, accounts, world.network)
        val paged = object : SyncTransport by real {
            override suspend fun pull(since: Long, until: Long, limit: Int) = real.pull(since, until, minOf(limit, pageLimit))
        }
        return StoppableTransport(
            delegate = paged,
            before = { name ->
                delay(10.milliseconds)
                requests += "$uid $name"
                before(name)
            },
            after = { name -> after(name) },
        )
    }

    companion object {
        private fun shippedScale(number: Int): GradeScale {
            val id = "builtin-$number"
            val grades = listOf("1" to 0.9, "2" to 0.5, "6" to 0.0)
                .mapIndexed { place, (name, percentage) -> Grade(name, percentage, id, "Shipped $number", "$id-${place + 1}") }
            return GradeScale(id, "Shipped $number", 10.0, grades.toPersistentList())
        }

        val SHIPPED: ImmutableList<GradeScale> = persistentListOf(shippedScale(1), shippedScale(2))

        /** A device without data, whose teacher is signed in as `uid-1` and whose app is not open yet. */
        fun setupTest(
            server: FakeSyncServer = FakeSyncServer(),
            deviceId: String = "phone",
            block: suspend SetupDevice.() -> Unit,
        ) = runTest {
            val dispatchers = OneDispatcher(StandardTestDispatcher(testScheduler))
            SyncWorld.open(server, deviceId = deviceId, dispatcherProvider = dispatchers).use { world ->
                world.driver.sql("UPDATE sync_state SET uid = NULL, device_id = NULL, capture = 0, installation_id = NULL")
                val device = SetupDevice(world, dispatchers, this)
                device.block()
                device.killApp()
                device.closeOthers()
            }
        }
    }
}
