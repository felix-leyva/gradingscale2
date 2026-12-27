package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The deletion that this device has begun and not finished, at most one. */
interface AccountDeletionDao {
    /** The record as stored, also one that only repeats a clear-up. Whoever decides or shows something uses [getOpenDeletion]. */
    fun getPendingDeletion(): Flow<PendingAccountDeletion?>

    /** null clears. None = not stored. */
    suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit>
}

/**
 * While true nothing may sync, whoever is signed in: an emptied account looks like one whose data was all deleted. A record
 * that cannot be read counts as pending, and the flow ends there. A clear-up that keeps failing does not count, or a later
 * account could never sync on this device.
 */
fun AccountDeletionDao.isDeletionPending(localData: LocalDataDao): Flow<Boolean> =
    getOpenDeletion(localData).map { it != null }.catch { emit(true) }.distinctUntilChanged()
