package de.felixlf.gradingscale2.entities.daos

import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The stored deletion while it still asks or blocks something, else null, as without a record. */
@OptIn(ExperimentalCoroutinesApi::class)
fun AccountDeletionDao.getOpenDeletion(localData: LocalDataDao): Flow<PendingAccountDeletion?> =
    getPendingDeletion().flatMapLatest { pending ->
        when (pending) {
            null -> flowOf(null)
            else -> localData.observeOnlyClearUpLeft(pending).map { isOnlyClearUp -> pending.takeUnless { isOnlyClearUp } }
        }
    }.distinctUntilChanged()

suspend fun LocalDataDao.isOnlyClearUpLeft(pending: PendingAccountDeletion): Boolean = observeOnlyClearUpLeft(pending).first()

/**
 * A record that only stays to repeat the clear-up. It asks nothing, so it must not stand in the way of anything either:
 * the next deletion replaces it. If that cannot be told, the question is still open. A failure
 * is caught here, because [flatMapLatest] would drop a timeout without a trace, and the state of before would stay.
 */
private fun LocalDataDao.observeOnlyClearUpLeft(pending: PendingAccountDeletion): Flow<Boolean> =
    if (pending.stage == AccountDeletionStage.Local) {
        observeRemoval(pending.uid).map { it == Some(true) }.catch { emit(false) }
    } else {
        flowOf(false)
    }
