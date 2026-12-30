package de.felixlf.gradingscale2.sharedprefs

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AccountDeletionDaoImpl(
    private val preferencesStore: PreferenceStore,
) : AccountDeletionDao {
    override fun getPendingDeletion(): Flow<PendingAccountDeletion?> =
        preferencesStore.updates.map { it?.pendingAccountDeletion?.toPendingDeletion() }

    override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> = Option.catch {
        val stored = pending?.toStored()
        preferencesStore.update { (it ?: AppPreferences.default).copy(pendingAccountDeletion = stored) }
    }

    private fun PendingAccountDeletion.toStored(): StoredAccountDeletion = StoredAccountDeletion(
        uid = uid,
        removesLocalData = removesLocalData,
        stage = stage.name,
        keepsShares = shares == SharesChoice.Keep,
        sharesToStop = (shares as? SharesChoice.Stop)?.shown?.map { it.value }.orEmpty(),
        isDeletedElsewhere = isDeletedElsewhere,
    )
}
