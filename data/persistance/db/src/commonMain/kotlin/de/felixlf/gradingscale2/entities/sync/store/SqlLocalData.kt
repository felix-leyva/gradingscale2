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
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

internal class SqlLocalData(
    private val queries: SyncLocalDataQueries,
    private val gradeScaleQueries: GradeScaleQueries,
    private val localDataSql: LocalDataSql,
    private val state: SyncStateRecord,
    private val importMarker: OldAppImportMarker,
) : LocalData {
    override suspend fun keys(collection: SyncCollectionType): ImmutableList<RowKey> =
        queries.selectStoredKeys(collection.wireName, ::StoredRowKey).awaitAsList().map { it.toRowKey() }.toImmutableList()

    override suspend fun storedRubrics(): ImmutableList<StoredRubric> {
        val leaves = queries.selectLeafCriteria().awaitAsList().groupBy({ it.rubric_id }, { it.id })
        return queries.selectStoredRubrics().awaitAsList()
            .map { StoredRubric(it.id, it.grade_scale_id, leaves[it.id].orEmpty().toImmutableSet()) }
            .toImmutableList()
    }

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
        // As LocalDataDao.removeAll: an import that has never succeeded could bring the old data into the next account
        importMarker.setByReplacement()
    }

    override suspend fun setBuiltInScalesCreated() {
        gradeScaleQueries.markBuiltInScalesCreated()
    }

    override suspend fun createBuiltInScales(scales: ImmutableList<GradeScale>) =
        gradeScaleQueries.createBuiltInGradeScalesOnce(scales)
}
