@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.damaged.DamagedDataReporter
import de.felixlf.gradingscale2.damaged.LoggingDamagedDataReporter
import de.felixlf.gradingscale2.db.DriverFactory
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDao
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.ModerationDao
import de.felixlf.gradingscale2.entities.daos.ModerationDaoImpl
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.daos.SharedCopyDao
import de.felixlf.gradingscale2.entities.daos.SharedCopyDaoImpl
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.daos.WeightedGradeDao
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataDaoImpl
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataRemovalMark
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataSql
import de.felixlf.gradingscale2.entities.daos.localdata.OldCopiesLeftMark
import de.felixlf.gradingscale2.entities.daos.localdata.OldDataCopies
import de.felixlf.gradingscale2.entities.daos.rubric.CriterionGradeDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RosterSyncSql
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSqlReferenceValidator
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassSyncExecutor
import de.felixlf.gradingscale2.entities.daos.rubric.StudentDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.StudentRestoreSql
import de.felixlf.gradingscale2.entities.daos.rubric.StudentSnapshotSql
import de.felixlf.gradingscale2.entities.daos.weightedgrade.DbToWeightedGradeMapper
import de.felixlf.gradingscale2.entities.daos.weightedgrade.DbToWeightedGradeMapperImpl
import de.felixlf.gradingscale2.entities.daos.weightedgrade.WeightedGradeDaoImpl
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.store.DeletedScaleUse
import de.felixlf.gradingscale2.entities.sync.store.GradesWithoutLevel
import de.felixlf.gradingscale2.entities.sync.store.KnownDevices
import de.felixlf.gradingscale2.entities.sync.store.KnownRows
import de.felixlf.gradingscale2.entities.sync.store.LocalChanges
import de.felixlf.gradingscale2.entities.sync.store.LocalData
import de.felixlf.gradingscale2.entities.sync.store.LocalRowWriter
import de.felixlf.gradingscale2.entities.sync.store.LocalRows
import de.felixlf.gradingscale2.entities.sync.store.NoticeBook
import de.felixlf.gradingscale2.entities.sync.store.Outbox
import de.felixlf.gradingscale2.entities.sync.store.ParkedRows
import de.felixlf.gradingscale2.entities.sync.store.RefusedChangeReader
import de.felixlf.gradingscale2.entities.sync.store.RowDeletes
import de.felixlf.gradingscale2.entities.sync.store.RowUpserts
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrades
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
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncNotices
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncStateRecord
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncStore
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncTransaction
import de.felixlf.gradingscale2.entities.sync.store.StoredNoticeReader
import de.felixlf.gradingscale2.entities.sync.store.StoredRelations
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncStateRecord
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTraces
import de.felixlf.gradingscale2.entities.sync.store.UnsentBelow
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

internal expect fun getDbPlatformModule(): Module

class DatabaseSchemaInitializer(
    private val driver: SqlDriver,
) {
    suspend fun initSchema() {
        val currentVersion = driver.executeQuery(
            identifier = null,
            sql = "PRAGMA user_version",
            mapper = { cursor ->
                when (val next = cursor.next()) {
                    is QueryResult.Value -> QueryResult.Value(if (next.value) cursor.getLong(0) ?: 0L else 0L)
                    is QueryResult.AsyncValue -> QueryResult.AsyncValue { if (next.await()) cursor.getLong(0) ?: 0L else 0L }
                }
            },
            parameters = 0,
        ).await()
        val schemaVersion = Database.Schema.version
        val applySchema: (suspend () -> Unit)? = when {
            currentVersion == 0L -> {
                { Database.Schema.create(driver).await() }
            }

            currentVersion < schemaVersion -> {
                { Database.Schema.migrate(driver, currentVersion, schemaVersion).await() }
            }

            else -> null
        }
        if (applySchema != null) {
            Database(driver).transaction {
                applySchema()
                driver.execute(null, "PRAGMA user_version = $schemaVersion", 0).await()
            }
        }
    }
}

private fun provideDatabase(driver: SqlDriver): Database = Database(driver)

private fun provideSqlDriver(driverFactory: DriverFactory): SqlDriver = driverFactory.createDriver()

private fun provideGradeScaleQueries(database: Database): GradeScaleQueries = database.gradeScaleQueries

private fun provideWeightedGradeQueries(database: Database): WeightedGradeQueries = database.weightedGradeQueries

private fun provideRubricQueries(database: Database): RubricQueries = database.rubricQueries

private fun provideClassesQueries(database: Database): ClassesQueries = database.classesQueries

private fun provideSyncQueries(database: Database): SyncQueries = database.syncQueries

private fun provideSyncApplyQueries(database: Database): SyncApplyQueries = database.syncApplyQueries

private fun provideSyncReconcileQueries(database: Database): SyncReconcileQueries = database.syncReconcileQueries

private fun provideSyncRowsQueries(database: Database): SyncRowsQueries = database.syncRowsQueries

private fun provideSyncStoreQueries(database: Database): SyncStoreQueries = database.syncStoreQueries

private fun provideSyncLocalDataQueries(database: Database): SyncLocalDataQueries = database.syncLocalDataQueries

private fun provideSyncFeedQueries(database: Database): SyncFeedQueries = database.syncFeedQueries

private fun provideSyncNoticeQueries(database: Database): SyncNoticeQueries = database.syncNoticeQueries

private fun provideShareOriginQueries(database: Database): ShareOriginQueries = database.shareOriginQueries

private fun provideModerationQueries(database: Database): ModerationQueries = database.moderationQueries

private fun provideLocalDataQueries(database: Database): LocalDataQueries = database.localDataQueries

/**
 * The SQL DAOs, the only DAO implementations, and the sync store with its feed, its notices and the devices: every
 * platform module includes them and binds a [DriverFactory] and [OldDataCopies].
 */
internal val sqlDaoModule = module {
    single<DatabaseSchemaInitializer>()
    single { create(::provideDatabase) }
    single { create(::provideSqlDriver) }
    single { create(::provideGradeScaleQueries) }
    single<JoinGradeScaleMapper>()
    single<GradeMapper>()
    single<GradeScaleDaoImpl>() bind GradeScaleDao::class
    single<GradesDaoImpl>() bind GradesDao::class

    single { create(::provideWeightedGradeQueries) }
    single<WeightedGradeDaoImpl>() bind WeightedGradeDao::class
    single<DbToWeightedGradeMapperImpl>() bind DbToWeightedGradeMapper::class

    single { create(::provideRubricQueries) }
    single<RubricDbMapper>()
    single<EvaluationDbMapper>()
    single<RubricSqlReferenceValidator>()
    single<RubricCriteriaSync>()
    single<RubricSyncExecutor>()
    single<RubricDaoImpl>() bind RubricDao::class
    single<EvaluationDaoImpl>() bind EvaluationDao::class
    single<CriterionGradeDaoImpl>() bind CriterionGradeDao::class

    single { create(::provideClassesQueries) }
    single<RosterSyncSql>()
    single<SchoolClassDbMapper>()
    single<SchoolClassSyncExecutor>()
    single<StudentSnapshotSql>()
    single<StudentRestoreSql>()
    single<StudentDaoImpl>() bind StudentDao::class
    single<SchoolClassDaoImpl>() bind SchoolClassDao::class

    single { create(::provideSyncQueries) }
    single { create(::provideSyncApplyQueries) }
    single { create(::provideSyncReconcileQueries) }
    single { create(::provideSyncRowsQueries) }
    single { create(::provideSyncStoreQueries) }
    single<SqlLocalRows>() bind LocalRows::class
    single<RowUpserts>()
    single<RowDeletes>()
    single<UnsentBelow>()
    single<SqlLocalRowWriter>() bind LocalRowWriter::class
    single<SqlLocalChanges>() bind LocalChanges::class
    single<SqlKnownRows>() bind KnownRows::class
    single<SqlOutbox>() bind Outbox::class
    single<SqlParkedRows>() bind ParkedRows::class
    single<SqlSetAsideGrades>() bind SetAsideGrades::class
    single { create(::provideSyncNoticeQueries) }
    single<GradesWithoutLevel>()
    single<DeletedScaleUse>()
    single<SqlNoticeBook>() bind NoticeBook::class
    single<SqlKnownDevices>() bind KnownDevices::class
    single<SyncTraces>()
    single<SqlStoredRelations>() bind StoredRelations::class
    single<SqlSyncStateRecord>() bind SyncStateRecord::class
    single { create(::provideSyncLocalDataQueries) }
    single<SqlLocalData>() bind LocalData::class
    single<SqlSavepoint>()
    single<SqlSyncTransaction>()
    single<SqlSyncStore>() bind SyncStore::class
    single { create(::provideSyncFeedQueries) }
    single<SqlSyncFeed>() bind SyncFeed::class
    single<RefusedChangeReader>()
    single<StoredNoticeReader>()
    single<SqlSyncNotices>() bind SyncNotices::class
    single<SqlAccountDevices>() bind AccountDevices::class

    single { create(::provideShareOriginQueries) }
    single<SharedCopyDaoImpl>() bind SharedCopyDao::class
    single { create(::provideModerationQueries) }
    single<ModerationDaoImpl>() bind ModerationDao::class

    single { create(::provideLocalDataQueries) }
    single<LocalDataSql>()
    single<LocalDataRemovalMark>()
    single<OldCopiesLeftMark>()
    single<OldAppImportMarker>()
    single<LocalDataDaoImpl>() bind LocalDataDao::class
}

val dbModule = module {
    includes(getDbPlatformModule())
    single<LoggingDamagedDataReporter>() bind DamagedDataReporter::class
}
