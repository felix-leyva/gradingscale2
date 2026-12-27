package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The deletion that this device has begun and not finished, at most one. */
interface AccountDeletionDao {
    fun getPendingDeletion(): Flow<PendingAccountDeletion?>

    /** null clears. None = not stored. */
    suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit>
}

/**
 * While true nothing may sync, whoever is signed in: an emptied account looks like one whose data was all deleted. A record
 * that cannot be read counts as pending, and the flow ends there.
 */
fun AccountDeletionDao.isDeletionPending(): Flow<Boolean> =
    getPendingDeletion().map { it != null }.catch { emit(true) }.distinctUntilChanged()
