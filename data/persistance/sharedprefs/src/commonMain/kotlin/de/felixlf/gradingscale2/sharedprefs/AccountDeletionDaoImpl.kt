package de.felixlf.gradingscale2.sharedprefs

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AccountDeletionDaoImpl(
    private val preferencesStore: PreferenceStore,
) : AccountDeletionDao {
    override fun getPendingDeletion(): Flow<PendingAccountDeletion?> =
        preferencesStore.updates.map { it?.pendingAccountDeletion?.toPendingDeletion() }

    override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> = Option.catch {
        val stored = pending?.let { StoredAccountDeletion(it.uid, it.removesLocalData, it.stage.name) }
        preferencesStore.update { (it ?: AppPreferences.default).copy(pendingAccountDeletion = stored) }
    }
}
