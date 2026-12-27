package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import arrow.core.getOrElse
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDao
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.SharedCopyDao
import de.felixlf.gradingscale2.entities.daos.SharedCopyDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.sync.store.SqlKnownRows
import de.felixlf.gradingscale2.entities.sync.store.SqlLocalChanges
import de.felixlf.gradingscale2.entities.sync.store.SqlLocalRows
import de.felixlf.gradingscale2.entities.sync.store.SqlOutbox
import de.felixlf.gradingscale2.entities.sync.store.SqlParkedRows
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncStateRecord
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncStore
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncTransaction
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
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
    val store: SyncStore = syncStore(database, dispatcherProvider)
    val network = FakeNetwork()
    val accounts: FakeAccountService = FakeAccountService.signedIn(uid)
    val transport: SyncTransport = FakeSyncTransport(server, uid, deviceId, accounts, network)

    /** A transaction that must succeed. */
    suspend fun <T> inStore(block: suspend SyncTransaction.() -> T): T =
        store.transaction(block).getOrElse { fail("the transaction failed") }

    companion object {
        suspend fun open(
            server: FakeSyncServer = FakeSyncServer(),
            uid: String = "uid-1",
            deviceId: String = "device-1",
            driver: SqlDriver = SqlClassesDaosFactory.inMemoryDriver(),
            dispatcherProvider: DispatcherProvider = SqlTestDispatchers,
        ): SyncWorld {
            val failingDriver = FailingDriver(driver)
            val daos = SqlClassesDaosFactory.create(failingDriver, dispatcherProvider = dispatcherProvider)
            driver.sql("UPDATE sync_state SET uid = '$uid', device_id = '$deviceId', capture = 1")
            return SyncWorld(failingDriver, daos, server, uid, deviceId, dispatcherProvider)
        }

        fun syncTest(block: suspend SyncWorld.() -> Unit) = runBlocking { open().use { it.block() } }

        /** Wired like sqlDaoModule. */
        private fun syncStore(database: Database, dispatcherProvider: DispatcherProvider): SyncStore {
            val queries = database.syncStoreQueries
            return SqlSyncStore(
                queries = queries,
                transaction = SqlSyncTransaction(
                    localRows = SqlLocalRows(
                        database.syncRowsQueries,
                        database.rubricQueries,
                        database.classesQueries,
                        RubricDbMapper { _, _, _ -> },
                    ),
                    changes = SqlLocalChanges(queries),
                    knownRows = SqlKnownRows(queries),
                    outbox = SqlOutbox(queries),
                    parkedRows = SqlParkedRows(queries),
                    state = SqlSyncStateRecord(queries, database.syncQueries),
                ),
                dispatcherProvider = dispatcherProvider,
            )
        }
    }
}
