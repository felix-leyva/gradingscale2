package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * What a deleted account leaves behind in the database of this device. None is a failure with nothing written. The owner of
 * the data is checked inside the transaction that writes, because it can change after an overview was read.
 */
interface LocalDataDao {
    /** Counted in the tables, so that damaged items count too. */
    suspend fun getOverview(): Option<LocalDataOverview>

    /**
     * Forgets the account and everything about syncing, not the data. Otherwise it would stay "data of another account".
     * Grades that sync has set aside are data: this device has the only copy, so they stay with their notices, which name no
     * device any more. All other notices and the list of devices go.
     */
    suspend fun leaveAccount(uid: String): Option<LocalDataResult>

    /**
     * Cannot be undone. Deletes everything the teacher made or imported and the built-in scales, which are created again
     * like after an installation. Nothing of it is recorded for sync: a tombstone could delete the data of another account.
     * Leaves a mark with [uid] in the same transaction. If that is there already, nothing is deleted, so data made since is safe.
     */
    suspend fun removeAll(uid: String): Option<LocalDataResult>

    /**
     * True while the mark of a committed [removeAll] for [uid] is there: then nothing may be asked any more, also if
     * [endRemoval] keeps failing. Emits the present state at once and again when [removeAll] or [forgetRemoval] changes it,
     * because the stored deletion stays the same at that moment.
     */
    fun observeRemoval(uid: String): Flow<Option<Boolean>>

    /**
     * What follows the commit of [removeAll]: removes the copies that earlier versions of the app left outside the database.
     * False, and nothing is touched, if no removal was committed for [uid]. None: call it again later, some may be left.
     */
    suspend fun endRemoval(uid: String): Option<Boolean>

    /** Before a new deletion: the mark of an earlier one would make [removeAll] skip its work. */
    suspend fun forgetRemoval(): Option<Unit>
}

/** [LocalDataDao.observeRemoval] as it is now. */
suspend fun LocalDataDao.wasRemoved(uid: String): Option<Boolean> = observeRemoval(uid).first()
