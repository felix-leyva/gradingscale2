package de.felixlf.gradingscale2.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.SqlDriver
import arrow.core.Option
import arrow.core.getOrElse
import arrow.core.some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.db.AcceptedTerms.acceptTermsIfNew
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDao
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.SharedCopyDao
import de.felixlf.gradingscale2.entities.daos.SharedCopyDaoImpl
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataSql
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSqlReferenceValidator
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.store.DeletedScaleUse
import de.felixlf.gradingscale2.entities.sync.store.GradesWithoutLevel
import de.felixlf.gradingscale2.entities.sync.store.RefusedChangeReader
import de.felixlf.gradingscale2.entities.sync.store.RowDeletes
import de.felixlf.gradingscale2.entities.sync.store.RowUpserts
import de.felixlf.gradingscale2.entities.sync.store.SqlAccountDevices
import de.felixlf.gradingscale2.entities.sync.store.SqlKnownDevices
import de.felixlf.gradingscale2.entities.sync.store.SqlKnownRows
import de.felixlf.gradingscale2.entities.sync.store.SqlLocalChanges
import de.felixlf.gradingscale2.entities.sync.store.SqlLocalData
import de.felixlf.gradingscale2.entities.sync.store.SqlLocalRowWriter
import de.felixlf.gradingscale2.entities.sync.store.SqlLocalRows
import de.felixlf.gradingscale2.entities.sync.store.SqlNoticeBook
import de.felixlf.gradingscale2.entities.sync.store.SqlOutbox
import de.felixlf.gradingscale2.entities.sync.store.SqlParkedRows
import de.felixlf.gradingscale2.entities.sync.store.SqlSavepoint
import de.felixlf.gradingscale2.entities.sync.store.SqlSetAsideGrades
import de.felixlf.gradingscale2.entities.sync.store.SqlStoredRelations
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncNotices
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncStateRecord
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncStore
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncTransaction
import de.felixlf.gradingscale2.entities.sync.store.StoredNoticeReader
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.store.UnsentBelow
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.FakeNetwork
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import de.felixlf.gradingscale2.sync.fake.FakeSyncTransport
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import kotlinx.coroutines.runBlocking
import kotlin.test.fail

/**
 * One signed-in device for the tests of the sync engine: a new database with the real tables and triggers, capture on, and
 * its own line to a [server]. A second device is a second world on the same server. A restarted app is a new worker on the
 * same world.
 */
internal class SyncWorld private constructor(
    val driver: FailingDriver,
    val daos: ClassesDaos,
    val server: FakeSyncServer,
    val uid: String,
    val deviceId: String,
    dispatcherProvider: DispatcherProvider,
) : AutoCloseable by daos {
    private val database = Database(driver)
    val scaleDao: GradeScaleDao =
        GradeScaleDaoImpl(database.gradeScaleQueries, dispatcherProvider, JoinGradeScaleMapper { _, _, _ -> })
    val gradesDao: GradesDao = GradesDaoImpl(database.gradeScaleQueries, dispatcherProvider, GradeMapper { _, _, _ -> })
    val sharedCopyDao: SharedCopyDao = SharedCopyDaoImpl(
        database.gradeScaleQueries,
        database.rubricQueries,
        database.shareOriginQueries,
        RubricSyncExecutor(database.rubricQueries, RubricDbMapper { _, _, _ -> }, RubricCriteriaSync(database.rubricQueries)),
        dispatcherProvider,
    )
    val store: SyncStore = syncStore(driver, database, dispatcherProvider)
    val notices: SyncNotices = syncNotices(database, dispatcherProvider)
    val accountDevices: AccountDevices = SqlAccountDevices(database.syncNoticeQueries, dispatcherProvider)
    val network = FakeNetwork()

    /** What this device says about its installation, whatever its database holds. */
    var installation: Option<String> = installationOf(deviceId).some()
    val marker = InstallationId { installation }
    private var deviceIds = 0

    /** Another one than [deviceId], the name of the device in a test, once its data was taken for an old copy. */
    var currentDeviceId: String = deviceId
        private set

    fun nextDeviceId(): String = "$deviceId-copy-${++deviceIds}".also { currentDeviceId = it }
    val accounts: FakeAccountService = FakeAccountService.signedIn(uid)
    val transport: SyncTransport = transportAs(deviceId)

    fun transportAs(deviceId: String): SyncTransport = FakeSyncTransport(server, uid, deviceId, accounts, network)

    /** A transaction that must succeed. */
    suspend fun <T> inStore(block: suspend SyncTransaction.() -> T): T =
        store.transaction(block).getOrElse { fail("the transaction failed") }

    /** The entity tables whose open queries [write] runs again. */
    suspend fun reportedTables(write: suspend () -> Unit): Set<String> {
        val reported = mutableSetOf<String>()
        val listeners = SyncedTable.entries.associate { synced -> synced.table to Query.Listener { reported += synced.table } }
        listeners.forEach { (table, listener) -> driver.addListener(table, listener = listener) }
        write()
        listeners.forEach { (table, listener) -> driver.removeListener(table, listener = listener) }
        return reported
    }

    companion object {
        private fun installationOf(deviceId: String) = "installed-$deviceId"

        /** The teacher of [uid] has accepted the terms for students' data. */
        suspend fun open(
            server: FakeSyncServer = FakeSyncServer(),
            uid: String = "uid-1",
            deviceId: String = "device-1",
            driver: SqlDriver = SqlClassesDaosFactory.inMemoryDriver(),
            dispatcherProvider: DispatcherProvider = SqlTestDispatchers,
        ): SyncWorld {
            val failingDriver = FailingDriver(driver)
            val daos = SqlClassesDaosFactory.create(failingDriver, dispatcherProvider = dispatcherProvider)
            driver.sql(
                "UPDATE sync_state SET uid = '$uid', device_id = '$deviceId', capture = 1, " +
                    "installation_id = '${installationOf(deviceId)}'",
            )
            server.acceptTermsIfNew(uid)
            return SyncWorld(failingDriver, daos, server, uid, deviceId, dispatcherProvider)
        }

        /** The database behind [driver] as it is, whatever it says about its owner and device. */
        suspend fun reopen(
            driver: SqlDriver,
            server: FakeSyncServer = FakeSyncServer(),
            deviceId: String = "device-1",
            dispatcherProvider: DispatcherProvider = SqlTestDispatchers,
        ): SyncWorld {
            val failingDriver = FailingDriver(driver)
            val daos = SqlClassesDaosFactory.create(failingDriver, initializeSchema = false, dispatcherProvider = dispatcherProvider)
            return SyncWorld(failingDriver, daos, server, "uid-1", deviceId, dispatcherProvider)
        }

        fun syncTest(block: suspend SyncWorld.() -> Unit) = runBlocking { open().use { it.block() } }

        /** Wired like sqlDaoModule. */
        private fun syncStore(driver: SqlDriver, database: Database, dispatcherProvider: DispatcherProvider): SyncStore {
            val queries = database.syncStoreQueries
            val rubricMapper = RubricDbMapper { _, _, _ -> }
            return SqlSyncStore(
                queries = queries,
                transaction = SqlSyncTransaction(
                    localRows = localRows(database, rubricMapper),
                    rowWriter = rowWriter(database, rubricMapper),
                    changes = SqlLocalChanges(queries, localRows(database, rubricMapper)),
                    knownRows = SqlKnownRows(queries),
                    outbox = SqlOutbox(queries),
                    parkedRows = SqlParkedRows(queries, database.syncApplyQueries),
                    setAsideGrades = setAsideGrades(database),
                    notices = SqlNoticeBook(
                        database.syncNoticeQueries,
                        localRows(database, rubricMapper),
                        gradesWithoutLevel(database),
                        deletedScaleUse(database),
                    ),
                    devices = SqlKnownDevices(database.syncNoticeQueries),
                    relations = SqlStoredRelations(database.syncReconcileQueries),
                    state = SqlSyncStateRecord(queries, database.syncQueries),
                    localData = localData(database, driver),
                    savepoint = SqlSavepoint(driver),
                ),
                dispatcherProvider = dispatcherProvider,
            )
        }

        /** Wired like sqlDaoModule, too. */
        private fun syncNotices(database: Database, dispatcherProvider: DispatcherProvider): SyncNotices {
            val queries = database.syncNoticeQueries
            val refusedChanges = RefusedChangeReader(
                queries,
                localRows(database, RubricDbMapper { _, _, _ -> }),
                SqlKnownRows(database.syncStoreQueries),
            )
            val setAsideGrades = setAsideGrades(database)
            return SqlSyncNotices(
                queries = queries,
                reader = StoredNoticeReader(
                    queries,
                    setAsideGrades,
                    refusedChanges,
                    gradesWithoutLevel(database),
                    deletedScaleUse(database),
                    localRows(database, RubricDbMapper { _, _, _ -> }),
                ),
                setAsideGrades = setAsideGrades,
                changes = SqlLocalChanges(database.syncStoreQueries, localRows(database, RubricDbMapper { _, _, _ -> })),
                dispatcherProvider = dispatcherProvider,
            )
        }

        private fun gradesWithoutLevel(database: Database) =
            GradesWithoutLevel(database.syncNoticeQueries, localRows(database, RubricDbMapper { _, _, _ -> }))

        private fun deletedScaleUse(database: Database) =
            DeletedScaleUse(database.syncNoticeQueries, localRows(database, RubricDbMapper { _, _, _ -> }))

        private fun localData(database: Database, driver: SqlDriver) = SqlLocalData(
            database.syncLocalDataQueries,
            database.gradeScaleQueries,
            LocalDataSql(database.localDataQueries),
            SqlSyncStateRecord(database.syncStoreQueries, database.syncQueries),
            OldAppImportMarker(driver),
        )

        private fun setAsideGrades(database: Database) =
            SqlSetAsideGrades(database.syncApplyQueries, database.syncRowsQueries, database.classesQueries)

        private fun localRows(database: Database, rubricMapper: RubricDbMapper) = SqlLocalRows(
            database.syncRowsQueries,
            database.rubricQueries,
            database.classesQueries,
            rubricMapper,
            database.gradeScaleQueries,
            JoinGradeScaleMapper { _, _, _ -> },
        )

        private fun rowWriter(database: Database, rubricMapper: RubricDbMapper): SqlLocalRowWriter {
            val applyQueries = database.syncApplyQueries
            val rubricSync = RubricSyncExecutor(database.rubricQueries, rubricMapper, RubricCriteriaSync(database.rubricQueries))
            return SqlLocalRowWriter(
                upserts = RowUpserts(applyQueries, database.classesQueries, rubricSync),
                deletes = RowDeletes(
                    database.gradeScaleQueries,
                    database.rubricQueries,
                    database.classesQueries,
                    applyQueries,
                    rubricSync,
                ),
                unsent = UnsentBelow(applyQueries),
                referenceValidator = RubricSqlReferenceValidator(database.rubricQueries),
                rubricQueries = database.rubricQueries,
                classesQueries = database.classesQueries,
                reconcileQueries = database.syncReconcileQueries,
            )
        }
    }
}
