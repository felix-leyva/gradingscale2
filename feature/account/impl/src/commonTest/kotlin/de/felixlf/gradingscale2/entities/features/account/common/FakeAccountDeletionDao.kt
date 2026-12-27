package de.felixlf.gradingscale2.entities.features.account.common

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeAccountDeletionDao : AccountDeletionDao {
    val record = MutableStateFlow<PendingAccountDeletion?>(null)

    override fun getPendingDeletion() = record

    override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> = error("Only the use cases write the record")
}
