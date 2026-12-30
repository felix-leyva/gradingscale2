package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

internal class FakeAccountDeletionDao : AccountDeletionDao {
    val stored = MutableStateFlow<PendingAccountDeletion?>(null)
    var readFails = false

    /** Writes that are refused: by their stage, null for clearing the record. */
    val refused = mutableSetOf<AccountDeletionStage?>()

    /** Runs after each write. */
    var onStored: () -> Unit = {}

    override fun getPendingDeletion(): Flow<PendingAccountDeletion?> = if (readFails) flow { error("disk") } else stored

    override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> {
        if (pending?.stage in refused) return None
        stored.value = pending
        onStored()
        return Some(Unit)
    }
}
