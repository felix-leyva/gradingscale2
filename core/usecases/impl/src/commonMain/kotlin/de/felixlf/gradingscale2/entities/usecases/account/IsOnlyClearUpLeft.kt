package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion

/**
 * A record that only stays to repeat the clear-up. It asks nothing, so it must not stand in the way of anything either:
 * the next deletion replaces it. If that cannot be told, the question is still open.
 */
internal suspend fun LocalDataDao.isOnlyClearUpLeft(pending: PendingAccountDeletion): Boolean =
    pending.stage == AccountDeletionStage.Local && wasRemoved(pending.uid) == Some(true)
