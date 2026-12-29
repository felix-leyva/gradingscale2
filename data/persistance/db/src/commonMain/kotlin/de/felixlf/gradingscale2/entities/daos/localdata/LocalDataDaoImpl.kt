package de.felixlf.gradingscale2.entities.daos.localdata

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.sqldelight.coroutines.mapToOneOrNull
import arrow.core.Option
import arrow.core.Some
import arrow.core.flatMap
import de.felixlf.gradingscale2.LocalDataQueries
import de.felixlf.gradingscale2.SyncLocalDataQueries
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.wasRemoved
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

internal class LocalDataDaoImpl(
    private val queries: LocalDataQueries,
    private val sql: LocalDataSql,
    private val removalMark: LocalDataRemovalMark,
    private val importMarker: OldAppImportMarker,
    private val oldCopies: OldDataCopies,
    private val unsentQueries: SyncLocalDataQueries,
    private val oldCopiesLeft: OldCopiesLeftMark,
    private val dispatcherProvider: DispatcherProvider,
) : LocalDataDao {
    /** SQLDelight does not know the table of the mark, so its queries cannot tell when to read it again. */
    private val markChanges = MutableStateFlow(0)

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
                else -> LocalDataResult.Done.also {
                    removeEverything()
                    removalMark.set(uid)
                }
            }
        }.also { markChanged() }
    }

    override fun observeRemoval(uid: String): Flow<Option<Boolean>> =
        markChanges.map { catching { removalMark.isSetFor(uid) } }.distinctUntilChanged()

    override suspend fun endRemoval(uid: String): Option<Boolean> =
        wasRemoved(uid).flatMap { if (it) removeOldCopies() else Some(false) }

    override suspend fun forgetRemoval(): Option<Unit> = catching {
        removalMark.clear()
        markChanged()
    }

    override fun observeUnsentChanges(): Flow<Int> = combine(
        queries.selectSyncedUid().asFlow().mapToOneOrNull(dispatcherProvider.io),
        unsentQueries.countUnsentChanges().asFlow().mapToOne(dispatcherProvider.io),
    ) { synced, unsent -> if (synced?.uid == null) 0 else unsent.toInt() }.distinctUntilChanged()

    override suspend fun hasUnimportedOldData(): Option<Boolean> = catching { isOldDataUnimported() }

    override suspend fun removeAfterSignOut(
        uid: String,
        confirmedUnsent: Int,
        losesOldData: Boolean,
    ): Option<SignedOutRemoval> = catching {
        queries.transactionWithResult {
            when {
                syncedUid() != uid -> SignedOutRemoval.Refused
                unsentQueries.countUnsentChanges().awaitAsOne() > confirmedUnsent -> SignedOutRemoval.Refused
                !losesOldData && isOldDataUnimported() -> SignedOutRemoval.Refused
                else -> SignedOutRemoval.Removed.also {
                    removeEverything()
                    oldCopiesLeft.set()
                }
            }
        }
    }

    override suspend fun endSignOutRemoval(): Option<Unit> = catching { oldCopiesLeft.isSet() }.flatMap { isLeft ->
        if (isLeft) removeOldCopies().flatMap { catching { oldCopiesLeft.clear() } } else Some(Unit)
    }

    private suspend fun isOldDataUnimported(): Boolean = oldCopies.hasOldAppDatabase() && importMarker.isOldDataLeftOut()

    /** The import marker too, or an import that never succeeded could bring old data back. */
    private suspend fun removeEverything() {
        sql.forgetAccount()
        sql.deleteTeacherData()
        importMarker.setByRemoval()
    }

    /** Only after the commit, or the state of before would be read. */
    private fun markChanged() = markChanges.update { it + 1 }

    private suspend fun removeOldCopies(): Option<Boolean> =
        withContext(dispatcherProvider.io) { oldCopies.remove() }.map { true }

    private suspend fun syncedUid(): String? = queries.selectSyncedUid().awaitAsOneOrNull()?.uid

    private suspend fun <T> catching(block: suspend () -> T): Option<T> =
        withContext(dispatcherProvider.io) { Option.catch { block() } }
}
