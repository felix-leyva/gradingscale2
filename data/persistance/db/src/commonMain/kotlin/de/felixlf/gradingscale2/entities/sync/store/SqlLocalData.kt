package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import de.felixlf.gradingscale2.GradeScaleQueries
import de.felixlf.gradingscale2.SyncLocalDataQueries
import de.felixlf.gradingscale2.entities.daos.createBuiltInGradeScalesOnce
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataSql
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal class SqlLocalData(
    private val queries: SyncLocalDataQueries,
    private val gradeScaleQueries: GradeScaleQueries,
    private val localDataSql: LocalDataSql,
    private val state: SyncStateRecord,
) : LocalData {
    override suspend fun keys(collection: SyncCollectionType): ImmutableList<RowKey> =
        queries.selectStoredKeys(collection.wireName, ::StoredRowKey).awaitAsList().map { it.toRowKey() }.toImmutableList()

    override suspend fun unsentChanges(): Int = queries.countUnsentChanges().awaitAsOne().toInt()

    override suspend fun markAll() {
        failTransactionUnless(state.read().isCapturing) { "Capture is off, so the marks would be lost" }
        queries.markAllRows()
    }

    override suspend fun forgetAccount() = localDataSql.forgetAccount()

    override suspend fun removeAll(keepsCalculator: Boolean) {
        val stored = state.read()
        failTransactionUnless(stored.uid == null && !stored.isCapturing) { "The data still has an owner" }
        if (keepsCalculator) localDataSql.deleteAllButCalculator() else localDataSql.deleteTeacherData()
    }

    override suspend fun setBuiltInScalesCreated() {
        gradeScaleQueries.markBuiltInScalesCreated()
    }

    override suspend fun createBuiltInScales(scales: ImmutableList<GradeScale>) =
        gradeScaleQueries.createBuiltInGradeScalesOnce(scales)
}
