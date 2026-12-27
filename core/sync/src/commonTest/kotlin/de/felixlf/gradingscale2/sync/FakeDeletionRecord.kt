package de.felixlf.gradingscale2.sync

import arrow.core.Option
import arrow.core.some
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onEach

class FakeDeletionRecord(isRead: Boolean = true) : AccountDeletionDao {
    private val records = MutableSharedFlow<PendingAccountDeletion?>(replay = 1)

    /** Whether the next record cannot be read. */
    var failsOnNextRecord = false

    init {
        if (isRead) store(null)
    }

    fun begin(uid: String, stage: AccountDeletionStage = AccountDeletionStage.Online) =
        store(PendingAccountDeletion(uid, removesLocalData = false, stage = stage))

    fun store(pending: PendingAccountDeletion?) = check(records.tryEmit(pending))

    override fun getPendingDeletion(): Flow<PendingAccountDeletion?> = records.onEach { check(!failsOnNextRecord) { "disk" } }

    override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> = store(pending).some()
}
