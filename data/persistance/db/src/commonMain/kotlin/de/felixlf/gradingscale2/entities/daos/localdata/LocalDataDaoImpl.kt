package de.felixlf.gradingscale2.entities.daos.localdata

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import arrow.core.Option
import arrow.core.Some
import arrow.core.flatMap
import de.felixlf.gradingscale2.LocalDataQueries
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import kotlinx.coroutines.withContext

internal class LocalDataDaoImpl(
    private val queries: LocalDataQueries,
    private val sql: LocalDataSql,
    private val removalMark: LocalDataRemovalMark,
    private val importMarker: OldAppImportMarker,
    private val oldCopies: OldDataCopies,
    private val dispatcherProvider: DispatcherProvider,
) : LocalDataDao {
    override suspend fun getOverview(): Option<LocalDataOverview> = catching {
        queries.selectOverview { rubrics, classes, students, evaluations, syncedUid ->
            LocalDataOverview(rubrics.toInt(), classes.toInt(), students.toInt(), evaluations.toInt(), syncedUid)
        }.awaitAsOne()
    }

    override suspend fun leaveAccount(uid: String): Option<LocalDataResult> = catching {
        queries.transactionWithResult {
            when (syncedUid()) {
                null -> LocalDataResult.Done
                uid -> LocalDataResult.Done.also { sql.forgetAccount() }
                else -> LocalDataResult.OtherAccount
            }
        }
    }

    override suspend fun removeAll(uid: String): Option<LocalDataResult> = catching {
        queries.transactionWithResult {
            when {
                removalMark.isSetFor(uid) -> LocalDataResult.Done
                syncedUid().let { it != null && it != uid } -> LocalDataResult.OtherAccount
                else -> LocalDataResult.Done.also { removeEverything(uid) }
            }
        }
    }

    override suspend fun wasRemoved(uid: String): Option<Boolean> = catching { removalMark.isSetFor(uid) }

    override suspend fun endRemoval(uid: String): Option<Boolean> =
        wasRemoved(uid).flatMap { if (it) removeOldCopies() else Some(false) }

    override suspend fun forgetRemoval(): Option<Unit> = catching { removalMark.clear() }

    private suspend fun removeEverything(uid: String) {
        sql.forgetAccount()
        sql.deleteTeacherData()
        importMarker.setByRemoval()
        removalMark.set(uid)
    }

    private suspend fun removeOldCopies(): Option<Boolean> =
        withContext(dispatcherProvider.io) { oldCopies.remove() }.map { true }

    private suspend fun syncedUid(): String? = queries.selectSyncedUid().awaitAsOneOrNull()?.uid

    private suspend fun <T> catching(block: suspend () -> T): Option<T> =
        withContext(dispatcherProvider.io) { Option.catch { block() } }
}
